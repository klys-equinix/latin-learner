#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Add a new text to the Latin Learner app.

Usage:
    python tools/add_text.py --config text_onboarding/mytext/config.json

Config format (two options for sources):

Option A — Use built-in extractors (fetches from web):
    {
        "id": 3,
        "title": "List do Rzymian",
        "sort_order": 3,
        "work_dir": "text_onboarding/romans",
        "sources": {
            "latin":    {"extractor": "vatican", "book": "rzymian"},
            "literary": {"extractor": "wujek", "book": "rzymian"},
            "modern":   {"extractor": "deon", "book": "rzymian"}
        }
    }

Option B — Use local files:
    {
        "sources": {
            "latin": "path/to/latin.html",
            "literary": "path/to/wujek.html",
            "modern": "path/to/tysiaclecia.html"
        }
    }

Available extractors: vatican, wujek, deon
Available books: mateusz, marek, lukasz, jan, dzieje, rzymian, ...

Pipeline steps:
    1. extract   - Extract text (via extractors or local files)
    2. segment   - Split into verses (for local files; extractors already segment)
    3. align     - Align parallel texts by verse number
    4. csv       - Build the CSV file
    5. forms     - Extract unique Latin forms
    6. translate - Look up translations (dict first, machine for gaps)
    7. dict      - Build/update the dictionary JSON
    8. db        - Rebuild the SQLite database
