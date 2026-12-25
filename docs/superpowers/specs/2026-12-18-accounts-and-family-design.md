# nestbaby accounts and family design

| | |
|---|---|
| Created | 2026-12-18 |
| Last edited | 2026-12-22 |
| Status | Approved in conversation by the human partner on 2026-12-18; this write-up awaits their read |
| Builds on | `2026-12-18-app-blueprint.md` (step 2; journeys J1, J2 and the sign-out part of J11), `2026-12-18-sync-design.md` (Access, Invitations and membership, On the phone) |

## Purpose

Say what a parent sees and what the app does when they create an account, sign in, create the
baby's profile, invite the other parent, join with a code and sign out. Like the other specs it
names no products, vendors or technologies.

## Why

Nothing can be logged for a shared baby until both parents have their own accounts in one family.
This is step 2 of the blueprint's build order and the first step with screens.

## Goals

- A parent gets from opening the app for the first time to the Today screen in a few minutes,
  without leaving the app.
- The other parent joins with a code and sees everything logged so far.
- A mistyped email address cannot hand the family's records to a stranger.

## Non-goals

- Signing in with an account from an outside provider (later, per the scope).
- Removing a parent, deleting an account, exporting data (blueprint step 8).
- More than one family per account, more than one baby, other carers.
- A dark theme.

## Anti-goals

- An account that whoever owns a mistyped email address can take over.
- Telling someone who guesses invite codes whether a code exists, was used or has expired.

## Constraints

- Server-enforced access, explicit invitations and local-first logging, as in the scope's
  architecture principles 1 to 4.
- The server side of families and invitations already exists (creating a family with its baby,
  creating, withdrawing and accepting an invitation). This design adds to it; it does not replace
  it.
- The app side depends on the phone side of the sync proof (sign-in, the on-device database, the
  upload queue), which is not built yet. This step reuses that sign-in rather than adding a second
  one.

## Approaches

| Approach | Trade-off | Chosen |
|---|---|---|
| Build on the sync proof's sign-in and the existing server functions; add the screens and one server change (a parent's display name) | Smallest amount of new code; must wait for the phone side of the proof | Yes |
| Build the screens now against a stand-in for sign-in, and connect the real one later | Screens can start today, but two rounds of integration and a stand-in to maintain | No |
| Let a parent in before their email is confirmed, and confirm later | No wait at sign-up, but whoever owns the mailbox can always get into an account by email, so a mistyped address hands the account over. It cannot be made safe without writing our own sign-in | No. First chosen by the human partner, then replaced by them once this flaw was found |

## What a parent sees

### Create an account

- Fields: name, email, password. The name is what the other parent sees next to entries.
- The password is at least 8 characters. The form says so before the parent types, not after.
- On success the app emails a 6-digit code and shows a screen to type it in. The parent cannot go
  further until the code is accepted. Decided by the human partner.
- An email already in use gets "That email already has an account. Sign in instead." with a link
  to sign in.
- Creating an account needs a connection; the form says so when there is none.
- The form links to the terms and the privacy policy, and has one box, never ticked beforehand, to
  agree that health information is kept. Without it no account is made. The version agreed to is
  kept with the account. Asked for by the human partner (2026-12-22).

### Confirming the email

- The code screen shows the address the code went to, with "Change email" (back to the form) and
  "Send a new code" (available again after a minute).
- A wrong or expired code gets one message: "That code didn't work. Check it or send a new one."
- A parent who closes the app before confirming lands on the code screen when they next sign in.
- Once the code is accepted the parent goes on to the baby's profile or to joining with an invite
  code.

### Sign in and forgotten password

- Sign in with email and password. A wrong pair gets one message that does not say which was
  wrong.
- A parent stays signed in. Logging keeps working offline with an expired session; uploads resume
  when it is refreshed (sync design).
