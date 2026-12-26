# Report: reminders keep time on the nights the clocks change

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #141 |

## Task

Fix issue 141, a finding of the audit. He asked for the open issues to be fixed before he installs a new version, each in its own pull request.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: reminders were worked out on the clock, so one that crossed the night the clocks change rang an hour
early or late.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Times of a reminder | clock times; moments | moments | Only a moment tells the two 03:30s apart on the night the clocks go back | Agent |
| Reminders an earlier version kept | drop them; read them | read them, on the clock of the phone | Nobody misses one after the update | Agent |

## What was done

- `reminders/`: reminders are worked out, kept and set as moments. Quiet hours still follow the clock.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| An interval is as long as it says on both nights the clocks change in Cyprus | `RemindersTest`, `ReminderTextTest` | moments worked out by hand from the 2027 dates | as expected | ISOLATED | PASS |
| Quiet hours end on the clock on those nights, and never bring a reminder forward in the hour that comes twice | `RemindersTest` | 07:00; the second 03:30 | as expected | ISOLATED | PASS |
| A reminder kept by an earlier version is still read | `ReminderPrefsTest` | same time | as expected | ISOLATED | PASS |
| Alarms on a phone over a clock change | by hand | on time | not run | DEPLOYED | NOT_ASSESSED |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- An entry logged in the second of the two hours that repeat in autumn is taken as the first, as everywhere in the
  app, so its reminder comes an hour early. Entries would have to keep the moment, not only the time.

## References

- <https://github.com/alezenonos/nestbaby/issues/141>

## Change log

- 2026-12-25: created.
- 2026-12-26: quiet hours that end in the hour that comes twice (review of PR 172).
