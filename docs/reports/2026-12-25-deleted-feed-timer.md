# Report: a feed the other parent deleted leaves the timer

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #139 |

## Task

Fix issue 139, a finding of the audit that can lose a feed. He asked for the open issues to be fixed before he installs a new version, each in its own pull request.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: the side just started stands in until the log shows it. When the other parent deleted that feed, it
was no longer in the log, so it stood in again. "Start" then opened the deleted feed, and the next one was never saved.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| When the stand-in ends | once the log has shown the side; after a time | once shown | Then a log without it can only mean it was deleted. A time limit would guess | Agent |
| Who tells the timer | each screen as it asks; the app, for every change of the log | the app | The feed may be deleted while no screen with the timer is open | Agent |

## What was done

- `logbook/FeedTimer.kt`: `seen` notes that the log has shown the side just started, which ends its stand-in.
- `ui/QuickLog.kt`, `ui/NestBabyApp.kt`: the timer hears of every change of the log.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A deleted feed leaves the timer and the next one is saved | `FeedTimerTest` | as in issue 139 | as expected | ISOLATED | PASS |
| A side the log has not shown yet still counts as open, after a switch too | `FeedTimerTest` | still open | as expected | ISOLATED | PASS |
| The same on two phones over the real server | `TwoPhoneSyncTest`, a new `C4` test (GitHub only) | the next feed shows on the other phone | see the pull request | INTEGRATED | NOT_ASSESSED |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- Two real phones, by hand.

## References

- <https://github.com/alezenonos/nestbaby/issues/139>

## Change log

- 2026-12-25: created.