"""
import argparse
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent / 'lib'))
from dictionaries import DictionaryLookup
from extractors import get_extractor, list_sources

TOKEN_RE = re.compile(r"[A-Za-zÆÅæœ]+")


def load_config(path):
    with open(path, 'r', encoding='utf-8') as f:
        return json.load(f)


def step_extract(config):
    """Step 1: Extract text from sources (extractors or local files)."""
    print("=== Step 1: Extract ===")
    work_dir = Path(config['work_dir'])
    work_dir.mkdir(parents=True, exist_ok=True)
    cache_dir = work_dir / 'cache'
    cache_dir.mkdir(exist_ok=True)
    
    for name, source_spec in config['sources'].items():
        if isinstance(source_spec, dict) and 'extractor' in source_spec:
            extractor_name = source_spec['extractor']
            book = source_spec['book']
            print(f"  {name}: extractor={extractor_name}, book={book}")
            
            ext = get_extractor(extractor_name)
            chapters = ext.extract_book(book, cache_dir=cache_dir)
            
            output = work_dir / f'{name}_segments.json'
            segments = {str(ch): {str(vs): text for vs, text in verses.items()}
                       for ch, verses in chapters.items()}
            with open(output, 'w', encoding='utf-8') as f:
                json.dump(segments, f, ensure_ascii=False, indent=2)
            
            total = sum(len(v) for v in chapters.values())
            print(f"    -> {len(chapters)} chapters, {total} verses -> {output.name}")
            
        else:
            source = Path(source_spec)
            output = work_dir / f'{name}_raw.txt'
            
            if source.suffix == '.html':
                extract_html(source, output)
            elif source.suffix == '.pdf':
                extract_pdf(source, output)
            elif source.suffix == '.txt':
                output.write_text(source.read_text(encoding='utf-8'), encoding='utf-8')
            else:
                print(f"  WARNING: Unknown format for {name}: {source.suffix}")
                continue
            
            print(f"  {name}: {source.name} -> {output.name}")


def extract_html(source, output):
    from html.parser import HTMLParser
    
    class TextExtractor(HTMLParser):
        def __init__(self):
            super().__init__()
            self.parts = []
            self.skip = 0
        
        def handle_starttag(self, tag, attrs):
            if tag in ('script', 'style', 'head'):
                self.skip += 1
            if self.skip:
                return
            if tag in ('p', 'br', 'div', 'tr', 'li', 'h1', 'h2', 'h3'):
                self.parts.append('\n')
        
        def handle_endtag(self, tag):
            if tag in ('script', 'style', 'head'):
                self.skip = max(0, self.skip - 1)
            if self.skip:
                return
            if tag in ('p', 'div', 'tr', 'li'):
                self.parts.append('\n')
        
        def handle_data(self, data):
            if not self.skip:
                self.parts.append(data)
    
    html = source.read_text(encoding='utf-8', errors='replace')
    parser = TextExtractor()
    parser.feed(html)
    text = ''.join(parser.parts)
    lines = [l.strip() for l in text.split('\n') if l.strip()]
    output.write_text('\n'.join(lines), encoding='utf-8')


def extract_pdf(source, output):
    import subprocess
    subprocess.run(
        ['pdftotext', '-layout', '-enc', 'UTF-8', str(source), str(output)],
        check=True
    )


def step_segment(config):
    """Step 2: Segment text into verses (only for local file sources)."""
    print("=== Step 2: Segment ===")
    work_dir = Path(config['work_dir'])
    rule = config.get('segment_rule', 'verse')
    
    for name, source_spec in config['sources'].items():
        segments_path = work_dir / f'{name}_segments.json'
        if segments_path.exists():
            with open(segments_path, 'r', encoding='utf-8') as f:
                segments = json.load(f)
            total = sum(len(v) for v in segments.values())
            print(f"  {name}: already segmented by extractor ({total} verses)")
            continue
        
        raw_path = work_dir / f'{name}_raw.txt'
        if not raw_path.exists():
            print(f"  SKIP {name}: {raw_path} not found")
            continue
        
        segments = segment_text(raw_path, rule, config)
        segments_str = {str(ch): {str(vs): text for vs, text in verses.items()}
                       for ch, verses in segments.items()}
        with open(segments_path, 'w', encoding='utf-8') as f:
            json.dump(segments_str, f, ensure_ascii=False, indent=2)
        
        total = sum(len(v) for v in segments.values())
        print(f"  {name}: {len(segments)} chapters, {total} segments -> {segments_path.name}")


def segment_text(raw_path, rule, config):
    with open(raw_path, 'r', encoding='utf-8') as f:
        lines = f.readlines()
    
    chapters = {}
    current_chapter = None
    current_verse = None
    current_text = []
    
    def save():
        nonlocal current_text
        if current_chapter is not None and current_verse is not None:
            text = ' '.join(current_text).strip()
            text = re.sub(r'\s+', ' ', text)
            if text:
                if current_chapter not in chapters:
                    chapters[current_chapter] = {}
                chapters[current_chapter][current_verse] = text
        current_text = []
    
    for line in lines:
        line = line.rstrip('\n\r')
        stripped = line.strip()
        if not stripped:
            continue
        
        m = re.match(r'^(\d{1,3})$', stripped)
        if m:
            num = int(m.group(1))
            if 1 <= num <= 150:
                save()
                current_chapter = num
                current_verse = None
                continue
        
        m = re.match(r'^(\d{1,3})\s+(.+)$', stripped)
        if m and current_chapter is not None:
            save()
            current_verse = int(m.group(1))
            current_text = [m.group(2)]
            continue
        
        if current_verse is not None:
            current_text.append(stripped)
    
    save()
    return chapters


def step_align(config):
    print("=== Step 3: Align ===")
    work_dir = Path(config['work_dir'])
    
    texts = {}
    for name in config['sources']:
        path = work_dir / f'{name}_segments.json'
        if path.exists():
            with open(path, 'r', encoding='utf-8') as f:
                raw = json.load(f)
            texts[name] = {int(k): {int(k2): v2 for k2, v2 in v.items()}
                          for k, v in raw.items()}
    
    if not texts:
        print("  ERROR: No segmented texts found")
        return
    
    ref_name = list(config['sources'].keys())[0]
    ref = texts[ref_name]
    
    rows = []
    for ch in sorted(ref.keys()):
        all_verses = set(ref[ch].keys())
        for name, text in texts.items():
            if ch in text:
                all_verses |= set(text[ch].keys())
        
        for vs in sorted(all_verses):
            row = {'chapter': ch, 'verse': vs}
            for name in config['sources']:
                row[name] = texts.get(name, {}).get(ch, {}).get(vs, '')
            rows.append(row)
    
    output = work_dir / 'aligned.json'
    with open(output, 'w', encoding='utf-8') as f:
        json.dump(rows, f, ensure_ascii=False, indent=2)
    
    print(f"  {len(rows)} aligned rows -> {output.name}")
    
    for name in config['sources']:
        missing = sum(1 for r in rows if not r.get(name, ''))
        if missing:
            print(f"  WARNING: {name} missing {missing} verses")


def step_csv(config):
    print("=== Step 4: CSV ===")
    work_dir = Path(config['work_dir'])
    
    aligned_path = work_dir / 'aligned.json'
    with open(aligned_path, 'r', encoding='utf-8') as f:
        rows = json.load(f)
    
    source_names = list(config['sources'].keys())
    csv_path = work_dir / f"{config.get('csv_name', 'text')}.csv"
    
    import html as html_module
    
    with open(csv_path, 'w', encoding='utf-8', newline='') as f:
        f.write('|'.join(source_names) + '\n')
        
        for row in rows:
            cols = []
            for name in source_names:
                text = row.get(name, '')
                text = text.replace('|', '/')
                text = re.sub(r'\s+', ' ', text).strip()
                text = html_module.unescape(text)
                if not text:
                    text = f"[brak {row['chapter']}:{row['verse']}]"
                cols.append(text)
            f.write('|'.join(cols) + '\n')
    
    print(f"  {len(rows)} rows -> {csv_path.name}")
    
    idx = []
    for i, row in enumerate(rows, 1):
        idx.append({
            'nr': i,
            'rozdzial': row['chapter'],
            'werset': row['verse'],
            'idiomy': []
        })
    
    idx_path = work_dir / 'idx.json'
    with open(idx_path, 'w', encoding='utf-8') as f:
        json.dump(idx, f, ensure_ascii=False, indent=2)
    print(f"  idx.json -> {idx_path.name}")


def step_forms(config):
    print("=== Step 5: Forms ===")
    work_dir = Path(config['work_dir'])
    
    csv_path = work_dir / f"{config.get('csv_name', 'text')}.csv"
    latin_col = list(config['sources'].keys())[0]
    
    from collections import Counter
    forms = Counter()
    
    with open(csv_path, 'r', encoding='utf-8') as f:
        header = f.readline()
        cols = header.strip().split('|')
        latin_idx = cols.index(latin_col) if latin_col in cols else 0
        
        for line in f:
            line = line.rstrip('\n\r')
            if not line:
                continue
            parts = line.split('|')
            if len(parts) <= latin_idx:
                continue
            latin = parts[latin_idx]
            if latin.startswith('[brak'):
                continue
            for m in TOKEN_RE.finditer(latin):
                forms[m.group().lower()] += 1
    
    output = work_dir / 'unique_forms.txt'
    with open(output, 'w', encoding='utf-8') as f:
        for form, count in sorted(forms.items(), key=lambda x: (-x[1], x[0])):
            f.write(f'{form}\t{count}\n')
    
    print(f"  {len(forms)} unique forms -> {output.name}")


def step_translate(config):
    print("=== Step 6: Translate ===")
    work_dir = Path(config['work_dir'])
    
    forms = {}
    with open(work_dir / 'unique_forms.txt', 'r', encoding='utf-8') as f:
        for line in f:
            parts = line.strip().split('\t')
            if len(parts) == 2:
                forms[parts[0]] = int(parts[1])
    
    print(f"  Total forms: {len(forms)}")
    
    lookup = DictionaryLookup()
    found, missing = lookup.translate_batch(list(forms.keys()), skip_kazojc=True)
    
    print(f"  Found in dictionaries: {len(found)} ({len(found)/len(forms)*100:.1f}%)")
    print(f"  Need machine translation: {len(missing)} ({len(missing)/len(forms)*100:.1f}%)")
    
    from collections import Counter
    sources = Counter(r['source'] for r in found.values())
    print(f"\n  Source breakdown:")
    for src, count in sources.most_common():
        print(f"    {src}: {count}")
    
    with open(work_dir / 'translations_found.json', 'w', encoding='utf-8') as f:
        json.dump(found, f, ensure_ascii=False, indent=2)
    
    with open(work_dir / 'translations_missing.txt', 'w', encoding='utf-8') as f:
        for word in sorted(missing, key=lambda w: -forms.get(w, 0)):
            f.write(f'{word}\t{forms.get(word, 0)}\n')
    
    if missing:
        print(f"\n  Top 20 needing machine translation:")
        for word in sorted(missing, key=lambda w: -forms.get(w, 0))[:20]:
            print(f"    {word}: {forms.get(word, 0)}")
    
    print(f"\n  Results -> translations_found.json, translations_missing.txt")


def step_dict(config):
    print("=== Step 7: Dictionary ===")
    work_dir = Path(config['work_dir'])
    
    found_path = work_dir / 'translations_found.json'
    if not found_path.exists():
        print("  ERROR: Run --step translate first")
        return
    
    with open(found_path, 'r', encoding='utf-8') as f:
        found = json.load(f)
    
    lemmas = {}
    for word, result in found.items():
        lemma = result['lemma']
        if lemma not in lemmas:
            lemmas[lemma] = {
                'forma_podstawowa': lemma,
                'tlumaczenie': result['translation'].split('(')[0].strip(),
                'formy': []
            }
            if result.get('proper_noun'):
                lemmas[lemma]['proprium'] = True
        
        form_entry = {
            'forma': word,
            'tlumaczenie': result['translation']
        }
        if result.get('proper_noun'):
            form_entry['proprium'] = True
        if result.get('confidence') == 'low':
            form_entry['pewnosc'] = 'niska'
        lemmas[lemma]['formy'].append(form_entry)
    
    result = sorted(lemmas.values(), key=lambda x: x['forma_podstawowa'])
    
    output = work_dir / 'slownik.json'
    with open(output, 'w', encoding='utf-8') as f:
        json.dump(result, f, ensure_ascii=False, indent=1)
    
    total_forms = sum(len(e['formy']) for e in result)
    print(f"  {len(result)} lemmas, {total_forms} forms -> {output.name}")


def step_db(config):
    print("=== Step 8: Database ===")
    import subprocess
    result = subprocess.run(
        [sys.executable, 'tools/build_db.py'],
        capture_output=True,
        text=True,
        cwd=Path(__file__).resolve().parent.parent
    )
    print(result.stdout)
    if result.returncode != 0:
        print(result.stderr)
        print("  ERROR: Database build failed")


STEPS = {
    'extract': step_extract,
    'segment': step_segment,
    'align': step_align,
    'csv': step_csv,
    'forms': step_forms,
    'translate': step_translate,
    'dict': step_dict,
    'db': step_db,
}

ALL_STEPS = ['extract', 'segment', 'align', 'csv', 'forms', 'translate', 'dict', 'db']


def main():
    parser = argparse.ArgumentParser(description='Add a new text to Latin Learner')
    parser.add_argument('--config', required=True, help='Path to config JSON')
    parser.add_argument('--step', choices=ALL_STEPS + ['all'], default='all',
                       help='Pipeline step to run (default: all)')
    args = parser.parse_args()
    
    config = load_config(args.config)
    
    if args.step == 'all':
        for step in ALL_STEPS:
            STEPS[step](config)
            print()
    else:
        STEPS[args.step](config)


if __name__ == '__main__':
    main()
