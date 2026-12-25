# Design: sign in with Google

| | |
|---|---|
| Date | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | Direction approved 2026-12-25: Google next to email. Build now, merge after the first Play install |
| Builds on | `2026-12-18-accounts-and-family-design.md`, `2026-12-22-delete-account-design.md` |

## Why

Signing up by email takes a form, a password and a code from the inbox. A tired parent with a Google account on
the phone can do it in two taps.

## Goals

- "Continue with Google" on the first screen, next to email. Nobody has to use it.
- Consent to health data is asked of everyone, however they sign in.
- Someone without a password can still delete their account.
- One address is one account: Google with an address that already has an account opens that account.

## Non-goals

- Other providers, linking a different Google address to an account, and showing the profile picture.
- Suggesting an account before the button is tapped.

## What happens

1. The button opens the phone's own Google sheet. The app gets a signed token, and the server checks it. A one-time
   number, hashed in the token and sent plain to the server, stops a copied token from being used again.
2. A new account lands on **One last thing**: the name Google gave, to correct, and the same tick box and links as
   sign-up. It returns after a restart until it is answered, and
   whoever does not agree can sign out or delete the account there. The moment of agreeing is kept. An account that already agreed skips it.
3. **Delete my account** asks for the Google account again where there is no password. The app first compares that
   account with the signed-in one, because signing in as someone else would switch to, and delete, the wrong
   account. The server accepts a sign-in by password or by Google from the last five minutes.

| Case | What the parent sees |
|---|---|
| Sheet closed | Nothing; no error |
| No Google services or account | "Google sign-in isn't available on this phone." |
| Another account chosen when deleting | "That is a different Google account. Choose the one you use for NestBaby." |
| Offline | The usual message about needing a connection |
| Build without a client ID | No button; the first screen is as before |

## Known limits

- Choosing the account again is a tap, weaker than typing a password: whoever holds the unlocked phone can do it.
- The sign-in service keeps the picture link in the account's record. The app never reads it, and the policy says so.
- The server does not itself refuse an account that has not agreed; the app's screen is what asks, as at sign-up.
- Google's sheet cannot be driven by an automatic test. The [runbook](../../runbooks/turn-on-google-sign-in.md) has
  the checks to do by hand.
