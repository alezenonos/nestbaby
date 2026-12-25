# Report: Test a second parent joining a family with many photos

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | branch `claude/project-thread-xn3qn6`; report 2026-12-23 photos only pass through |

## Task

"Is it going to sync though when my wife get the app?" The code says yes. The goal is to test it: a new second
parent joins a one-parent family that already has about sixty photos, and every memory and photo arrives, also when
they are more than the 50 MB that may wait on the server and when either app is closed partway.

## Context

An only parent's photos stay on their phone, because the server only passes photos on. Before this, one unit test
sent a single photo when a second parent joined, and the live two-phone test starts with both parents in the family.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where to test | Live two-phone test, or a stand-in store and a test database | Stand-in store for the phones, test database for the server's rules | The three live test accounts cannot do it: two already form a family, and a family of the third would need a fourth account to join it | Agent, a fourth account is the owner's choice |
| Size of the photos | Real 1 MB files, or a few bytes that count as 1 MB | A few bytes that count | Sixty real megabytes would slow every mutation run | Agent |

## What was done

- `SecondParentJoinsTest`: two phones with their own files over a store that keeps the server's rules (50 MB
  waiting, an hourly clean-up of what both parents have). Sixty photos, one on each memory.
- `supabase/tests/second_parent.test.sql`: the real database rules for the same story, joining by invite code. The
  sync parity check then runs on that data.
- No change to the app: the tests found no fault.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| All 60 older photos reach the parent who joins, each on its own memory, and the server keeps none | `SecondParentJoinsTest` | Letterbox design | As expected | ISOLATED | PASS |
| Over 50 MB, 50 photos of 1 MB go first and 10 follow after the clean-up | `SecondParentJoinsTest` | 50 MB limit | As expected | ISOLATED | PASS |
| Closing either app partway loses nothing | `SecondParentJoinsTest` | Letterbox design | As expected | ISOLATED | PASS |
| The parent who joins may read the 60 older memories, photos, files and the key; no file goes before they have it | `supabase/tests/run.sh` | Access rules | As expected | ISOLATED | PASS |
| The sync filter gives them the same rows | `sync_parity.py` after the test | Access rules | As expected | ISOLATED | PASS |
| The tests can fail | Broke the code on purpose: waiting mark removed before the upload; uploading for nobody; never confirming; clean-up after one parent; store refusing files | A test fails each time | Failed each time | ISOLATED | PASS |
| The same against the live services, with a real join | Not run | | | DEPLOYED | NOT_ASSESSED |
| Real phones, real picture sizes, Android stopping the app | Not run | | | DEPLOYED | NOT_ASSESSED |

One further break, counting a refused photo as sent, passes these tests, because the clean-up itself wakes the phone
up. `FamilyPhotosTest` covers trying again without that.

## Outstanding / next steps

- A live test of a real join needs a fourth test account.
- When the second parent joins the real family, compare the photos on both phones before relying on it.

## References

- `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`

## Change log

- 2026-12-25: created.
