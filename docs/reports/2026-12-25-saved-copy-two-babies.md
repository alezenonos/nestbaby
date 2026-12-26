# Report: a saved copy that names two babies is refused

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #144 |

## Task

Fix issue 144, a finding of the audit. He asked for the open issues to be fixed before he installs a new version, each in its own pull request.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: a saved copy always said it held one baby, so the tables of two copies put together by hand were
brought in as one.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How two babies are told | by name on the records | by name | A copy writes the baby's name on every record, and a family has one baby | Agent |

## What was done

- `importing/SavedCopy.kt`: counts the names the records carry. Two or more are refused by the check that is there for
  files from another app.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Two babies in a saved copy are told, whichever table names the second | `SavedCopyTest` | 2 babies | as expected | ISOLATED | PASS |
| One baby, and an empty copy, are still fine | `SavedCopyTest` | 1 | as expected | ISOLATED | PASS |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- None.

## References

- <https://github.com/alezenonos/nestbaby/issues/144>

## Change log

- 2026-12-25: created.
