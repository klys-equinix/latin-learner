# latin-learner

Kotlin/Compose Android reader for learning Latin from the New Testament (Vulgate). Currently includes the Gospel of Luke and Acts of the Apostles. Package: `com.example.latinlearner`.

## Features

- Two texts: Gospel of Luke and Acts of the Apostles, switchable via top bar tabs.
- Chapter picker with bottom-sheet, last chapter remembered per text.
- Three swipeable pages: Latin text (Vulgate), modern Polish translation (Biblia Tysiąclecia), literary translation (Biblia Wujka).
- Tap a verse number on the Latin page: card with both translations.
- Tap a word: bottom sheet with form translation and lemma. Words inside an idiom (underlined) also show the idiom translation and note.
- Reading marks verses as read; every word and idiom in read verses goes into a personal wordbase.
- Spaced-repetition exam (FSRS) over the wordbase, with a configurable daily new-word cap.
- Data lives in a bundled SQLite DB (Room, `createFromAsset`); user progress lives in a separate user DB.

## Architecture

Single-activity app (`MainActivity`) with a bottom navigation bar switching between two sections: **Czytanie** (Reader) and **Słówka** (Study). Each section is a Compose screen backed by an `AndroidViewModel`; ViewModels talk to repositories, never to DAOs directly.

```
MainActivity (bottom nav: Czytanie | Słówka)
├── ui/                        Views (Compose) + ViewModels
│   ├── ReaderScreen.kt        3-page pager (Latin / modern / literary), verse & word tap
│   ├── ReaderViewModel.kt     chapter state, read-verse tracking, word popup
│   └── study/
│       ├── StudyScreen.kt     tabs: Ćwiczenie (exam) and Słownik (wordbase list)
│       ├── ExamViewModel.kt   exam queue building, reveal, grading
│       └── WordbaseViewModel.kt  wordbase list: remove/restore items and chapters
├── data/                      Content database (read-only, bundled asset latin.db)
│   ├── Entities.kt            Room entities matching the DDL in tools/build_db.py
│   ├── LatinDao.kt / LatinDatabase.kt   Room DB via createFromAsset("database/latin.db")
│   ├── Repository.kt          verses(chapter), idioms(chapter), wordInfo(form)
│   ├── StudyPrefs.kt          SharedPreferences: user settings (daily new-word cap)
│   └── wordbase/              User database (user.db, created at runtime)
│       ├── WordbaseEntities.kt    read_verses, excluded_items, cards, review_log, word_contexts
│       ├── WordbaseDao.kt / WordbaseDatabase.kt
│       ├── Wordbase.kt            pure function: read verses -> wordbase items
│       ├── WordContexts.kt        pure function: plans context phrases per word
│       └── WordbaseRepository.kt  orchestrates wordbase, contexts, cards, reviews
├── text/                      Pure Kotlin, unit-tested, no Android deps
│   ├── Tokenizer.kt           regex [A-Za-zÆÅæœ]+, key = lowercase
│   └── IdiomMatcher.kt        char-offset idiom matching within a verse
└── fsrs/                      Pure Kotlin, unit-tested
    ├── Fsrs.kt                FSRS-7 memory model (stability, difficulty)
    └── Scheduler.kt           Anki-style learning steps + FSRS review intervals
```

Two databases, deliberately separate:

- **`latin.db`** (asset, read-only): verses, idioms, dictionary forms/lemmas. Rebuilt by `tools/build_db.py`; never modified at runtime.
- **`user.db`** (runtime, Room): everything the user generates — read verses, excluded wordbase items, FSRS cards, review log, recorded context phrases. App updates and content-DB rebuilds never touch it.
- **`StudyPrefs`** (SharedPreferences): user settings such as the daily new-word cap, kept out of both databases so migrations never reset them.

## How word review works

