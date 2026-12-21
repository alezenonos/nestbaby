# Report: Three-phone guest test on the real services

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | PR #82; guest accounts design, step 4; branch `claude/project-thread-m1ab4b` |

## Task

Alexandros, after creating a third test account and adding its sign-in to the repository's secrets:
"This is set. Can you build it?" The goal: the last step of the guest accounts design, a test of the
guest's journey on three phones against the real backend and sync service.

## Context

Guest accounts were built in three steps (server rules, invite and join, the guest's view with leave
and remove) and checked on a throwaway database, by unit tests and by screenshot tests. Nothing had
followed a guest through the real services: whether the sync service really keeps memories and
member names off a guest's phone, whether removing a guest really empties their phone, and whether
an entry the guest's phone had not sent really arrives after the removal (the change of 2026-12-20).
The two-phone test could not do it because both its accounts are parents of the test family.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the test lives | more tests in the two-phone class; a class of its own | `GuestThreePhoneTest`, same package, so the same GitHub job runs it | The two-phone class is already long and signs in two phones per test; the guest's phone is only needed here | Agent |
| How the test can run every time | a fresh account per run; one account that is in no family between runs | One account: every test invites it as a guest and it is removed before the test ends; a run that failed part-way is repaired at the start of the next (the guest leaves) | No accounts pile up on the live backend; the design lets a removed guest join again | Agent |
| Who the guest is | the guest chooses; the owner's code says | The owner's code says "grandmother" | The owner's choice winning is the path the owner asked for ("give the control to the parents") | Agent, from the owner's decision of 2026-12-20 |
| Time of the unsent entry | the phone's clock; the server's clock | One second after the server's own joining time, with the removal at least three seconds later | The server accepts a late entry only if it happened during the membership by its own clock; an emulator's clock can be off | Agent |
| Labels | one journey test; one test per critical instance | Three tests labelled C2, C7 and C4 | The release gate reads a test's label to know which claim it proves | Agent |
| A real memory in the test | assert only "no memory on the guest's phone"; write one first | The owner writes a memory first and the other parent's phone must show it | Otherwise an empty family would pass the check without proving anything | Agent |

## What was done

- `app/src/androidTest/.../sync/e2e/GuestThreePhoneTest.kt`: three phones (owner A, parent B, guest
  C) in one test process.
  - C2: the guest joins with the owner's code; their phone has the family and baby, no member but
    themselves, the owner's entry reading "Family", and no memory although the family has one; both
    parents see "guest, grandmother" and the guest's entry under the guest's name.
  - C7: the owner removes the guest; the guest's phone loses the baby, every entry and every
    member, the server no longer counts them as a member, and the owner's phone keeps their entry.
  - C4: the guest logs while offline, is removed, comes back online; the entry reaches the owner's
    phone with the guest as its author.
  - Clean-up after each test, also when it fails: the guest phone's copy and unsent changes are
    dropped, the invite code withdrawn, the guest removed, and what the test wrote deleted.
- `.github/workflows/ci.yml`, `release.yml`: the third account's sign-in is passed to the test job
  the same way as the other two.
- README, the guest accounts design and the assessment plan (C2, C4, C7) say what the test covers.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The test compiles and meets the style rules | `./gradlew :app:compileDebugAndroidTestKotlin :app:ktlintCheck :app:detekt :app:detektDebugAndroidTest` | no errors | no errors | STATIC | PASS |
| The other suites still pass | `scripts/local-ci.sh` | all green or skipped with a reason | every suite it can run passed (table on the pull request) | ISOLATED, INTEGRATED | PASS |
| The tests leave nothing behind | query of the live backend after the run | no entry, memory or active guest from the run | none found | DEPLOYED | PASS |
| The clean-up after a failed test | a failing run | nothing left behind | no test failed, so not exercised; the automated review's finding (the owner's phone could keep an unsent test write) is fixed by draining that phone first | STATIC | NOT_ASSESSED |
| A guest's phone gets the log but no memory or other member (C2) | hand-started CI run 50875227079 on commit 4bb0066, job "Two-phone sync (real backend)" | test passes | job passed; afterwards the live backend holds the guest's membership as "guest, grandmother, removed" (last removed 19:02 UTC) | DEPLOYED | PASS |
| Removing a guest empties their phone and keeps their entries (C7) | same run | test passes | job passed | DEPLOYED | PASS |
| A removed guest's unsent entry arrives (C4) | same run | test passes | job passed | DEPLOYED | PASS |

## Outstanding / next steps

- The job's log does not list single tests, so "the three tests passed" rests on the job passing
  with all three in its package and on the guest's membership row the run left on the backend.

- Not covered by this test: a guest leaving by themselves, removing a parent, a guest who chooses
  who they are, the notice the owner gets, and the guest's screens on a device.
- Known limits from the change of 2026-12-20 stay: a former member's unsent edit or delete is still
  refused, and a late entry has no time limit.
- The live test family is shared by every run: two runs at the same time can trip over each other
  (one invite code per family, one guest account). Re-run one at a time.
- The job and its release-gate step are still called "two-phone"; renaming them is a separate change.
