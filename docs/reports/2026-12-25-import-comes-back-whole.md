# Report: the import summary counts everything that comes back

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #138 |

## Task

Fix issue 138, a finding of the audit. He asked for the open issues to be fixed before he installs a new version, each in its own pull request.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: undo works on a whole import, so choosing a file with one record of an undone import brings back all
of it, while the summary counted only the records in the file.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| A file with part of an undone import | bring back only its records; bring back all and say so | all, said in full | Undo works on whole imports. Bringing back a part would need a new kind of record | Agent, from the issue's two suggestions |

## What was done

- `importing/ImportFlow.kt`, `ImportText.kt`, `ui/importing/ImportScreens.kt`: the summary counts everything that comes
  back, and says when that is more than the file has.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The summary tells of the whole import | `ImportFlowTest`, `ImportTextTest` | 3 come back, 2 not in the file | as expected | ISOLATED | PASS |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- None.

## References

- <https://github.com/alezenonos/nestbaby/issues/138>

## Change log

- 2026-12-25: created.
