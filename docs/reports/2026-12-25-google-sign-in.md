# Report: sign in with Google

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review; to be merged after the first Google Play install) |
| Related | Branch `claude/project-thread-vq7rxj`; design `2026-12-25-google-sign-in-design.md` |

## Task

"The sign up code arrived. I might want to login with Google instead though." He chose "Google and email", and then
asked to have it built before the first Google Play version is out. Goal: Google next to email, with consent, deletion
and the privacy policy still right, kept unmerged until that version is on his phone.

## Context

Accounts were by email only. Two things assumed so: the consent tick box was on the sign-up form, and the server's
`delete_account` accepted only a password typed in the last five minutes.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Ways to sign in | Google only; email only; both | both | Nobody needs a Google account to use the app | Human |
| When | wait; build now and merge later | build now, merge after the first Play install | The first version stays small | Human |
| How Google is asked | a web page; the phone's own sheet | the phone's own sheet | Two taps, and no web address to keep | Agent |
| Consent for a new Google account | tick on the first screen; a screen after signing in | a screen after signing in | The first screen stays short, and people with an account are not asked again | Agent (shown in the proposal) |
| Proof before deleting without a password | nothing; an emailed code; Google again | Google again | Same moment, same five-minute rule | Agent (shown in the proposal) |
| Another account chosen when deleting | let the server decide; compare first | compare first | Signing in would switch accounts, and the wrong one would be deleted | Agent |
| Build without a client ID | fail; hide the button | hide the button | Merging changes nothing until the set-up is done | Agent |

## What was done

- `account/Google.kt`, `account/UnfinishedAccount.kt`: Google's answers, the one-time number, and who still has to agree.
- `account/AccountFlow.kt`, `account/Landing.kt`, `family/AccountDeletion.kt`: signing in, the finishing step, deletion.
- `sync/backend/GoogleSheet.kt`, `BackendAccounts.kt`, `Backend.kt`: the phone's sheet and the sign-in service.
- `ui/account/Google.kt` and small changes to the first screen, the deletion question and `AppRoot`.
- Migration `20261225150000_delete_account_with_google.sql`: `delete_account` also accepts a recent Google sign-in.
- Privacy policy, deletion page, README, runbook `turn-on-google-sign-in.md`, and the setting in the release workflow.

The code review before the pull request found seven faults, all fixed: a leftover message after "Use another account", a
password asked for from a Google-only parent after a failed refresh, no way to delete without agreeing, no moment of
agreeing kept, a choice lost when the phone rotates, going back while the answer is saved, and buttons squeezed off the
first screen when the phone is on its side. Those fixes are in code that only the compiler and the screenshots check.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A Google sign-in under five minutes old can delete; an older one cannot | `supabase/tests/run.sh`, failing before the migration | deleted; refused | as expected | ISOLATED | PASS |
| A new Google account must give a name and agree before anything else; one that agreed is not asked | `UnfinishedAccountTest`, `LandingTest`, `AccountFlowTest` | asked; not asked | as expected | ISOLATED | PASS |
| Closing the sheet says nothing; a phone without Google says so | `AccountFlowTest`, `AccountDeletionTest` | as the design's table | as expected | ISOLATED | PASS |
| Deleting with Google sends the choice once, and keeps asking for Google after a refusal | `AccountDeletionTest` | as the design | as expected | ISOLATED | PASS |
| The one-time number is hashed as Google expects; the account number is read from a token, and a broken token gives none | `GoogleTest` | the published SHA-256 test value; the number; none | as expected | ISOLATED | PASS |
| Screens without a client ID look as before | screenshot tests | no reference changed | none changed; six added and looked at | ISOLATED | PASS |
| Tests seen failing before the code | the Kotlin tests were written first, but the build's downloads were refused at the time | a failing run | not seen for the Kotlin tests; seen for the database test | ISOLATED | PARTIAL |
| Rotating the phone or being offline while Google's sheet is open | by hand | the choice is not lost; a message | not run | DEPLOYED | NOT_ASSESSED |
| Real sign-in, new and existing address, on a phone | runbook, part 6 | as the design's table | not run: needs the Google set-up | DEPLOYED | NOT_ASSESSED |
| Deletion refuses another Google account on the real server | runbook, part 6 | refused, nothing deleted | not run; the check is in code no automatic test runs | DEPLOYED | NOT_ASSESSED |

The results of every suite are in the local checks table on the pull request. The emulator and two-phone tests cannot
run in a cloud container.

## Outstanding / next steps

- Merge only after the first Google Play version is on Alexandros's phone. Before merging, set the policy's "Last
  updated" date and `POLICY_VERSION` to that day.
- The migration is not on the live database. It comes before a build that shows the button.
- The Google set-up is Alexandros's: the runbook has the steps.

## References

- [Credential Manager, sign in with Google](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- [Supabase, login with Google](https://supabase.com/docs/guides/auth/social-login/auth-google)

## Change log

- 2026-12-25: created.
