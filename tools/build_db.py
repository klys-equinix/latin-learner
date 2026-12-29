#!/usr/bin/env python3
"""Build app/src/main/assets/database/latin.db from text_onboarding/texts.json and the files it names.

Usage: python3 -I tools/build_db.py
Python stdlib only. Fails loudly on any mismatch.

text_onboarding/texts.json lists the texts in the app. Each entry names:
  id, title, sort_order, expected_verses,
  csv     -- "latin|literary|modern" (header row; modern column may be empty, literary may not)
  verses  -- JSON list {nr, rozdzial, werset, idiomy} in verse order
Verse ids are global: text 1 gets 1..N, the next text continues after it.
Lemmas and forms are shared by all texts (one vocabulary).
"""
import csv
import json
import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WORK = ROOT / "text_onboarding"
OUT = ROOT / "app/src/main/assets/database/latin.db"
MANIFEST = WORK / "texts.json"

SCHEMA_VERSION = 3
TOKEN_RE = re.compile(r"[A-Za-zÆÅæœ]+")
STRAY_NUMBER_RE = re.compile(r"\s+\d+\s*$")

DDL = """
CREATE TABLE texts(id INTEGER NOT NULL PRIMARY KEY, title TEXT NOT NULL, sort_order INTEGER NOT NULL,
  has_modern_translation INTEGER NOT NULL);
CREATE TABLE chapters(id INTEGER NOT NULL PRIMARY KEY, text_id INTEGER NOT NULL, number INTEGER NOT NULL);
CREATE INDEX index_chapters_text_id ON chapters(text_id);
CREATE TABLE verses(id INTEGER NOT NULL PRIMARY KEY, chapter_id INTEGER NOT NULL,
  verse INTEGER NOT NULL, latin TEXT NOT NULL, modern_translation TEXT, literary_translation TEXT NOT NULL);
CREATE INDEX index_verses_chapter_id ON verses(chapter_id);
CREATE TABLE lemmas(id INTEGER NOT NULL PRIMARY KEY, headword TEXT NOT NULL, translation TEXT NOT NULL,
  proper_noun INTEGER NOT NULL DEFAULT 0);
CREATE TABLE forms(form TEXT NOT NULL PRIMARY KEY, lemma_id INTEGER NOT NULL, translation TEXT NOT NULL,
  low_confidence INTEGER NOT NULL);
CREATE INDEX index_forms_lemma_id ON forms(lemma_id);
CREATE TABLE idioms(id INTEGER NOT NULL PRIMARY KEY, verse_id INTEGER NOT NULL, latin TEXT NOT NULL,
  translation TEXT NOT NULL, note TEXT NOT NULL, start_char INTEGER NOT NULL, end_char INTEGER NOT NULL);
CREATE INDEX index_idioms_verse_id ON idioms(verse_id);
"""


def fail(msg):
    sys.exit("ERROR: " + msg)


def load_verses(path, expected):
    """Returns [(latin, literary, modern_or_None)] in file order."""
    with open(path, encoding="utf-8", newline="") as f:
        reader = csv.reader(f, delimiter="|", quoting=csv.QUOTE_NONE)
        header = next(reader)
        rows = [r for r in reader if r]
    if len(header) != 3:
        fail(f"{path.name}: unexpected header {header}")
    if len(rows) != expected:
        fail(f"{path.name}: expected {expected} rows, got {len(rows)}")
    out = []
    for i, r in enumerate(rows, 1):
        if len(r) != 3:
            fail(f"{path.name} row {i}: expected 3 columns, got {len(r)}")
        latin, literary, modern = (c.strip() for c in r)
        literary = STRAY_NUMBER_RE.sub("", literary)
        if not latin or not literary:
            fail(f"{path.name} row {i}: latin and literary translation are required")
        out.append((latin, literary, modern or None))
    return out


