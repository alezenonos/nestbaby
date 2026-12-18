# Report: reading another baby app's data export

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete for this step (reading and mapping); saving and the import screen not started |
| Related | Branch `claude/project-thread-tzeisl` |

## Task

The human asked for a way to migrate from other baby apps, starting with the app the family uses
today, which exports a CSV file. Photos and memories must come across too, and the records should be
replicated in nestbaby.

## Context

The app has no on-device database or entry screens yet; the sync design defines the `entry` and
`memory` tables. So this step is the part that does not depend on them: reading the export and turning
each row into nestbaby's entry and memory shapes. The human's own export was used only to check the
reader locally; it is private family data and is not in the repository.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Photos | Match photos the parent saves out of the other app by file name; attach by hand afterwards; sign in to the other app's backend and download them | Match by file name and list the missing ones | The export holds only photo file names, and the other app keeps photos encrypted in its own cloud. Signing in to its private backend is fragile and may break its terms | Human |
| Scope of this change | Reader only; reader plus storage and screen | Reader and mapping only | Storage does not exist yet; this part is testable on its own | Agent |
| Rows of kinds not in the first release (growth, sleep) | Drop; set aside | Set aside whole | Nothing is lost; they can be imported once those features exist | Agent |
| A bad row | Fail the whole import; skip the row with a reason | Skip with a reason | One odd row should not block years of records | Agent |
| Units other than millilitres or Celsius | Convert; skip | Skip with a reason | The app is metric only and the export seen uses metric throughout | Agent |
| A medical row with both a medicine and a temperature | Keep one; split into two entries; skip | Skip with a reason | None in the real export; skipping is visible, while keeping one would lose the other silently | Agent (after code review) |
| A mixed bottle with an amount missing | Keep only recorded amounts; keep each known milk with a blank amount | Keep each known milk | Raised by an automated review on the PR; no such rows in the real export | Agent |
| Duplicate imports | Detect later; keep the source id now | Keep the other app's row id on every entry and memory | Lets a repeated import be recognised when saving lands | Agent |
| Naming | Neutral names in code; the app's name in code | The app's name in the code that reads its format; neutral wording in docs | The reader is specific to one format; docs stay vendor-neutral per the human's rule | Agent (proposed to the human) |

## What was done

- `importing/Csv.kt`: a small RFC 4180 reader (quoted commas, line breaks and quotes).
- `importing/ImportResult.kt`: the import's output: baby profile, entries with typed details
  (bottle, breastfeed, solids, nappy, medicine, temperature, vaccine), memories, rows set aside and
  rows skipped, plus `matchPhotos` to compare referenced photos with the files the parent supplied.
- `importing/NaraExport.kt` and `importing/NaraEntryDetails.kt`: read the export's columns into that output. Times come from the
  export's epoch milliseconds with the row's time zone; memories are dated by their local day.
- Tests: `CsvTest` (5) and `NaraExportTest` (21), all on made-up rows.

## Verification / evidence

- After merging `main` (which added detekt and an 80% coverage gate): `testDebugUnitTest` (41 tests,
  0 failures), `detektMain`, `detektTest`, `koverVerifyDebug`, `lintDebug` and `assembleDebug` all
  pass in the cloud session. The first CI run failed on 14 detekt findings in this code; the code was
  restructured to meet them, with no rule silenced.
- ktlint 1.5.0 (the version the build pins) run as its standalone command line over `app/src` and
  the build scripts: no findings. The Gradle `ktlintCheck` task could not download its reporters
  because the public package server was rate-limiting this session, so `./gradlew ci` as one command
  was not run here; CI on the pull request is the check that counts.
- The family's real export was read once in a temporary, uncommitted test: of 5,149 rows, 5,019
  became entries, 86 memories, 40 were set aside (growth and sleep), 1 was the profile and 3 were
  skipped (medical rows with nothing recorded). A first run also skipped 6 bottles with no amount;
  they are now kept with a blank amount, covered by a test. 68 photos are referenced. Every source id was unique.

## Outstanding / next steps

- Saving imported entries and memories once the on-device database exists, mapping the two
  caregiver names in the export to the two parents' accounts, and skipping rows already imported.
- The import screen: pick the CSV, pick the folder of saved photos, show what will come across
  (counts, set-aside rows, skipped rows, missing photos) before saving.
- Photos on memories are listed as "later" in the scope; this import makes them needed sooner. The
  scope's photo encryption principle applies when they are stored.
- The human confirmed on 2026-12-18 that a photo saved out of the other app keeps the file name the
  CSV lists, so matching by file name holds.

## References

- `docs/superpowers/specs/2026-12-18-product-scope.md`
- `docs/superpowers/specs/2026-12-18-sync-design.md`

## Change log

- 2026-12-18: created.
