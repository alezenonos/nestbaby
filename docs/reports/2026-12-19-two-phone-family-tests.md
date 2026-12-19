# Report: two-phone family tests

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | third pull request of the accounts and family build plan; follows PR 30 and PR 34; branch `claude/project-thread-m1ab4b` |

## Task

The build plan's last step: prove on two phones, against the real backend and sync service, that
both parents end up in one family and see each other's entries, using the app's own code.

## Context

The family screens (PR 30) call the server through `FamilyService`, read the family through
`familyView`, and since PR 34 save entries where `logContexts` says. None of that had run against the
real server: the existing two-phone test set the family up with direct calls and a hand-made
context. The two test accounts are already in one family.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How much of the join journey to test on every run | A fresh join each run; the answers the app gets once both parents are in the family | The second | An account can be in one family only and nothing removes a parent yet, so a join cannot be repeated with the same two accounts. A fresh join each run needs either new confirmed accounts every time or an admin key in CI to undo the join; neither is acceptable without the owner's say | Agent; flagged to the owner |
| Where the tests live | A new test class; the existing two-phone class | The existing class | Same sign-in and set-up; a second class would repeat it and sign in twice as often | Agent |
| The invite code a test makes | Leave it; revoke it | Revoked at the end of the test | No live code is left on the test family between runs | Agent |

## What was done

`app/src/androidTest/.../sync/e2e/TwoPhoneSyncTest.kt`, two tests:

- `theFamilyFunctionsAnswerTheAppAsTheDesignSays`: through `FamilyService`, the owner gets a
  ten-character code from the agreed alphabet; the other parent is told only the owner can invite;
  a parent already in a family is told so when joining (the code is not spent) and when creating a
  second family.
- `C1_bothParentsSeeTheSameFamilyAndLogIntoIt`: `familyView` on each phone shows the same family and
  baby, the owner first and both names; entry stores built from `logContexts` (the app's wiring) carry
  an entry from one phone to the other, in that family, under its author's name.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The new tests compile and pass style, code smells and Android Lint | `scripts/local-ci.sh` | pass | passed | STATIC | PASS |
| The family functions answer the app as designed | the `sync-e2e` job, started by hand on the branch | owner: code of 10 characters from `ABCDEFGHJKMNPQRSTUVWXYZ23456789`; non-owner: refused; already in a family: refused | the job passed on commit a42f884 (run 50482380746) | DEPLOYED | PASS |
| Both parents see one family and each other's entries (C1) | the same job | same family and baby on both phones, owner first; the entry on the other phone under "Parent A" | the job passed on commit a42f884 (run 50482380746) | DEPLOYED | PASS |
| A first-time join through the app (create, invite, join) | none | second parent joins with the code | not run | DEPLOYED | NOT_ASSESSED |
| The screens themselves on a device (typing the code, the share sheet) | none | | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- A first-time join is still not repeated by any automated test. Once a parent can be removed
  (planned), the test can remove the second parent and join again on every run.
- The screens are covered by screenshot tests only; nobody has walked the journey on a real phone.
- Owed by the owner: whether to accept this scope, or to provide a way to reset the test accounts.

## References

- `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md`
- `docs/assurance/assessment-plan.md` (C1)

## Change log

- 2026-12-19: created.
- 2026-12-19: the `sync-e2e` job passed on commit a42f884 (hand-started run 50482380746). The job
  log does not name each test; a failing test fails the job, and both new tests are in the package
  it runs. `docs/assurance/assessment-plan.md` C1 updated with this evidence.
