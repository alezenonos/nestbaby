# Report: Keep medicine measured in drops when bringing in history

| | |
|---|---|
| Date created | 2026-12-22 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, waiting for review |
| Related | PR 87 (the import), branch `claude/project-thread-7svajj` |

## Task

"Let's implement the ones you can", from the import work. The real export file became available after
PR 87 was merged. Trying it showed that medicine given in drops was left out. Goal: bring it in.

## Context

The import matched a dose's unit to the app's units by exact name. The app's unit is `DROPS`; the file
writes `DROP`, whatever the number. Those doses were counted as left out, with the reason shown, so
nothing wrong was saved, but records the app can hold were missing.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to match | Accept singular and plural of every unit; name the one spelling seen in the file | Name `DROP` | It is the only other spelling in the real file. Guessing at more would put an untested dose on record (C3). A unit the app does not have is still left out with the reason | Agent |

## What was done

- `importing/ImportedRows.kt`: the file's `DROP` becomes the app's drops.
- `ImportedRowsTest`: a regression test, written first and seen to fail.
- The import design's medicine row says so.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A dose in drops keeps its number and unit (C3) | `ImportedRowsTest` | "4 drops" for 4 `DROP` | Failed before the fix, passes after | ISOLATED | PASS |
| The real file's drops come in and no medicine is left out for its unit | A temporary test over the real file, not committed because the file is private | Every dose in drops counted as medicine | As expected | ISOLATED | PASS |
| The real file's other records come in | Same temporary test | One baby, distinct ids, every entry one the app can show; growth and sleep left out as designed | As expected, plus a few health rows with nothing in them left out | ISOLATED | PASS |
| Style, code smells, Android Lint, coverage, mutation strength, screenshots, schema, backup | `scripts/local-ci.sh` | All pass | See the table on the pull request | STATIC, ISOLATED, INTEGRATED | PASS |
| The real file saves and syncs on the family's phones | Not run | | | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Anyone who already brought in a file can choose it again after this change: only the drops are added.
- Growth rows are being added in a separate change.

## References

- `docs/superpowers/specs/2026-12-21-import-design.md`, `docs/reports/2026-12-21-import-history.md`

## Change log

- 2026-12-22: created.
