# Report: Delete my account

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review, CI and the live migration) |
| Related | Branch `claude/project-thread-6n9j00`; design `docs/superpowers/specs/2026-12-22-delete-account-design.md` |

## Task

Alexandros: "Wait for Google play. In the meantime can we progress the app in terms of anything pending before publishing a first version?" This part is deleting an account: check the store's rule, settle what happens to the family when its owner goes, then build it.

## Context

The privacy policy promised deletion by email, but nothing carried it out. Deleting a user by hand in the backend's dashboard would have left a family without an owner. The store asks for a path in the app and a web page (support answers 13327111 and 10787469, read 2026-12-22); a contact address on the page is accepted.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| The owner deletes and another parent remains | the other parent takes over; delete the family; refuse until handed over | the other parent becomes the owner and keeps the log | One parent must not erase the other's history | Human, 2026-12-22 |
| The only parent deletes | keep the log for guests; delete all | the whole family goes; guests keep their accounts | Nobody is left who could manage it | Agent, on the page he approved |
| Undo | a waiting period; none | none, with the password asked again | Simple and honest; the warning says so | Same |
| The family changes between the warning and the tap | carry on; refuse | refuse, nothing deleted | What happens must be what the person read | Agent |
| Changes not yet uploaded | ignore; wait | wait when the log stays | The other parent would lose them | Same as undo |
| Web page | contact address; a form with sign-in | page with a contact address and a runbook | The store accepts it, and there is no second sign-in to protect | Same |

## What was done

- `supabase/migrations/20261223000000_delete_account.sql`: `delete_account` for the app, `remove_account` for requests by email, and a guard so an active owner can never be marked as having left.
- "Delete my account" on the Family tab and on the first screen of someone without a family, with a dialog that says what goes in their case. An only parent is told to save a copy first.
- `docs/legal/delete-account.md`, the policy and terms (new date, also in `POLICY_VERSION`), the runbook `delete-an-account.md`, and a step in the restore runbook that repeats deletions.
- README, blueprint, sync design and assessment plan updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Each kind of person's account goes, and the log stays or goes as the design says | `supabase/tests/run.sh` (failed before the migration existed) | design, "What happens" | passes | INTEGRATED | PASS |
| Refused for someone else's account, signed out, without a password typed in the last 5 minutes (an emailed code does not count, review finding), or when told otherwise | same | design, "Rules" | passes | INTEGRATED | PASS |
| Two parents acting at the same moment leave one family with one owner | two database sessions by hand, six orders | one side refused, no deadlock | as expected | INTEGRATED | PASS |
| Starting a family on another phone while deleting never leaves it without an owner (review finding) | two database sessions by hand, both orders; before the fix one order left an ownerless family | the second is refused | as expected | INTEGRATED | PASS |
| The dialog says what goes, waits for unsent changes and keeps no answer after a sign-out | `AccountDeletionTest`, 19 tests, failing first | design, "What a person sees" | passes | ISOLATED | PASS |
| The screens look as designed | screenshots recorded on Linux and looked at | the approved page | as expected | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
| The app's call to the server, and clearing the phone afterwards | | needs the live migration and a throwaway account | | DEPLOYED | NOT_ASSESSED |
| The store accepts the page | | only its review can say | | EXTERNAL | NOT_ASSESSED |

## Outstanding / next steps

- The migration must be run on the live server after the merge. Until then the button answers "Something went wrong. Please try again."
- Then try it on a phone with a throwaway account.
- If the server deletes the account but its answer is lost, the phone shows a connection message and stays signed in until its session cannot be renewed. Trying again says the password is wrong.
- Photos: their files need their own removal when a family goes; that belongs to the photos work.
- After a total loss of the database, deletions made in the app since the last backup are not on record anywhere else (restore runbook, step 6).
- Give the delete account page's address to the store when filling in its forms.

## References

- <https://support.google.com/googleplay/android-developer/answer/13327111>
- <https://support.google.com/googleplay/android-developer/answer/10787469>

## Change log

- 2026-12-23: created.
