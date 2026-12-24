# Report: sign out offline, typed passwords, the baby's sex in the policy

| | |
|---|---|
| Date created | 2026-12-24 |
| Last edited | 2026-12-24 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete in code; waiting for the owner's review |
| Related | Branch `claude/project-thread-ru0xpy`; code review of `main` at c2ba096 |

## Task

Alexandros: "Review the code once more", then "Yes, open a pull request" to fixing the three problems the
review found before his family installs the first version.

## Context

The review was by reading. Its first finding was that signing out without a connection probably closes the
app. The photo change (PRs 115 and 117) touches the same code, so this waited for it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Sign out offline | Say "you need a connection"; sign out on the phone only | Sign out on the phone only | A parent handing over a phone must be able to leave it. The keys to the session are deleted here, so the session cannot be used from this phone. The warning about changes and photos that would be lost still comes first | Agent |
| The same when the server fails | Keep the error; same path | Same path | The library had already removed the session and then threw, which closed the app too | Agent |
| Typed passwords | Keep across a rotation; do not save | Do not save | Android writes saved screen state to disk. The delete-account question already does this. The cost: turning the phone empties the password box | Agent |
| Date on the policy | New date; keep 24 December | Keep | It is today's date, and no version has been released | Agent |

## What was done

- `Auth.leave()` (`sync/backend/SignOut.kt`) signs out, and clears the phone's session when the server cannot
  be reached or fails. `Backend.endSession` uses it.
- The three account forms keep the password in memory only (`AccountScreens.kt`).
- The privacy policy names the baby's sex, and says guests see the baby's whole profile, which they do.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The old code failed offline and on a server error | `SignOutTest` with `leave()` only calling `signOut()` | An error reaches the caller | `HttpRequestException` and `UnknownRestException` | ISOLATED | PASS |
| The phone now signs out in both cases | `SignOutTest`, real sign-in library, a closed port and a server answering 500 | No error, no session left | As expected | ISOLATED | PASS |
| Typed passwords are not in the saved state | `TypedPasswordTest` on GitHub's emulator, before and after the fix | Fails before, passes after | Before: the emulator job failed (run 51583902527) while it passes on `main` at 732cf53. Its log does not name the failing test, so that it was this one is inferred. After: the emulator job passed at e327e5d (run 51589239790) | ISOLATED | PASS |
| The policy lists what the `child` table holds | Read the table, the sync settings and the policy | Every column about the baby named | Name, birth date, sex | STATIC | PASS |
| Signing out offline on a real phone | By hand, in flight mode | Welcome screen, no crash | Not done | - | NOT_ASSESSED |

## Outstanding / next steps

- The final QA pass should sign out in flight mode, and sign in again after.
- Offline, the server is not told of the sign-out, so its own record of the session stays until it expires.
- If a password reset loses its connection after the code was accepted, the parent can stay signed in with the
  old password. Seen while reading `BackendAccounts.resetPassword`; not changed here.

## Change log

- 2026-12-24: created.
