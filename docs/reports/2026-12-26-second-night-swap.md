# Report: Keep held reminders after a second swap in one night

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | PR 163 (night plan); found by the automated review of PR 181 |

## Task

Fix one fault of the night plan: when the parents swap twice in one night, reminders from the first time off no longer
wait for the morning.

## Context

The plan both phones share keeps only the last swap. Alex is on until 03:00, hands over at 01:00 and takes over again at
02:00. A feed reminder due at 01:30 should wait for 07:00 (night plan design, Rules). At 02:00 the phone forgot that Alex
was off from 01:00, and rang it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the earlier swaps are kept | In the shared plan; on the phone that holds the reminders | On the phone | No change to the live database, and reminders are each phone's own | Agent |
| When to fix it | In PR 163; on its own after it | On its own | Each fix gets its own pull request | Human (standing rule) |

## What was done

- `OffTurns` keeps the moment of the last swap and every time off in that night, and `following` carries over what the
  phone knew before the last swap (`night/OffTurns.kt`).
- `ReminderScheduler.offTurns` uses it.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A reminder from the first time off waits for the morning after a second swap | Unit tests, for each parent and for three swaps; they failed before the fix | Held until 07:00 | Held until 07:00 | ISOLATED | PASS |
| Tests notice wrong logic | Mutation testing (bar 90%) | No survivor in the new code | None in `following`; 90% overall | ISOLATED | PASS |
| Line coverage, style, lint and screenshots | Every suite of `scripts/local-ci.sh` | Above 80%, no failure | No suite failed | ISOLATED, STATIC | PASS |
| It works on a device, and sync still does | Emulator and two-phone tests on GitHub | Green | See the PR | INTEGRATED, DEPLOYED | See the PR |
| It holds on two real phones | Not tried | | | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- A phone that was offline for both swaps learns only of the last one, so it cannot hold reminders from before it.

## Change log

- 2026-12-26: created.
