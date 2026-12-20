# Report: the Today header says how sync is going

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | Issue #47; branch `fix/sync-label` |

## Task

Issue #47 from the emulator QA run of 2026-12-20: the Today header always said "On this phone",
even on a phone signed in and syncing.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| The words | Keep one fixed label; three states | "Synced", "Syncing…", "Offline, will sync later" | Owner's choice | Owner, 2026-12-20 ("yes") |
| When each shows | Several readings of the sync service's status | Not connected: Offline. Connected and sending, fetching, holding changes of its own, or before its first sync: Syncing. Otherwise: Synced | "Connecting" is left out: the service retries every few seconds while offline, so counting it as Syncing would flicker | Agent; flagged in the PR |
| The draft over sample data | Show a label; hide it | Hide it | Nothing syncs there, so any label would be untrue | Agent, as proposed to the owner earlier |

## What was done

- `sync/SyncLabel.kt`: the three labels and `syncLabel(...)`, the rule above. `SyncLabelTest`, written first.
- `sync/backend/Backend.kt`: `syncLabel` flow from the sync service's status and the count of changes
  still waiting on the phone (`ps_crud`).
- `NestBabyApplication`, `ui/NestBabyApp.kt`: the label reaches the header; no label, no cloud icon.
- Screenshots: a new `TodayOfflineScreenshot` (the longest label fits beside the baby's name);
  `TodayScreenshot` and `TodayStillFeedingScreenshot` re-recorded without the old label.

## Verification / evidence

| Claim | Command or check | Expected (owner's states) | Actual | Evidence class | Status |
|-------|------------------|---------------------------|--------|----------------|--------|
| Tests fail first | `SyncLabelTest` before the code | Fail | Did not compile | ISOLATED | PASS |
| The rule | `SyncLabelTest` | As in the table above | Pass | ISOLATED | PASS |
| Signed in and connected | QA emulator, this build installed over the app (sign-in kept) | "Synced" | "Synced" | INTEGRATED | PASS |
| Network off | Wi-Fi and mobile data off on the emulator | "Offline, will sync later" | Within 5 s | INTEGRATED | PASS |
| Network back | Both on again | "Synced" | Within 5 s | INTEGRATED | PASS |
| "Syncing…" on a device | Emulator | Shows while changes upload | Too brief to catch by hand | INTEGRATED | NOT_ASSESSED |
| Longest label fits | `TodayOfflineScreenshot` | One line beside the name | As expected | ISOLATED | PASS |
| Style, Lint, unit tests | ktlint, detekt, Lint, `testDebugUnitTest` | Pass | Pass | STATIC / ISOLATED | PASS |
| Full local suites | `scripts/local-ci.sh` | Green | See the PR comment | ISOLATED | See PR |
| CI on the branch | GitHub Actions, emulator workflow started by hand | Green | Pending | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- The Family tab's "Sync" row shows only in the draft; a signed-in phone could show the same label
  there too. Not changed here.
- The QA emulator now runs this branch's build.

## References

- Issue #47.

## Change log

- 2026-12-20: created.
