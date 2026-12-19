# Report: Account screens (sign up, confirm, sign in, reset)

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | branch `claude/project-thread-m1ab4b`; first of three pull requests for the app side of `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md` |

## Task

"MVP looks good. Can we work on the authentication piece, [the backend] and the [sync service]
aspects?" and, on the three-part build plan for the screens, "OK". Goal of this part: a parent can
create an account, confirm their email, sign in and reset a forgotten password, and the app picks
its first screen from who is signed in.

## Context

The server side of accounts and families and the phone side of the sync proof (sign-in call,
on-device copy, upload queue) are merged. The app still opened on the draft over sample data, with
no screens for an account. The baby profile, invite and join screens are the next pull request.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the work is split | one pull request; three | Three: account screens, family screens, two-phone join test | Each leaves the app working and is small enough to review | Human (approved the plan) |
| A build without backend settings | fail to start; open the draft over sample data | Open the draft | Screenshot tests, forks and fresh clones have no settings | Agent, listed in the plan |
| Where the parent's name lives between sign-up and the family step | ask again later; keep on the phone; keep with the account | With the account, set at sign-up | Survives closing the app after confirming; nothing extra stored on the phone | Agent, listed in the plan |
| "Signed up, not confirmed" state | remember it on the phone; learn it at the next sign-in | Next sign-in: the service refuses with "not confirmed", the app sends a code and shows the code screen | The design says "when they next sign in"; nothing to store | Agent |
| A malformed email on sign-in | say the email is malformed; same message as a wrong pair | Same message | The design: one message that does not say which was wrong | Agent, per design |
| Forgotten password when the service fails for an unknown reason | show the failure; show the usual "if that address has an account" line | The usual line; only "no connection" and "too many tries" are shown | The answer must not differ by whether the address exists | Agent, per design |
| The sender emails a link, not a code | block sign-up until codes work; let the code screen cope | Code screen says what to do with a link and offers "I used the link, sign in" | The hosted service cannot send code emails until its own email sender is set up (owner chose not to upgrade for this) | Human (keep going with links for now); wording by agent |
| Where a request to the service runs | in the screen, cancelled by a rotation; in a scope that lives as long as the app | App-long scope handed to `AccountFlow` | A rotation mid-request must not lose a sign-up; it also keeps the flow's functions plain, which mutation testing checks more usefully | Agent |
| "Too many tries" from the service | fold into the general failure; its own message | Its own message | The built-in sender allows only a few emails an hour, so it will be seen in testing | Agent |
| Signed in but no family | hide the two ways forward; show them switched off | Shown switched off with a line saying they arrive next, plus Sign out | The next pull request adds them; a parent must not be stuck | Agent |
| Removed-from-family notice | build now; build with removal | With removal (last build step) | Nothing can trigger it yet | Agent, listed in the plan |

## What was done

- `account/`: `AccountForms` (name, email, password and code rules), `AccountService` (what the
  screens need from the sign-in service, its results, and the mapping from the service's refusal
  codes), `AccountFlow` (which screen and message follow each action, the one-minute wait before a
  new code), `Landing` (first screen from sign-in state and family membership).
- `sync/backend/BackendAccounts`: the service over the sign-in library. `Backend` gains `accounts`
  and `inFamily(userId)`, read from the phone's copy.
- `ui/account/`: Welcome, Create account, Code, Sign in, Forgot password, Set a new password,
  the no-family choice and a loading screen. `ui/AppRoot` picks between them and the tabs.
- `NestBabyApplication` holds the backend connection and the sign-in screens' state across
  rotation; `MainActivity` uses them when backend settings exist.
- `FullScreen` in `ui/NestBabyApp.kt` went from private to internal so the new screens reuse it.
- README and CLAUDE.md say what a build with backend settings now opens on.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Form rules: name 1 to 50, password at least 8, code exactly 6 digits with spaces ignored, email trimmed and lower-cased | `AccountFormsTest` | as in the design | passes | ISOLATED | PASS |
| Messages and screen changes for each result, including the quoted design sentences | `AccountFlowTest` | design, "What a parent sees" | passes | ISOLATED | PASS |
| A new code only after a minute | `AccountFlowTest` | 60 seconds | passes | ISOLATED | PASS |
| First screen for each state | `LandingTest` | design, "Where a signed-in parent lands" | passes | ISOLATED | PASS |
| Screens render as intended | 11 screenshot tests, references looked at by the agent | readable, nothing clipped at 390 x 844 | as expected | ISOLATED | PASS |
| Whole local check | `./gradlew ci` (lint, unit tests, coverage, screenshots, mutation testing) | green, test strength at least 90% | `BUILD SUCCESSFUL`, test strength 92%, run before merging the latest main (which changed only CI and docs) | ISOLATED | PASS |
| The adapter's calls against the real sign-in service (sign up, confirm, resend, reset) | none | - | - | - | NOT_ASSESSED |
| Sign-in and first-screen choice on a device with backend settings | none (no emulator in the agent's container) | - | - | - | NOT_ASSESSED |
| Screen reader and large-font behaviour | none | - | - | - | NOT_ASSESSED |

Test order: the tests were written before the code, but the first compile of this container's
build was still downloading when the code was written, so the tests were first run after it.
They were not seen failing first.

Review: the code review skill ran over the diff and raised three findings, all fixed: a rotation
on a signed-out screen went back to Welcome; a reset whose password save failed left the parent
signed in on the old password with no message; a sign-in before confirming hid a failed code
email and locked "Send a new code" for a minute.

## Outstanding / next steps

- **Owner: try a real sign-up** on the emulator with backend settings: create an account, tap the
  link in the email, return and sign in. This is the first real run of `BackendAccounts`.
- **Password reset cannot complete in the app** until the service emails codes. That needs the
  project's own email sender (also needed for the sending limit) and the two email texts changed to
  carry the code. Owner decision pending on which sender.
- If a reset code is accepted but saving the new password fails, the parent is signed out again
  and sent back to ask for a new code, with a message. The tabs may flash for a moment in between.
- Hosted settings changed by the owner on 2026-12-18: confirmed email required, minimum password
  of 8 characters, 6-digit codes.
- The no-family choice screen's two buttons are switched off until the family screens land.
- Today and the other tabs still show sample entries for a signed-in parent; the logging work
  replaces that.
- An address that already has an account is detected from the shape of the service's answer (a
  user with no sign-in identity). If the service changes that, the parent would be sent to the code
  screen instead of seeing "That email already has an account".

## References

- Design: `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md`
- Server side: `docs/reports/2026-12-18-accounts-and-family-server.md`
- Phone side of the sync proof: `docs/reports/2026-12-18-sync-proof-phone.md`

## Change log

- 2026-12-18: created. Local check green after the review fixes (sixth run; earlier runs failed on
  lint, on mutation strength at 89%, and on one test after the review fixes).
- 2026-12-18: two findings from the automated review on the pull request, both reproduced with a
  failing test first and fixed: a signed-in parent was taken off Today when the session could not
  be checked offline (the first screen now keeps the last known sign-in), and an answer arriving
  after the parent moved to another screen could replace that screen (late answers are dropped and
  a second request is not sent while one is pending). ISOLATED, PASS; on a device NOT_ASSESSED.
