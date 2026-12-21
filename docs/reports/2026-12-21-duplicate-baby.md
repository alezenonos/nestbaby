# Report: Undo a second family made for the same baby

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review, CI and the live migration) |
| Related | Pull request 86, branch `feat/delete-empty-family`, on top of pull request 83 |

## Task

Alexandros, on the "You're in" screen: "How do we ensure duplicate baby entry is not created? The one initiating it is the one to create the baby profile, right?" Offered clearer words and a way to delete an empty family, he answered "Let's implement the ones you can".

## Context

If both parents create the baby's profile before either invites the other, there are two families for one baby. An owner cannot leave a family, and an account in a family cannot use an invite code, so the second parent was stuck.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to handle a duplicate | detect it; merge families; clearer words and an undo | clearer words and an undo | The server cannot tell two profiles are one baby; merging is large and risky for little use | Proposed by the agent, accepted by the human |
| When a family can be deleted | any time; while empty | owner is the only active member, and no entry or memory exists | Nothing anyone logged can be lost | Same |
| Someone who joined and was removed | blocks deleting; does not | does not block | A guest invited into the wrong family should not trap the owner. Known limit: an entry that person's phone has not sent yet is then refused | Agent |
| Entries logged and deleted again | count as logged; do not | do not count | A parent who only tried the app out can still undo | Agent |
| Changes still on the phone | ask the server anyway; wait | wait, as leaving does | The server must judge "empty" on everything the parent did | Agent |

## What was done

- `supabase/migrations/20261221213000_delete_empty_family.sql`: the function `delete_family()`.
- The Family tab offers "Made by mistake? Delete this family" to an owner who is alone with nothing logged, and asks before doing it.
- The "You're in" screen says only one parent creates the profile.
- Schema tests in `supabase/tests/delete_family.test.sql`; README and the accounts design updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Refused with an entry, a memory or another member, for a non-owner and signed out | `supabase/tests/run.sh` (failed before the migration existed) | accounts design, "The baby's profile" | passes | INTEGRATED | PASS |
| Leaves nothing of that family behind, does not touch the other, and the parent can then join it | same | same | passes | INTEGRATED | PASS |
| Someone joining or logging at the same moment loses nothing | two database sessions by hand, both orders of each | first one wins, the other is refused; no deadlock | as expected | INTEGRATED | PASS |
| The app offers it only to an owner alone with nothing logged, and waits for unsent changes | `FamilyViewTest`, `MemberChangesTest` (written with the code, not run failing first) | same | passes | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
| On a phone against the live server: the tabs give way to the choice after deleting | | | needs the live migration | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- The migration must be run on the live server after the merge. Until then the button answers "Something went wrong. Please try again."
- Try it on a phone after that, with an account whose family can be thrown away.

## Change log

- 2026-12-21: created.
