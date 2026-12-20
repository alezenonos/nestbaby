# Report: Reminders follow a time zone change

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 (follow-up) |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (PR open) |
| Related | Follow-up to PR 37; branch `claude/project-thread-io01xg` |

## Task

Alexandros asked that every PR's review comments be checked and answered. PR 37 (reminders part 2)
merged with three automated review threads still open. Goal: check each against current main, fix
what is still wrong, then answer and resolve them.

## Context

Of the three threads, two (quiet hours for an overdue reminder; a tap leaving the Reminders screen on
top) were fixed before PR 37 merged and are still fixed on main. The third said saved reminders do not
follow a time zone change. The reply on PR 37 declined it, saying entries keep wall-clock times. That
was wrong: entries are saved as moments and shown on the phone's current clock ("read afresh each time
the book is rebuilt", in the entry store). Saved reminders kept wall-clock times, so after a zone change
with the app closed an alarm rang off by the difference, and the notification's "since" time disagreed
with the timeline.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How saved reminder times are kept | Wall-clock time; moment | Moment, read on the phone's current clock | Matches how entries are kept and shown | Author (follows the entry store's existing rule) |
| Times saved by the earlier version | Drop them; read as before | Read as before | No reminder lost on update | Author's call |
| Quiet hours for a reminder ahead | Trust the saved time; check again | Check again | A zone change can move a reminder into quiet hours | Author's call |

## What was done

- `reminders/ReminderPrefs.kt`: pending reminders, the shown record and the last sync time are saved as
  moments and read on the phone's current clock; older saved values still read.
- `reminders/ReminderScheduler.kt`: the ring time is kept out of quiet hours for reminders ahead too.
- Follow-up (Codex on PR 67): `retimed` in `reminders/Reminders.kt` works saved reminders out again from
  their entry and the current settings on the clock they are read on, so a quiet-hours hold applied on
  the old clock is undone (feed 03:00 London, 3 h, quiet 22:00 to 07:00: in Nicosia it rings at 08:00,
  not 09:00). Tests: `RetimedTest` and a scheduler test.
- Tests: three new (Nicosia to London moves saved times two hours earlier; old values still read; a
  reminder moved into quiet hours waits for them to end).

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Saved times follow the zone (12:00 Nicosia = 10:00 London in winter) | `ReminderPrefsTest` | Time zone rules | Pass | ISOLATED | PASS |
| Old saved values still read | `ReminderPrefsTest` | No reminder lost on update | Pass | ISOLATED | PASS |
| Never rings inside quiet hours after a zone change | `ReminderSchedulerTest` | Design: quiet hours hold reminders | Pass | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation, screenshots, build | `scripts/local-ci.sh` | All pass | See the PR's results comment | ISOLATED | See PR |
| An alarm re-armed on a real phone after a zone change | Manual | As above | Not run (no device here) | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Device check: change the phone's time zone with a reminder pending and see when it rings.