**1. Reading marks verses.** In the Reader, verses that scroll fully above the viewport are marked as read in `user.db` (`ReaderViewModel.markPassed`, driven by the Latin page's scroll state). Verses visible on the last screen also count as read when switching chapters. Long-press a read verse to unmark it.

**2. The wordbase is derived from read verses.** `Wordbase.build` (pure function) scans all read verses: every distinct word form becomes a word item (key `w:<lowercased form>`), every idiom an idiom item (key `i:<normalised Latin>`). Each item carries its front (the form), back (form translation), lemma, note, and the chapters it was seen in. Items the user removed are flagged `excluded` but stay in the list.

**3. Context phrases are recorded.** When verses are marked read, `WordContexts.plan` stores up to 3 phrases per word in `word_contexts`: a phrase is the word plus up to 3 words on each side, original punctuation kept, first occurrence per verse, existing phrases never replaced. These phrases later appear on the exam card's back with the studied word in bold; every word in a phrase is tappable for a dictionary lookup.

**4. The exam queue is built.** Opening the Ćwiczenie tab in the Słówka section, `ExamViewModel.reload()` takes all non-excluded wordbase items, creates missing FSRS cards for them, and orders the queue:

1. due learning/relearning cards (short steps), sorted by due time;
2. due review cards, sorted by due time;
3. new (never studied) cards, up to the daily cap — `newPerDay` (default 20, adjustable 0-100 in steps of 5) minus new cards already answered today (counted from `review_log` since local midnight).

**5. The user studies a card.** The front shows the word form (idioms in italic) and its lemma. Tapping "Pokaż odpowiedź" (Show answer) reveals the back: form translation, lemma translation, idiom note, a low-confidence warning when the dictionary entry is uncertain, and the recorded context phrases.

**6. Grading schedules the next review.** The four grade buttons (Again / Hard / Good / Easy — labeled "Znowu" / "Trudne" / "Dobrze" / "Łatwe") each show the interval that grade would produce. `WordbaseRepository.review()` runs the `Scheduler` inside a transaction:

- NEW cards go through learning steps of 1 min, then 10 min (Again restarts at step 0; Easy graduates immediately);
- graduating cards (and reviewed cards graded Hard/Good/Easy) move to REVIEW with an interval from the FSRS-7 memory model (desired retention 0.9, ±5% fuzz on intervals of 2.5 days or more);
- a REVIEW card graded Again drops to RELEARNING (10 min step) and counts a lapse.

Every answer is appended to `review_log` (kept for a future parameter optimizer). Cards still in learning or relearning and due within 15 minutes come back at the end of the current session's queue; longer intervals wait for the next session.

**7. The wordbase can be edited.** The Słownik tab lists all items grouped by first chapter. Single items can be removed from the exam (excluded, restorable later — the card and its history are kept), either there or via the "Usuń z ćwiczeń" button on the exam card itself. Whole chapters can be dropped, which unmarks their verses; words that also occur in other read chapters stay in the wordbase.

## Layout

- `app/` Android app (`data/` Room DBs and repositories, `text/` tokenizer and idiom matching, `fsrs/` scheduling, `ui/` Compose screens and ViewModels)
- `tools/` Python pipeline: `build_db.py` (SQLite DB builder), `add_text.py` (new text onboarding), `lib/` (dictionaries, extractors)
- `text_onboarding/` source data and pipeline workspace
  - `dictionaries/` reference dictionaries (project, Wietrzykowski NT, Kazojc2010)
  - `texts.json` manifest of all texts in the app
  - `acts/` Acts of the Apostles working files
  - `instrukcja_agent_tekst.md` detailed onboarding instructions
- `CLAUDE.md` guidance for Claude Code

## Rebuild database

Source files are in `text_onboarding/`. Regenerate `app/src/main/assets/database/latin.db` (Python stdlib only; fails on any mismatch):

```bash
python3 -I tools/build_db.py
```

Texts are listed in `text_onboarding/texts.json` (one entry per text, with its own CSV and verse index).

Expected counts: 2 texts, 52 chapters, 2157 verses, 2818 lemmas, 7339 forms, 463 idioms. Room entities in `data/Entities.kt` must match the DDL in the script.

## Onboarding a new text

The pipeline automates adding new texts. See `text_onboarding/instrukcja_agent_tekst.md` for full details.

**Quick start:**

```bash
# 1. Create config
mkdir text_onboarding/mytext
# Edit text_onboarding/mytext/config.json (see below)

# 2. Run pipeline (extract → segment → align → csv → forms → translate → dict → db)
python tools/add_text.py --config text_onboarding/mytext/config.json

# 3. Fix any missing translations listed in translations_missing.txt

# 4. Add entry to text_onboarding/texts.json, then rebuild
python tools/build_db.py
./gradlew assembleDebug testDebugUnitTest
```

**Config example** (web extractors — fetches from vatican.va, wikisource, deon.pl):

```json
{
    "id": 3,
    "title": "List do Rzymian",
    "sort_order": 3,
    "csv_name": "romans",
    "work_dir": "text_onboarding/romans",
    "sources": {
        "latin":    {"extractor": "vatican", "book": "rzymian"},
        "literary": {"extractor": "wujek", "book": "rzymian"},
        "modern":   {"extractor": "deon", "book": "rzymian"}
    }
}
```

**Translation priority:** project dictionary → Wietrzykowski NT → subagents (machine) → Kazojc2010 (last resort only, poor quality).

All 27 NT books are supported by the `vatican` and `wujek` extractors. The `deon` extractor (Tysiąclecia) currently has 6 books mapped.

## Test

```bash
JAVA_HOME=/path/to/jdk17 ./gradlew testDebugUnitTest
```

## Prerequisites

- JDK 17 (e.g. JBR 17 from IntelliJ/Android Studio)
- Android SDK with `platform-tools`, `platforms;android-35`, `build-tools;35.0.0`
- `local.properties` with `sdk.dir=/path/to/Android/sdk` (git-ignored)
- Gradle wrapper included (`./gradlew`)
- Dependencies resolve only from Equinix Nexus (`https://nexus.equinix.com/repository/public/`)

## Build

```bash
JAVA_HOME=/path/to/jdk17 ./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk` (signed with the debug key).

## Install on a phone

1. On the phone: enable Developer options, then USB debugging.
2. Connect via USB and accept the debugging prompt on the phone.
3. Check the device is listed as `device`:

   ```bash
   adb devices
   ```

4. Install (add `-r` to replace an existing install):

   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

   Expect `Success`.

## Run

```bash
adb shell am start -n com.example.latinlearner/.MainActivity
```

The app appears in the launcher as "Latin Learner".

## Other useful commands

```bash
# Confirm it is installed
adb shell pm list packages | grep example.latinlearner

# Stop the app
adb shell am force-stop com.example.latinlearner

# Uninstall
adb uninstall com.example.latinlearner

# Logs
adb logcat
```

## Troubleshooting

- `adb devices` shows `unauthorized`: accept the RSA prompt on the phone.
- Several devices connected: add `-s <serial>` to each `adb` command.
- Build fails with a Nexus 403 "quarantined" error: a dependency version is blocked by the firewall. Pin a newer version (see the netty pin in `build.gradle.kts`) or request a waiver.
