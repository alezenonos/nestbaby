# Report: switching breast saves both sides together

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #142 |

## Task

Fix issue 142, one of the findings of the audit that can lose a feed. He asked for the open issues to be fixed before he installs a new version, each in its own pull request. It builds on
issue 136, which it shares the saving code with.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: switching breast saved the end of one side and the start of the other one by one. When the second
failed, neither side ran, and when only the first did, both ran.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the two are kept together | one save after the other; one transaction | one transaction | The phone's database takes both or neither, also when the app is closed in between | Agent |
| When the pair fails | drop it; keep it and try again | keep it | As every other change since issue 136, and as one change | Agent |

## What was done

- `logbook/EntryStore.kt`, `DatabaseEntryStore.kt`, `sync/backend/PowerSyncEntryTable.kt`: `switchSide` saves both sides
  in one transaction.
- `logbook/FeedTimer.kt`, `reports/Counted.kt`: the timer uses it, and the new side is still counted for the summary.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Both sides are saved together | `DatabaseEntryStoreTest`, over a stand-in for the table | one save | as expected | ISOLATED | PASS |
| The new side shows on the other phone, and only it runs | `TwoPhoneSyncTest`, a new `C4` test (GitHub only) | one side running, the other 3 minutes long | see the pull request | INTEGRATED | NOT_ASSESSED |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- None.

## References

- <https://github.com/alezenonos/nestbaby/issues/142>

## Change log

- 2026-12-25: created.
