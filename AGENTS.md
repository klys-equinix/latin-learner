# Agent instructions

## Naming

- No abbreviations in identifiers, column names, or SQL aliases. Write full words: `count`, not `cnt`; `textId`, not `txtId`.

## Migrations

- Migration SQL must live in versioned changelog scripts under `app/src/main/assets/migrations/`, named Liquibase/Flyway-style: `V<version>__<description>.sql` (e.g. `V3__add_text_id_to_read_verses.sql`).
- Never write migration SQL inline in database classes. Wire each script to its version pair via `SqlMigration` in the `Room.databaseBuilder` call.
- Bump the `@Database` version when adding a script. Room runs migrations on-device, so every version upgrade path must have a script.

## Tests

- Every feature or behavior change must include unit tests. Do not consider a task done without them.
- Put tests in `app/src/test/java/`, mirroring the package of the code under test (plain JUnit 4, no Robolectric).
- Prefer testing pure logic: extract computation into small top-level functions (see `ui/TextProgress.kt`) rather than testing ViewModels or Room DAOs directly, which need an Android runtime.
- Before handing off a task (declaring it done), always run both the build and the tests: `./gradlew assembleDebug testDebugUnitTest`. The build must succeed and all tests must pass. Never claim a task is complete without having run both.
- If `JAVA_HOME` is not set, point it at the Android Studio JBR (`/c/Program Files/Android/Android Studio/jbr` in Git Bash).