def main():
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    if not manifest:
        fail("texts.json is empty")
    if len({t["id"] for t in manifest}) != len(manifest):
        fail("duplicate text id in texts.json")
    dictionary = json.loads((WORK / "dictionaries" / "slownik_lacina.json").read_text(encoding="utf-8"))

    OUT.parent.mkdir(parents=True, exist_ok=True)
    if OUT.exists():
        OUT.unlink()
    con = sqlite3.connect(OUT)
    con.executescript(DDL)

    # texts + verses (+ idioms, inserted after the token check)
    text_rows = []
    chapter_rows = []
    verse_rows = []
    idiom_pending = []  # (verse_id, entry)
    latin_by_id = {}
    verse_offset = 0
    chapter_offset = 0
    for spec in manifest:
        index = json.loads((WORK / spec["verses"]).read_text(encoding="utf-8"))
        expected = spec["expected_verses"]
        if len(index) != expected:
            fail(f"text {spec['id']}: {spec['verses']} has {len(index)} entries, expected {expected}")
        if [e["nr"] for e in index] != list(range(1, expected + 1)):
            fail(f"text {spec['id']}: nr is not 1..{expected} in order")
        verses = load_verses(WORK / spec["csv"], expected)
        has_modern = any(modern for _, _, modern in verses)
        text_rows.append((spec["id"], spec["title"], spec["sort_order"], int(has_modern)))

        # chapters: unique global id per (text, chapter number)
        numbers = sorted({e["rozdzial"] for e in index})
        chapter_id_of = {}
        for number in numbers:
            chapter_offset += 1
            chapter_id_of[number] = chapter_offset
            chapter_rows.append((chapter_offset, spec["id"], number))

        for entry in index:
            latin, literary, modern = verses[entry["nr"] - 1]
            verse_id = verse_offset + entry["nr"]
            verse_rows.append(
                (verse_id, chapter_id_of[entry["rozdzial"]], entry["werset"], latin, modern, literary)
            )
            latin_by_id[verse_id] = latin
            idiom_pending.append((verse_id, entry))
        verse_offset += expected
    con.executemany("INSERT INTO texts VALUES (?,?,?,?)", text_rows)
    con.executemany("INSERT INTO chapters VALUES (?,?,?)", chapter_rows)
    con.executemany("INSERT INTO verses VALUES (?,?,?,?,?,?)", verse_rows)

    # lemmas + forms (shared by all texts)
    forms = {}
    for lemma_id, lemma in enumerate(dictionary, 1):
        lemma_proper = 1 if (lemma.get("proprium") or any(f.get("proprium") for f in lemma["formy"])) else 0
        con.execute(
            "INSERT INTO lemmas VALUES (?,?,?,?)",
            (lemma_id, lemma["forma_podstawowa"], lemma["tlumaczenie"], lemma_proper),
        )
        for f in lemma["formy"]:
            key = f["forma"].lower()
            if key in forms:
                fail(f"duplicate form {key!r}")
            low = 1 if f.get("pewnosc") == "niska" else 0
            forms[key] = (key, lemma_id, f["tlumaczenie"], low)
    con.executemany("INSERT INTO forms VALUES (?,?,?,?)", forms.values())

    # every token of every text resolvable
    missing = set()
    for latin in latin_by_id.values():
        for m in TOKEN_RE.finditer(latin):
            if m.group().lower() not in forms:
                missing.add(m.group().lower())
    if missing:
        fail(f"tokens without form: {sorted(missing)[:20]}")

    # idioms
    idiom_rows = []
    idiom_id = 0
    for verse_id, entry in idiom_pending:
        latin = latin_by_id[verse_id]
        for idi in entry["idiomy"]:
            start = latin.find(idi["lacina"])
            if start < 0:
                fail(f"idiom not in verse {verse_id}: {idi['lacina']!r}")
            end = start + len(idi["lacina"])
            idiom_id += 1
            idiom_rows.append(
                (idiom_id, verse_id, idi["lacina"], idi["tlumaczenie"],
                 idi.get("uwaga", ""), start, end)
            )
    con.executemany("INSERT INTO idioms VALUES (?,?,?,?,?,?,?)", idiom_rows)

    con.execute(f"PRAGMA user_version = {SCHEMA_VERSION}")
    con.commit()

    # self-checks
    for (verse_id, latin, start, end, text) in con.execute(
        "SELECT i.verse_id, v.latin, i.start_char, i.end_char, i.latin "
        "FROM idioms i JOIN verses v ON v.id = i.verse_id"
    ):
        if latin[start:end] != text:
            fail(f"idiom span mismatch in verse {verse_id}")
    if con.execute("SELECT count(*) FROM verses WHERE literary_translation GLOB '*[0-9]'").fetchone()[0]:
        fail("stray verse numbers left in literary_translation")
    if con.execute("SELECT count(*) FROM verses WHERE chapter_id NOT IN (SELECT id FROM chapters)").fetchone()[0]:
        fail("verse with unknown chapter")
    counts = {t: con.execute(f"SELECT count(*) FROM {t}").fetchone()[0]
              for t in ("texts", "chapters", "verses", "lemmas", "forms", "idioms")}
    con.execute("VACUUM")
    con.close()
    print(counts)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
