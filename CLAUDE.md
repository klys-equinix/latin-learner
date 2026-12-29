# CLAUDE.md

Latin Learner: Kotlin + Jetpack Compose Android reader for the Gospel of Luke (Vulgate). See README.md for features and device commands.

## Layout

- `app/src/main/java/com/example/latinlearner/`
  - `data/` Room entities, `LatinDao`, `LatinDatabase` (`createFromAsset("database/latin.db")`), `Repository`
  - `text/` pure Kotlin: `Tokenizer`, `IdiomMatcher` (unit-tested)
  - `ui/` `ReaderViewModel`, `ReaderScreen` (3-page pager: Latin, machine, literary)
- `app/src/main/assets/database/latin.db` generated, committed. Never edit by hand.
- `tools/build_db.py` builds the DB from `work/` (Python stdlib only). Texts are listed in `work/texts.json`; each text has its own CSV (`latin|literary|machine`, machine optional) and verse index.
- `work/` source data and the scripts that produced it (CSV, `idioms.json`, `slownik_lacina.json`). Polish key names (`lacina`, `tlumaczenie`, `uwaga`) live only here.

## Conventions

- Code, tables, columns in English. UI strings in `res/values/strings.xml` (Polish).
- Tokenizer regex `[A-Za-zÆÅæœ]+`, key = lowercase. Must stay identical in `Tokenizer.kt` and `tools/build_db.py`.
- Room entities must match the DDL in `build_db.py` exactly (NOT NULL, PKs, `index_<table>_<col>`). Schema change: edit both, bump `user_version` and Room `version`.
- `idioms.start_char/end_char` are char offsets into `verses.latin`, end exclusive.
- Dependencies only from Equinix Nexus (`https://nexus.equinix.com/repository/public/`). No public registries. If Nexus quarantines a version, pin a newer one (see netty pin in root `build.gradle.kts`).

## Commands

```bash
python3 -I tools/build_db.py                                   # rebuild DB, prints counts
JAVA_HOME=<jdk17> ./gradlew testDebugUnitTest                  # unit tests
JAVA_HOME=<jdk17> ./gradlew assembleDebug                      # APK
```

Expected DB counts: 1 text, 24 chapters, 1151 verses, 1893 lemmas, 4388 forms, 463 idioms. Ids are global: text, chapter and verse ids are unique across texts; lemmas and forms are shared by all texts. Progress (`user.db`) is per verse, so per-text progress is derived; vocabulary is shared.

JDK 17 required (JBR 17 works). Set `JAVA_HOME` inline per command, not via `export`.
