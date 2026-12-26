# Report: switching breast does not move the feed reminder

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #140 |

## Task

Fix issue 140, a finding of the audit. He asked for the open issues to be fixed before he installs a new version, each in its own pull request.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: the reminder counted from the latest entry of any feed, so the second breast of a feed moved it, while
Today counts from the first.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where a feed begins | the latest side; the first side | the first side | Today already counts so (`Logbook.lastFeed`), and the two now share it | Agent |

## What was done

- `reminders/Reminders.kt`: the feed reminders count from `Logbook.lastFeed`.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Switching breast does not move the reminder | `RemindersTest` | 3 h after the first side | as expected | ISOLATED | PASS |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- An alarm on a real phone, by hand.

## References

- <https://github.com/alezenonos/nestbaby/issues/140>

## Change log

- 2026-12-25: created.
