# Report: an imported bottle of both milks counts as one feed

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #143 |

## Task

Fix issue 143, a finding of the audit. He asked for the open issues to be fixed before he installs a new version, each in its own pull request.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: a bottle of breast milk and formula is brought in as two entries, to keep both amounts, and each was
counted as a feed.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How such a bottle is recognised | mark new imports; look at the moment | two imported bottles of different milks at the same moment | A mark would only help imports made from now on; this also puts right the history already brought in | Agent |

## What was done

- `logbook/Logbook.kt`, `Entry.kt`, `EntryRow.kt`: the formula half of an imported mixed bottle is not a feed of its own.
  Its millilitres still count.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A mixed bottle is one feed with both amounts | `ImportedRowsTest` | 1 feed, 110 ml | as expected | ISOLATED | PASS |
| Two bottles of one milk, at two times, or one logged here are still two feeds, also when they come back from a saved copy | `ImportedRowsTest` | 2 | as expected | ISOLATED | PASS |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- None.

## References

- <https://github.com/alezenonos/nestbaby/issues/143>

## Change log

- 2026-12-25: created.
- 2026-12-26: bottles logged here that come back from a saved copy (review of PR 173).
