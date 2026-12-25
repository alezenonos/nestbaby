# Report: a daily limit on entries

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-un523g`; design `2026-12-25-daily-entry-limit-design.md`; report 2026-12-25 changes lost on leaving |

## Task

At most 500 log entries per family per day, imports counted separately, in place before other families join. It stops
abuse; it must not get in the way of normal use, and an entry over it must never disappear.

## Context

The server had no limit on entries. The app drops a change the server refuses for good and keeps one it refuses for
now, so which kind of refusal the limit gives decides whether anything can be lost.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| The number | | 500 logged a day, imports apart | Agreed 2026-12-23 | Human |
| Which day an entry counts for | the day it arrives; the day it happened | the day it happened, up to 30 days back, then the day it arrives | A phone back from two weeks offline is not held back | Agent, approved by the human |
| Imports | no limit; 50,000 a day | 50,000 a day | Years of history fit in one go, and the limit cannot be got round by calling entries imported | Agent, approved by the human |
| Over the limit | drop and say so; keep and try again | keep, and try again every 15 minutes | Nothing may be lost. The refusal's code is outside the classes the app drops, so versions before this change keep the entry too | Agent, approved by the human |
| What is counted | the entries there are; a count | a count that only goes up | Deleting entries or moving their time must not make room | Agent |
| What Today says | that others do not see the waiting entries; that neither side gets the other's | the second | Found while building: the sync client takes in nothing new while a change of its own waits | Agent, told to the human |

## What was done

- `supabase/migrations/20261225150000_entry_limit.sql`: the count per family, day and kind, which no client can reach,
  and the check on each new entry.
- `sync/backend/ReportingUploader.kt`: a change refused for the limit stays at the head of the queue and is sent again
  after a pause; an import carries on with the group that was refused.
- `sync/DailyLimit.kt`, `sync/SyncLabel.kt`, `ui/TodayScreen.kt`: the notice on Today and "Waiting to sync".
- The restore runbook says to copy a family's rows with triggers off.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| 500 a day is taken and the 501st refused, for the whole family; another family is unaffected | `entry_limit.test.sql`, failing before the change | as in the design | as expected | INTEGRATED | PASS |
| Two full past days arrive at once; 30 days back counts for its own day, 31 and the future for today | same | as in the design | as expected | INTEGRATED | PASS |
| Editing, deleting and sending again never count, and deleting makes no room | same | as in the design | as expected | INTEGRATED | PASS |
| The 50,000th imported entry is taken, the 50,001st refused | same; the count was set to one short rather than inserting them all | as in the design | as expected | INTEGRATED | PASS |
| The count holds when phones send at once | 8 connections inserting until refused, by hand on a local database | exactly 500 for today | 500 for today | INTEGRATED | PASS |
| An entry over the limit stays queued and is taken later; an import goes on where it stopped | `ReportingUploaderTest`; both tests fail when the waiting is taken out | nothing dropped, no refusal reported | as expected | ISOLATED | PASS |
| The notice's words, and "Waiting to sync" | `DailyLimitTest`, `SyncLabelTest`, screenshot `TodayWaitingScreenshot` | as in the design | as expected | ISOLATED | PASS |
| The real server answers a phone with HTTP 429 and this code | the service's documentation | 429, `PT429` | not run against the live server | EXTERNAL | PARTIAL |
| The whole path on a phone | by hand | the notice shows, then goes | not run | DEPLOYED | NOT_ASSESSED |

The results of every suite are in the local checks table on the pull request.

## Outstanding / next steps

- The migration is not live. It needs the owner's go-ahead, and can go live before or after the app is updated.
- After the app restarts, the notice returns with the next try, so not while the phone is offline.
- Someone over the limit who leaves the family or deletes their account is asked to wait until the entries are sent,
  as for any unsent change.
- Not limited: how many memories a family writes, and how large one entry is. To close before other families join.

## Change log

- 2026-12-25: created.
