# Design: delete my account

| | |
|---|---|
| Date | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | Approved 2026-12-22 (23:49 UTC) |
| Builds on | `2026-12-18-app-blueprint.md` (step 8, journey J11), `2026-12-20-guest-accounts-design.md` |

## Why

The privacy policy promises deletion, and the app store requires it before a public release: a path in
the app, and a web page for people who no longer have the app.

## Goals

- Anyone can delete their account from the app, or ask for it from a web page.
- Nobody loses a log that another parent still uses.
- Before confirming, the person reads exactly what goes and what stays, and that is what happens.

## Non-goals

- A waiting period or an undo.
- Handing the family over without deleting the account.
- Removing single entries of the person who left; the policy offers that by email.
- Photos. When they exist, deleting a family must also remove its files (see "Later").

## What happens

| Who deletes | The family | What they logged |
|---|---|---|
| The owner, another parent remains | The other parent becomes the owner; unused invite codes stop working | Stays, without a name |
| The other parent, or a guest | Unchanged | Stays, without a name |
| The only parent, with or without guests | Deleted with the baby, the log, the memories and the imports. Guests keep their accounts | Deleted |
| Someone in no family | | What they logged in a family they left stays, without a name |

The first row is the owner's decision (2026-12-22). The rest are the author's calls, shown to him on the
same page.

## What a person sees

- "Delete my account" under "Sign out": on the Family tab, and on the first screen of someone without a
  family.
- A dialog that says what goes and what stays in their case, and asks for the password. An only parent's
  title names the log, and the text says to save a copy first to keep it.
- Entries still to upload for a log that stays are sent first; until then the dialog says to wait.
- Afterwards the phone's copy is cleared and the welcome screen shows, as after signing out.

## Rules

- The server decides what goes. The app sends what the person was told, and the server refuses if that is
  no longer true, for example when the other parent left a moment ago.
- The password must have been typed in the last 5 minutes; signing in with an emailed code does not count. The server checks this, not only the app.
- A family never loses its owner while it exists, whatever is asked at the same moment.
- A session that outlives its account reads and writes nothing.
- Encrypted backups keep deleted data until they expire after 40 days.
- A request by email runs the same server code by hand (`docs/runbooks/delete-an-account.md`).

## Approaches

- **When the owner goes:** pass the family on (chosen); delete it for everyone, which lets one parent erase
  the other's history; or refuse until they hand it over, which adds a step and a screen.
- **Where it runs:** a database function (chosen: one transaction, tested with the access rules) or a
  separate server program with an administrator key, which is one more thing to deploy and protect.
- **Web page:** a page beside the privacy policy with a contact address (chosen; the store accepts it) or a
  web form with its own sign-in.

## Later

- Photos: files are not removed by deleting database rows, so that work needs a clean-up of files whose
  family no longer exists. It then also covers `delete_family`.

## Change log

- 2026-12-22: created and approved.
