# latin-learner

Kotlin/Compose Android reader for learning Latin from the Gospel of Luke (Vulgate). Package: `com.example.latinlearner`.

## Features

- Chapter picker (1-24), last chapter remembered.
- Three swipeable pages: Latin text, machine translation (modern Polish), literary translation (Wujek).
- Tap a verse number on the Latin page: card with both translations.
- Tap a word: bottom sheet with form translation and lemma. Words inside an idiom (underlined) also show the idiom translation and note.
- Data lives in a bundled SQLite DB (Room, `createFromAsset`).

## Layout

- `app/` Android app (`data/` Room DB, `text/` tokenizer and idiom matching, `ui/` Compose reader)
- `tools/build_db.py` builds the bundled SQLite DB
- `work/` source data (Latin/Wujek/modern CSV, idioms, dictionary)
- `CLAUDE.md` guidance for Claude Code

## Rebuild database

Source files are in `work/`. Regenerate `app/src/main/assets/database/latin.db` (Python stdlib only; fails on any mismatch):

```bash
python3 -I tools/build_db.py
```

Texts are listed in `work/texts.json` (one entry per text, with its own CSV and verse index).

Expected counts: 1 text, 24 chapters, 1151 verses, 1893 lemmas, 4388 forms, 463 idioms. Room entities in `data/Entities.kt` must match the DDL in the script.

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
