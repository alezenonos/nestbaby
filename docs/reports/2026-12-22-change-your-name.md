# Report: Change your own name

| | |
|---|---|
| Date created | 2026-12-22 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Issue #90, branch `claude/project-thread-dhkp4r` |

## Task

Asked "a parent can't change their name after sign-up ... Shall I add a way to edit it?" (issue #90),
Alexandros answered "Yes". Goal: anyone in a family can change the name shown for them.

## Context

A display name was taken once, from the one typed at sign-up, when a parent created or joined a
family. The server has had a function to change it since the accounts and family migration
(`set_display_name`, 1 to 50 characters, the caller's own name only); nothing in the app called it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where | Family tab, own row; a new settings screen | Own row on the Family tab, which gets the chevron other tappable rows have | The name is already there with "You" next to it; no new screen | Agent, as issue #90 proposed |
| Who | Parents; parents and guests | Everyone in the family, their own name only | The server already allows it, and a guest can mistype a name too. A guest still sees no other name | Agent |
| Offline | Keep the change and send it later; need a connection | Needs a connection, and says so, keeping what was typed | Every other family change works this way; memberships are not writable from the phone | Agent |
| Earlier entries | Keep the old name; show the new one | They show the new name, and the dialog says so | Entries hold who logged them, not a name | Existing design |
| An account with no sign-up name | Ask when creating or joining a family; leave | Left out | The app's sign-up requires a name, so only accounts made by hand lack one, and they can now fix "Parent" on the Family tab | Agent; owner can overrule |

## What was done

- `family/NameChange.kt`: checks the name, asks the server, says why a save failed, and drops an
  answer that arrives after signing out. `MemberChanges` owns it, so signing out clears both.
- `FamilyService.setDisplayName`, sent by `BackendFamily` to the existing server function.
- `ui/FamilyScreen.kt`: your own row opens a "Your name" dialog.
- Tests: `NameChangeTest`, two cases in `MemberChangesTest`, two screens, and a two-phone test that
  changes parent B's name, waits for it on phone A and puts it back.
- README: the Family tab's line. No server change, so nothing to apply to the live backend.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A name is trimmed, 1 to 50 characters, and a wrong one is said without asking the server | `NameChangeTest`, seen failing before the code existed | Issue #90, server rule | As expected | ISOLATED | PASS |
| A failed save keeps the dialog open and says why; an answer after signing out is dropped | `NameChangeTest`, `MemberChangesTest` | Accounts and family design | As expected | ISOLATED | PASS |
| The server changes only the caller's own name and refuses a blank or long one | `supabase/tests/run.sh` (existing tests) | Accounts and family design | Passed | ISOLATED | PASS |
| The dialog and the tappable row look right | Screenshot tests, two new and eight re-recorded, looked at by the agent | Only your own row is tappable | As expected | ISOLATED | PASS |
| Style, detekt, Android Lint, coverage, debug build, backup scripts | `scripts/local-ci.sh`; the backup suite again after updating this machine's `age-keygen` | All pass | All pass | STATIC, ISOLATED | PASS |
| Mutation strength at least 90% | `:app:pitestDebug`, on commit `172eb7e` | 90% or more | 92% | ISOLATED | PASS |
| A name changed on one phone shows on the other, on the live services | `TwoPhoneSyncTest.aNameChangedOnOnePhoneShowsOnTheOther`, hand-started GitHub run on `172eb7e` | The new name, then the old one again | Job passed | DEPLOYED | PASS |
| The same after merging in the family deletion, history import and growth curves | The same suites on the merged branch | All pass | Result on the pull request | ISOLATED, DEPLOYED | NOT_ASSESSED here |

## Outstanding / next steps

- The new name shows once the next sync brings it, so the old one can stay for a moment after Save.
- Someone who leaves and joins again starts from their sign-up name, as before.
- Nobody has tried the dialog by hand on a phone.

## References

- Issue #90; `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md` ("changeable by its
  own parent"); `supabase/tests/sync_proof_schema.test.sql` and `guest_accounts.test.sql` (the
  server's rules for a name).

## Change log

- 2026-12-22: created.
- 2026-12-22: merged main (#86, #87, #88) and re-recorded the Family tab screens.
