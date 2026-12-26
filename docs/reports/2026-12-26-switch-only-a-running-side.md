# Report: Switch breast only on a feed that is still running

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #188 (NB03) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Fix the audit's third finding: switching breast after the other parent ended, deleted or switched the feed leaves an extra side running.

## Context

Both parents see a feed being timed and either can switch breast. If the other parent had just stopped, deleted or switched it, the second switch still opened a new side, which kept counting with nobody feeding.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| A switch on a side that is no longer running | Open the new side anyway; do nothing | Do nothing | The feed is over, or already on its next side | Agent |
| Both parents switch the same feed while apart | Two sides; one side | One side: the phone that uploads second leaves its switch out while the first one's side still runs | One feed has one next side | Agent |
| One stops or deletes the feed, the other switches it while offline | Drop the new side; keep it | Keep it | Dropping could lose a feed that really went on; stopping an extra one is one tap | Agent; the owner decided otherwise for a stop, see report 2026-12-26 stop wins over switch |

## What was done

- The store saves a switch only if the side is still running, in one step with reading it (`DatabaseEntryStore`, `PowerSyncEntryTable`).
- `FeedTimer` shows no side whose switch was refused.
- Before uploading a switch, `SwitchedMeanwhile` asks the server whether the other parent already switched that feed; if so, and both new sides still run, the switch is left out and the side leaves this phone too, in one step that first checks it still runs. A side stopped before that moment is always kept.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C4: switching a side the other parent just ended or deleted starts nothing | `FeedTimerTest`, `DatabaseEntryStoreTest`; they failed with the old code put back | Nothing running | Nothing running | ISOLATED | PASS |
| C4: both parents switching the same feed leave one side | Same, and `ReportingUploaderTest` | One side | One side | ISOLATED | PASS |
| C4: a side stopped while the server is being asked is kept | `ReportingUploaderTest`; it failed before the check was moved after the answers | Uploaded, not dropped | Uploaded, not dropped | ISOLATED | PASS |
| C4: the same on two phones that were apart, on the real services | `C4_aSideSwitchedOnBothPhonesWhileApartLeavesOneRunning`, on GitHub | One side running | See the PR | DEPLOYED | See the PR |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- If one parent stops or deletes a feed and the other, without signal, switches it, the new side stays running (see Decisions).

## Change log

- 2026-12-26: created.
- 2026-12-26: after the code review, the two sides no longer share one id: discarding one could delete the other parent's.
- 2026-12-26: after the review of the pull request, the last look at the side and its removal are one step on the phone, after the server has answered.