- "Forgot password" emails a 6-digit code to type into the app, followed by a new password. The
  screen answers the same way whether or not the address has an account ("If that address has an
  account, we have sent a code").

### The baby's profile

- Fields: the baby's name and birth date (day-month-year; not in the future), and sex, which is optional
  and used for the growth curves (added 2026-12-25).
- "Bring my baby from another app" fills the same screen in from that app's file, for the parent to check,
  and goes on to the import (see `2026-12-21-import-design.md`).
- Saving creates the family and the baby together and makes this parent the owner. A parent who is
  already in a family never sees this screen.
- Only one parent does this; the choice before it says so. The server cannot tell that two profiles
  are the same baby, so if both parents create one there are two families.
- To undo that, the owner can delete their family from the Family tab while they are its only member
  and it holds no entry or memory. The server checks both. They then get the choice again, and can
  join with the other parent's code. A family in use cannot be deleted this way.

### Invite the other parent

- Shown once after the baby's profile, with "Skip for now", and reachable later from Family.
- Only the owner can create a code. The code is 10 characters with no look-alike characters, shown
  in two groups of five. It works once, lasts 72 hours and can be withdrawn.
- "Share code" opens the phone's share sheet with the code and a one-line explanation.
- Family shows whether a code is active. Creating a new code while one is active withdraws the old
  one first.
- For the owner, Family says how long the active code still works and has a button to withdraw it.
  The code itself is not shown again: it is shown once, when made, and only its hash is kept.
- When someone new is in the family, each parent's phone says so the next time the app is open
  ("Sam joined your family"), until they tap OK. The phone works this out from the family it
  syncs; the server sends nothing. A phone seeing the family for the first time announces nobody.

### Join with a code

- The other parent creates their own account (the same form), then enters the code. Letter case
  and spaces do not matter.
- On success they land on Today and see everything logged so far once the first sync completes; a
  progress line shows until it does.
- A wrong, used, withdrawn or expired code gets one message: "This code doesn't work. Ask for a new
  one."
- A parent already in a family is told so and the code is not used. One family per account.
- Repeated wrong attempts are slowed down by the server.

### Where a signed-in parent lands

| State | First screen |
|---|---|
| Signed out | Welcome |
| Signed up, email not confirmed | The code screen |
| Signed in, no family | A choice: "Create your baby's profile", "Bring my baby from another app" or "I have an invite code" |
| Signed in, in a family | Today |
| Was removed from the family | A notice that they no longer have access, then the same choice as "no family"; the phone's copy of the family's data is deleted (sync design) |

### Sign out

- From Family. If changes are still waiting to upload, the parent is warned that they would be
  lost and can cancel.
- Signing out clears the phone's copy of the family's data (sync design).

## Server changes

| Change | Why |
|---|---|
| A display name on each family membership, set when the family is created or an invitation is accepted, readable by the family's members, changeable by its own parent | Entries show who logged them. Today the membership holds no name |
| Creating a new invitation withdraws the owner's unused ones | One active code at a time |
| The owner can ask when the family's active invitation ends, and withdraw it without its code | Family shows whether a code is active and lets the owner cancel it; a phone cannot read invitations and does not keep the code |
| A limit on wrong invitation attempts per account | Listed as outstanding in the sync-proof report |
| The sign-in service is set to require a confirmed email, to confirm by a 6-digit code instead of a link, and to send password-reset codes the same way | The rules above. These are settings and email templates of the service, not code in this repository; the task report records them |

Every change comes with tests of the access rules, as the existing ones do.

## Risks

- **The emails must arrive.** Confirm-first makes sign-up depend on email delivery. The sign-in
  service's built-in sender is meant for testing and limits how many emails it sends per hour; a
  proper sender is needed before any family beyond the first uses the app.
- **This step waits on the phone side of the sync proof.** The server changes above do not.

## Testing

- Server: access-rule tests for the display name (a member can read it, a non-member cannot, only
  its own parent can change it); invitation tests for the single active code and the attempt limit.
- App, unit: form rules (email shape, password length, birth date), the mapping from server
  refusals to the messages above, and the choice of first screen for each state.
- App, screenshots: one per screen and per error state listed above.
- End to end on two emulators: A signs up, creates the baby and a code; B signs up, joins and sees
  A's entry.

## Decided by the human partner

- The invite status with a cancel button, and the notice that someone joined (2026-12-19, after a
  review of invites and sign-in against established guidance).
- A parent confirms their email with a 6-digit code before first use. (Their first choice was to
  confirm later; they changed it when the takeover flaw was found.)
- The design under "What a parent sees", as proposed in conversation.
- Email and password first; outside providers later (blueprint).

## The author's calls, for the human partner to check

- A display name per parent, asked for at sign-up.
- The two messages that deliberately reveal nothing (wrong sign-in, forgotten password).
- Password reset by code typed into the app, like confirmation, instead of a link.
- A wrong invite code is answered, not raised as an error, so wrong attempts can be counted.
- One active invite code at a time; codes shown in two groups of five.
- The "no family" choice screen and the removed-parent notice.

## Left to the builder

- Exact wording beyond the messages quoted here, and layout details not in the screen drafts.
- The size of the attempt limit.
- How the session is stored on the phone, within principle 7.

## Open questions

- None for this step.

## Change log

- 2026-12-18: created.
- 2026-12-18: confirm-later replaced by confirm-first with a 6-digit code, after checking what the
  sign-in service can do.
- 2026-12-19: invite status with cancel for the owner, and the notice that someone joined.
- 2026-12-20: other carers, left out above, are designed as guests in
  `2026-12-20-guest-accounts-design.md`, with a limit of two parents, removing and leaving.
