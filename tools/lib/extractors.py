#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Source-specific extractors for Bible texts.

Each extractor fetches from a known source and returns a standard format:
    {chapter_number: {verse_number: text}}

Supported sources:
    - vatican:  Nova Vulgata from vatican.va
    - wujek:    Biblia Wujka (1923) from pl.wikisource.org
    - deon:     Biblia Tysiąclecia from biblia.deon.pl

Usage:
    from extractors import get_extractor
    ext = get_extractor('vatican')
    chapters = ext.extract_book('actus-apostolorum')
    # Returns: {1: {1: "Primum quidem...", 2: "usque in diem..."}, ...}
"""
import re
import json
import subprocess
import urllib.parse
from html.parser import HTMLParser
from pathlib import Path

# ============================================================================
# HTTP fetching
# ============================================================================

def fetch_url(url, output_path=None, encoding=None):
    """Fetch a URL and return the text content."""
    if output_path:
        subprocess.run(['curl', '-sL', url, '-o', str(output_path)], check=True)
        with open(output_path, 'rb') as f:
            data = f.read()
    else:
        result = subprocess.run(['curl', '-sL', url], capture_output=True)
        data = result.stdout
    
    if encoding:
        return data.decode(encoding, errors='replace')
    
    # Try common encodings
    for enc in ['utf-8', 'iso-8859-2', 'cp1250', 'latin-1']:
        try:
            return data.decode(enc)
        except:
            continue
    return data.decode('utf-8', errors='replace')

# ============================================================================
# HTML text extraction utility
# ============================================================================

class TextExtractor(HTMLParser):
    """Extract plain text from HTML, preserving line breaks."""
    
    def __init__(self):
        super().__init__()
        self.parts = []
        self.skip_depth = 0
        self.skip_tags = {'script', 'style', 'head'}
    
    def handle_starttag(self, tag, attrs):
        if tag in self.skip_tags:
            self.skip_depth += 1
        if self.skip_depth:
            return
        if tag in ('p', 'br', 'div', 'tr', 'li', 'h1', 'h2', 'h3', 'h4', 'section'):
            self.parts.append('\n')
    
    def handle_endtag(self, tag):
        if tag in self.skip_tags:
            self.skip_depth = max(0, self.skip_depth - 1)
        if self.skip_depth:
            return
        if tag in ('p', 'div', 'tr', 'li', 'h1', 'h2', 'h3', 'h4', 'section'):
            self.parts.append('\n')
    
    def handle_data(self, data):
        if not self.skip_depth:
            self.parts.append(data)
    
    def get_text(self):
        return ''.join(self.parts)


def html_to_lines(html):
    """Convert HTML to a list of non-empty text lines."""
    parser = TextExtractor()
    parser.feed(html)
    text = parser.get_text()
    # Decode HTML entities
    text = text.replace('&nbsp;', ' ')
    text = text.replace('&quot;', '"')
    text = text.replace('&amp;', '&')
    text = text.replace('&lt;', '<')
    text = text.replace('&gt;', '>')
    text = text.replace('&bdquo;', '"')
    text = text.replace('&rdquo;', '"')
    text = text.replace('&laquo;', '"')
    text = text.replace('&raquo;', '"')
    lines = [l.strip() for l in text.split('\n') if l.strip()]
    return lines

# ============================================================================
# Vatican Nova Vulgata extractor
# ============================================================================

class VaticanExtractor:
    """Extract books from Nova Vulgata (vatican.va).
    
    Book pages have chapters as standalone numbers and verses as
    'N text...' lines. The generic segmenter handles this format.
    """
    
    BASE_URL = 'https://www.vatican.va/archive/bible/nova_vulgata/documents/'
    INDEX_URL = BASE_URL + 'nova-vulgata_novum-testamentum_lt.html'
    
    # Map of common book names to URL slugs
    BOOKS = {
        'mateusz': 'nova-vulgata_nt_evang-matthaeum_lt.html',
        'marek': 'nova-vulgata_nt_evang-marcum_lt.html',
        'lukasz': 'nova-vulgata_nt_evang-lucam_lt.html',
        'jan': 'nova-vulgata_nt_evang-ioannem_lt.html',
        'dzieje': 'nova-vulgata_nt_actus-apostolorum_lt.html',
        'rzymian': 'nova-vulgata_nt_epist-romanos_lt.html',
        '1-koryntian': 'nova-vulgata_nt_epist-i-corinthios_lt.html',
        '2-koryntian': 'nova-vulgata_nt_epist-ii-corinthios_lt.html',
        'galatow': 'nova-vulgata_nt_epist-galatas_lt.html',
        'efezjan': 'nova-vulgata_nt_epist-ephesios_lt.html',
        'filipian': 'nova-vulgata_nt_epist-philippenses_lt.html',
        'kolosan': 'nova-vulgata_nt_epist-colossenses_lt.html',
        '1-tesaloniczan': 'nova-vulgata_nt_epist-i-thessalonicenses_lt.html',
        '2-tesaloniczan': 'nova-vulgata_nt_epist-ii-thessalonicenses_lt.html',
        '1-tymoteusza': 'nova-vulgata_nt_epist-i-timotheum_lt.html',
        '2-tymoteusza': 'nova-vulgata_nt_epist-ii-timotheum_lt.html',
        'tytusa': 'nova-vulgata_nt_epist-titum_lt.html',
        'filemona': 'nova-vulgata_nt_epist-philemonem_lt.html',
        'hebrajczykow': 'nova-vulgata_nt_epist-hebraeos_lt.html',
        'jakuba': 'nova-vulgata_nt_epist-iacobi_lt.html',
        '1-piotra': 'nova-vulgata_nt_epist-i-petri_lt.html',
        '2-piotra': 'nova-vulgata_nt_epist-ii-petri_lt.html',
        '1-jana': 'nova-vulgata_nt_epist-i-ioannis_lt.html',
        '2-jana': 'nova-vulgata_nt_epist-ii-ioannis_lt.html',
        '3-jana': 'nova-vulgata_nt_epist-iii-ioannis_lt.html',
        'judy': 'nova-vulgata_nt_epist-iudae_lt.html',
        'apokalipsa': 'nova-vulgata_nt_apocalypsis-ioannis_lt.html',
    }
    
    def list_books(self):
        """Fetch the NT index and return available books."""
        html = fetch_url(self.INDEX_URL)
        links = re.findall(r'href="([^"]+)"[^>]*>([^<]+)</a>', html)
        books = {}
        for href, text in links:
            if 'nova-vulgata_nt_' in href and 'index' not in href:
                name = text.strip()
                books[name] = href
        return books
    
    def extract_book(self, book_slug, cache_dir=None):
        """
        Extract a book by its URL slug (e.g., 'nova-vulgata_nt_actus-apostolorum_lt.html')
        or by Polish name (e.g., 'dzieje').
        
        Returns: {chapter: {verse: text}}
        """
        # Resolve book name to slug
        if book_slug in self.BOOKS:
            slug = self.BOOKS[book_slug]
        elif book_slug.endswith('.html'):
            slug = book_slug
        else:
            slug = book_slug + '.html'
        
        url = self.BASE_URL + slug
        
        if cache_dir:
            cache_path = Path(cache_dir) / slug
            if cache_path.exists():
                html = cache_path.read_text(encoding='utf-8', errors='replace')
            else:
                html = fetch_url(url, cache_path)
        else:
            html = fetch_url(url)
        
        return self._parse_book_html(html)
    
    def _parse_book_html(self, html):
        """Parse Vatican book HTML into {chapter: {verse: text}}."""
        lines = html_to_lines(html)
        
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
            # Skip navigation and headers
            if any(x in line for x in ['Nova Vulgata', 'Index', 'Copyright', '©', 'vatican.va']):
                continue
            if re.match(r'^\d+ \d+ \d+', line):  # Chapter navigation
                continue
            
            # Chapter number (standalone)
            m = re.match(r'^(\d{1,3})$', line)
            if m:
                num = int(m.group(1))
                if 1 <= num <= 150:
                    save()
                    current_chapter = num
                    current_verse = None
                    continue
            
            # Verse start: number + text
            m = re.match(r'^(\d{1,3})\s+(.+)$', line)
            if m and current_chapter is not None:
                save()
                current_verse = int(m.group(1))
                current_text = [m.group(2)]
                continue
            
            # Continuation
            if current_verse is not None:
                current_text.append(line)
        
        save()
        return chapters

# ============================================================================
# Wikisource Wujek extractor
# ============================================================================

class WikisourceWujekExtractor:
    """Extract books from Biblia Wujka (1923) on pl.wikisource.org.
    
    Book pages use <span id="chapter:verse"> markers for verses.
    Uses the MediaWiki API to get parsed HTML.
    """
    
    API_URL = 'https://pl.wikisource.org/w/api.php'
    BASE_URL = 'https://pl.wikisource.org/wiki/'
    
    # Map of Polish book names to Wikisource page names
    BOOKS = {
        'mateusz': 'Ewangelia_wg_św._Mateusza',
        'marek': 'Ewangelia_wg_św._Marka',
        'lukasz': 'Ewangelia_wg_św._Łukasza',
        'jan': 'Ewangelia_wg_św._Jana',
        'dzieje': 'Dzieje_Apostolskie',
        'rzymian': 'List_do_Rzymian',
        '1-koryntian': 'Pierwszy_List_do_Koryntian',
        '2-koryntian': 'Drugi_List_do_Koryntian',
        'galatow': 'List_do_Galatów',
        'efezjan': 'List_do_Efezjan',
        'filipian': 'List_do_Filipian',
        'kolosan': 'List_do_Kolosan',
        '1-tesaloniczan': 'Pierwszy_List_do_Tesaloniczan',
        '2-tesaloniczan': 'Drugi_List_do_Tesaloniczan',
        '1-tymoteusza': 'Pierwszy_List_do_Tymoteusza',
        '2-tymoteusza': 'Drugi_List_do_Tymoteusza',
        'tytusa': 'List_do_Tytusa',
        'filemona': 'List_do_Filemona',
        'hebrajczykow': 'List_do_Hebrajczyków',
        'jakuba': 'List_św._Jakuba',
        '1-piotra': 'Pierwszy_List_św._Piotra',
        '2-piotra': 'Drugi_List_św._Piotra',
        '1-jana': 'Pierwszy_List_św._Jana',
        '2-jana': 'Drugi_List_św._Jana',
        '3-jana': 'Trzeci_List_św._Jana',
        'judy': 'List_św._Judy',
        'apokalipsa': 'Apokalipsa_św._Jana',
    }
    
    def extract_book(self, book_name, cache_dir=None):
        """
        Extract a book by Polish name (e.g., 'dzieje').
        
        Returns: {chapter: {verse: text}}
        """
        if book_name in self.BOOKS:
            page_name = self.BOOKS[book_name]
        else:
            page_name = book_name
        
        # Use the "całość" (complete) version
        full_page = f'Biblia_Wujka_(1923)/{page_name}_(całość)'
        
        # Fetch via API
        api_url = (
            f'{self.API_URL}?action=parse'
            f'&page={urllib.parse.quote(full_page)}'
            f'&prop=text&format=json&formatversion=2'
        )
        
        if cache_dir:
            cache_path = Path(cache_dir) / f'wujek_{book_name}.json'
            if cache_path.exists():
                with open(cache_path, 'r', encoding='utf-8') as f:
                    data = json.load(f)
            else:
                result = subprocess.run(['curl', '-sL', api_url], capture_output=True)
                data = json.loads(result.stdout.decode('utf-8'))
                with open(cache_path, 'w', encoding='utf-8') as f:
                    json.dump(data, f, ensure_ascii=False)
        else:
            result = subprocess.run(['curl', '-sL', api_url], capture_output=True)
            data = json.loads(result.stdout.decode('utf-8'))
        
        html = data['parse']['text']
        return self._parse_wujek_html(html)
    
    def _parse_wujek_html(self, html):
        """Parse Wikisource Wujek HTML using span id='chapter:verse' markers."""
        # Remove unwanted sections
        html = re.sub(r'<style.*?</style>', '', html, flags=re.DOTALL)
        html = re.sub(r'<table class="infobox.*?</table>', '', html, flags=re.DOTALL)
        html = re.sub(r'<div class="mw-references-wrap.*', '', html, flags=re.DOTALL)
        html = re.sub(r'<ol class="mw-references.*', '', html, flags=re.DOTALL)
        
        chapters = {}
        
        # Find all verse spans: <span id="chapter:verse">
        # Verse text follows until the next span or end
        pattern = re.compile(r'<span[^>]*id="(\d+):(\d+)"[^>]*>')
        matches = list(pattern.finditer(html))
        
        for i, match in enumerate(matches):
            chapter = int(match.group(1))
            verse = int(match.group(2))
            start = match.end()
            
            # Find end: next verse span or end of content
            if i + 1 < len(matches):
                end = matches[i + 1].start()
            else:
                end = len(html)
            
            verse_html = html[start:end]
            text = self._clean_verse_html(verse_html)
            
            if text:
                if chapter not in chapters:
                    chapters[chapter] = {}
                chapters[chapter][verse] = text
        
        return chapters
    
    def _clean_verse_html(self, html):
        """Clean HTML from a verse, removing tags and footnotes."""
        # Remove footnote references
        text = re.sub(r'<sup[^>]*class="reference".*?</sup>', '', html, flags=re.DOTALL)
        text = re.sub(r'<sup.*?</sup>', '', text, flags=re.DOTALL)
        # Remove correction spans
        text = re.sub(r'<span[^>]*class="n0k[h]?".*?</span>', '', text, flags=re.DOTALL)
        # Remove all remaining tags
        text = re.sub(r'<[^>]+>', '', text)
        # Decode entities
        text = text.replace('&nbsp;', ' ')
        text = text.replace('&#160;', ' ')
        text = re.sub(r'&#\d+;', '', text)
        # Remove leading verse number
        text = re.sub(r'^\d+\s+', '', text)
        # Normalize whitespace
        text = re.sub(r'\s+', ' ', text).strip()
        return text

# ============================================================================
# biblia.deon.pl extractor (Biblia Tysiąclecia)
# ============================================================================

class DeonExtractor:
    """Extract chapters from Biblia Tysiąclecia on biblia.deon.pl.
    
    Chapter pages use <a name="W<verse>"></a><span class="werset"><verse></span>
    markers. Chapter IDs are sequential across the whole Bible.
    """
    
    BASE_URL = 'https://biblia.deon.pl/'
    
    # Chapter ID ranges for NT books (approximate, may need verification)
    # These are the starting chapter IDs for each book
    BOOK_START_IDS = {
        'mateusz': 1,
        'marek': 29,
        'lukasz': 45,
        'jan': 69,
        'dzieje': 378,  # Acts starts at id=378
        'rzymian': 406,
        # Add more as needed
    }
    
    # Number of chapters per NT book
    BOOK_CHAPTERS = {
        'mateusz': 28,
        'marek': 16,
        'lukasz': 24,
        'jan': 21,
        'dzieje': 28,
        'rzymian': 16,
    }
    
    def extract_book(self, book_name, cache_dir=None):
        """
        Extract a book by Polish name (e.g., 'dzieje').
        
        Returns: {chapter: {verse: text}}
        """
        if book_name not in self.BOOK_START_IDS:
            raise ValueError(f'Unknown book: {book_name}. Known: {list(self.BOOK_START_IDS.keys())}')
        
        start_id = self.BOOK_START_IDS[book_name]
        num_chapters = self.BOOK_CHAPTERS[book_name]
        
        chapters = {}
        for ch in range(1, num_chapters + 1):
            chapter_id = start_id + ch - 1
            verses = self._extract_chapter(chapter_id, cache_dir)
            if verses:
                chapters[ch] = verses
        
        return chapters
    
    def _extract_chapter(self, chapter_id, cache_dir=None):
        """Extract a single chapter by ID."""
        url = f'{self.BASE_URL}rozdzial.php?id={chapter_id}'
        
        if cache_dir:
            cache_path = Path(cache_dir) / f'deon_{chapter_id}.html'
            if cache_path.exists():
                with open(cache_path, 'rb') as f:
                    data = f.read()
            else:
                subprocess.run(['curl', '-sL', url, '-o', str(cache_path)], check=True)
                with open(cache_path, 'rb') as f:
                    data = f.read()
        else:
            result = subprocess.run(['curl', '-sL', url], capture_output=True)
            data = result.stdout
        
        # Decode (deon.pl uses ISO-8859-2)
        html = None
        for enc in ['iso-8859-2', 'utf-8', 'cp1250']:
            try:
                html = data.decode(enc)
                break
            except:
                continue
        if html is None:
            html = data.decode('utf-8', errors='replace')
        
        return self._parse_chapter_html(html)
    
    def _parse_chapter_html(self, html):
        """Parse deon.pl chapter HTML using anchor-based verse markers."""
        verses = {}
        
        # Pattern: <a name="W<N>"></a><span class="werset">N&nbsp;</span>
        pattern = re.compile(r'<a name="W(\d+)"></a><span class="werset">\d+&nbsp;</span>')
        matches = list(pattern.finditer(html))
        
        for i, match in enumerate(matches):
            verse_num = int(match.group(1))
            start = match.end()
            
            if i + 1 < len(matches):
                end = matches[i + 1].start()
            else:
                # Last verse - find end of content
                end_match = re.search(r'</div>\s*<div class="navigation"', html[start:])
                if end_match:
                    end = start + end_match.start()
                else:
                    end = len(html)
            
            verse_html = html[start:end]
            text = self._clean_verse_html(verse_html)
            
            if text:
                verses[verse_num] = text
        
        return verses
    
    def _clean_verse_html(self, html):
        """Clean HTML from a verse."""
        # Remove footnote references
        text = re.sub(r'<sup>.*?</sup>', '', html, flags=re.DOTALL)
        text = re.sub(r'<przypis[^>]*/>', '', text)
        text = re.sub(r'<przypis[^>]*>.*?</przypis>', '', text, flags=re.DOTALL)
        # Remove all tags
        text = re.sub(r'<[^>]+>', '', text)
        # Decode entities
        text = text.replace('&nbsp;', ' ')
        text = text.replace('&laquo;', '"')
        text = text.replace('&raquo;', '"')
        text = text.replace('&quot;', '"')
        text = text.replace('&amp;', '&')
        text = text.replace('&lt;', '<')
        text = text.replace('&gt;', '>')
        text = text.replace('&bdquo;', '"')
        text = text.replace('&rdquo;', '"')
        # Normalize whitespace
        text = re.sub(r'\s+', ' ', text).strip()
        # Remove leading verse number
        text = re.sub(r'^\d+\s+', '', text)
        return text

# ============================================================================
# Factory function
# ============================================================================

EXTRACTORS = {
    'vatican': VaticanExtractor,
    'wujek': WikisourceWujekExtractor,
    'deon': DeonExtractor,
}

def get_extractor(source_name):
    """Get an extractor by name ('vatican', 'wujek', 'deon')."""
    if source_name not in EXTRACTORS:
        raise ValueError(f'Unknown source: {source_name}. Available: {list(EXTRACTORS.keys())}')
    return EXTRACTORS[source_name]()

def list_sources():
    """List available source names."""
    return list(EXTRACTORS.keys())


if __name__ == '__main__':
    # Quick test
    import sys
    if len(sys.argv) > 2:
        source = sys.argv[1]
        book = sys.argv[2]
        ext = get_extractor(source)
        chapters = ext.extract_book(book, cache_dir='text_onboarding/acts/extractor_cache')
        total = sum(len(v) for v in chapters.values())
        print(f'{source}/{book}: {len(chapters)} chapters, {total} verses')
        for ch in sorted(chapters.keys())[:3]:
            print(f'  Ch {ch}: {len(chapters[ch])} verses')
    else:
        print('Usage: python extractors.py <source> <book>')
        print(f'Sources: {list_sources()}')
