# Design: a daily limit on entries

| | |
|---|---|
| Date | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | Approved 2026-12-25 (15:03 UTC) |
| Builds on | `2026-12-18-sync-design.md`, `2026-12-21-import-design.md` |

## Why

Before families we do not know join, one of them must not be able to fill the database. A family logs a few dozen
entries on a busy day, so 500 stops abuse without touching normal use.

## Goals and non-goals

- At most 500 logged entries per family per day, guests' included. Imports and restored copies are counted apart.
- An entry over the limit is never dropped, and the person knows it is waiting.
- Entries made offline are not held back for arriving together.
- Not covered: how many memories a family writes, and how large one entry is. Both are to be closed separately before
  other families join.

## Rules

- A day is a UTC day, on the server's clock.
- A new entry counts for the day it happened, if that is today or one of the 30 days before. If that day is full, or
  the entry is older or in the future, it counts for today. If today is full too, the server refuses it for now.
- An entry that belongs to a parent's import counts for today, against 50,000 a day.
- What a member had not sent before leaving counts for today, against 500 a day of its own, so nobody who was removed
  can use up the family's day.
- Editing, deleting or sending an entry again never counts. Deleting makes no room.
- The server's refusal is one the app treats as temporary, also in versions from before this change.
- The phone keeps the change at the head of its queue and asks again after 15 minutes, or as soon as it wakes later than that
  or a new day starts. An import carries on where it
  stopped.

## What the person sees

- The entry on their own phone, as usual.
- Beside the baby's name on Today: "Waiting to sync".
- On Today, while anything waits: how many changes are only on this phone, why, and that the phones do not get each
  other's changes until then, so any medicine should be told to the others. The sync client applies nothing it
  downloads while a change of its own waits, so this holds in both directions.
- Signing out warns about unsent changes, as before.

## Approaches

| Approach | Trade-off |
|---|---|
| Count for the day it happened, then for today (chosen) | Fair to a phone back from two weeks offline; someone could once fill the last 30 days too |
| Count only for the day it arrives | Simpler, but a long offline batch would hold back today's entries, medicine included |
| Refuse for good | The app would undo the entry: data loss |
| Limit in the app only | Anyone calling the server directly passes it |

The count is a small table on the server, one row per family, day and kind (logged, imported, left). Counting the entries themselves would be
slower and could be got round by deleting them or moving their time.
