#!/usr/bin/env python3
"""Build app/src/main/assets/database/latin.db from the files in work/.

Usage: python3 -I tools/build_db.py
Python stdlib only. Fails loudly on any mismatch.
"""
import csv
import json
import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WORK = ROOT / "work"
OUT = ROOT / "app/src/main/assets/database/latin.db"

EXPECTED_VERSES = 1151
TOKEN_RE = re.compile(r"[A-Za-zÆÅæœ]+")
STRAY_NUMBER_RE = re.compile(r"\s+\d+\s*$")

DDL = """
CREATE TABLE verses(id INTEGER NOT NULL PRIMARY KEY, chapter INTEGER NOT NULL, verse INTEGER NOT NULL,
  latin TEXT NOT NULL, machine_translation TEXT NOT NULL, literary_translation TEXT NOT NULL);
CREATE INDEX index_verses_chapter ON verses(chapter);
CREATE TABLE lemmas(id INTEGER NOT NULL PRIMARY KEY, headword TEXT NOT NULL, translation TEXT NOT NULL);
CREATE TABLE forms(form TEXT NOT NULL PRIMARY KEY, lemma_id INTEGER NOT NULL, translation TEXT NOT NULL,
  low_confidence INTEGER NOT NULL);
CREATE INDEX index_forms_lemma_id ON forms(lemma_id);
CREATE TABLE idioms(id INTEGER NOT NULL PRIMARY KEY, verse_id INTEGER NOT NULL, latin TEXT NOT NULL,
  translation TEXT NOT NULL, note TEXT NOT NULL, start_char INTEGER NOT NULL, end_char INTEGER NOT NULL);
CREATE INDEX index_idioms_verse_id ON idioms(verse_id);
"""


def fail(msg):
    sys.exit("ERROR: " + msg)


def load_verses():
    with open(WORK / "luke_lacina_wujek_pl.csv", encoding="utf-8", newline="") as f:
        reader = csv.reader(f, delimiter="|", quoting=csv.QUOTE_NONE)
        header = next(reader)
        rows = [r for r in reader if r]
    if len(header) != 3:
        fail(f"unexpected header {header}")
    if len(rows) != EXPECTED_VERSES:
        fail(f"expected {EXPECTED_VERSES} rows, got {len(rows)}")
    out = []
    for i, r in enumerate(rows, 1):
        if len(r) != 3:
            fail(f"row {i}: expected 3 columns, got {len(r)}")
        latin, wujek, modern = (c.strip() for c in r)
        wujek = STRAY_NUMBER_RE.sub("", wujek)
        out.append((i, latin, modern, wujek))
    return out


def main():
    verses = load_verses()
    idioms_json = json.loads((WORK / "idioms.json").read_text(encoding="utf-8"))
    if len(idioms_json) != EXPECTED_VERSES:
        fail(f"idioms.json has {len(idioms_json)} entries")
    dictionary = json.loads((WORK / "slownik_lacina.json").read_text(encoding="utf-8"))

    OUT.parent.mkdir(parents=True, exist_ok=True)
    if OUT.exists():
        OUT.unlink()
    con = sqlite3.connect(OUT)
    con.executescript(DDL)

    # verses
    verse_rows = []
    latin_by_id = {}
    for entry in idioms_json:
        nr = entry["nr"]
        _, latin, modern, wujek = verses[nr - 1]
        verse_rows.append((nr, entry["rozdzial"], entry["werset"], latin, modern, wujek))
        latin_by_id[nr] = latin
    if [r[0] for r in verse_rows] != list(range(1, EXPECTED_VERSES + 1)):
        fail("idioms.json nr not 1..1151 in order")
    con.executemany("INSERT INTO verses VALUES (?,?,?,?,?,?)", verse_rows)

    # lemmas + forms
    forms = {}
    for lemma_id, lemma in enumerate(dictionary, 1):
        con.execute(
            "INSERT INTO lemmas VALUES (?,?,?)",
            (lemma_id, lemma["forma_podstawowa"], lemma["tlumaczenie"]),
        )
        for f in lemma["formy"]:
            key = f["forma"].lower()
            if key in forms:
                fail(f"duplicate form {key!r}")
            low = 1 if f.get("pewnosc") == "niska" else 0
            forms[key] = (key, lemma_id, f["tlumaczenie"], low)
    con.executemany("INSERT INTO forms VALUES (?,?,?,?)", forms.values())

    # every token resolvable
    missing = set()
    for nr, latin in latin_by_id.items():
        for m in TOKEN_RE.finditer(latin):
            if m.group().lower() not in forms:
                missing.add(m.group().lower())
    if missing:
        fail(f"tokens without form: {sorted(missing)[:20]}")

    # idioms
    idiom_rows = []
    idiom_id = 0
    for entry in idioms_json:
        latin = latin_by_id[entry["nr"]]
        for idi in entry["idiomy"]:
            start = latin.find(idi["lacina"])
            if start < 0:
                fail(f"idiom not in verse {entry['nr']}: {idi['lacina']!r}")
            end = start + len(idi["lacina"])
            idiom_id += 1
            idiom_rows.append(
                (idiom_id, entry["nr"], idi["lacina"], idi["tlumaczenie"],
                 idi.get("uwaga", ""), start, end)
            )
    con.executemany("INSERT INTO idioms VALUES (?,?,?,?,?,?,?)", idiom_rows)

    con.execute("PRAGMA user_version = 1")
    con.commit()

    # self-checks
    for (nr, latin, start, end, text) in con.execute(
        "SELECT i.verse_id, v.latin, i.start_char, i.end_char, i.latin "
        "FROM idioms i JOIN verses v ON v.id = i.verse_id"
    ):
        if latin[start:end] != text:
            fail(f"idiom span mismatch in verse {nr}")
    if con.execute("SELECT count(*) FROM verses WHERE literary_translation GLOB '*[0-9]'").fetchone()[0]:
        fail("stray verse numbers left in literary_translation")
    counts = {t: con.execute(f"SELECT count(*) FROM {t}").fetchone()[0]
              for t in ("verses", "lemmas", "forms", "idioms")}
    chapters = con.execute("SELECT count(DISTINCT chapter) FROM verses").fetchone()[0]
    con.execute("VACUUM")
    con.close()
    print(counts, "chapters:", chapters)
    print("wrote", OUT)


if __name__ == "__main__":
    main()
