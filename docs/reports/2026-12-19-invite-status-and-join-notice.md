# Report: invite status with cancel, and the notice that someone joined

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | follows the family screens (PR 30) and the review of invites and sign-in; branch `claude/project-thread-m1ab4b` |

## Task

The owner asked to "think about invite issues and login edge cases" against established practice.
The review found that an owner cannot see whether an invite code still works, cannot withdraw it
from the app, and is not told when someone joins. He approved building the first three remedies:
the invite status with a cancel button, and the notice that someone joined.

## Context

A phone cannot read invitations, and the code is shown once and stored only as a hash, so the
status has to come from the server. The server could withdraw an invitation only by its code,
which the owner's phone no longer has. The list of parents already syncs to every phone.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Build the invite status, cancel and join notice | Build now; leave for later | Build now | So a code that reached the wrong person is seen and can be stopped | Human |
| What the server tells the owner | The code again; only when the live invitation ends | Only when it ends | Showing the code again would mean storing it readable; the hash stays the only copy | Agent |
| How to withdraw without the code | Keep the code on the phone; a function that withdraws the family's unused invitations | The function | Nothing sensitive kept on the phone; works after a reinstall | Agent |
| Who may ask and withdraw | Any parent; the owner only | Owner only | Same rule as creating a code | Agent |
| How the notice is produced | Server push; the phone compares the synced parents with those it has seen | The phone compares | The sync design has no server push; no new server data | Agent |
| First time a phone sees a family | Announce everyone; announce nobody | Nobody | A parent who has just joined or signed in again should not be told the family "joined" | Agent |
| Notice form | A brief message that disappears; a dialog until OK | Dialog | It is a safety notice; it should not be missed | Agent |
| Sign out | Keep what was seen; forget it | Forget | Signing out leaves nothing about the family on the phone (C7) | Agent |
| Cancel confirmation | Ask "are you sure"; cancel at once | At once | Making a new code takes two taps | Agent |

## What was done

- `supabase/migrations/20261219120000_invitation_status.sql`: `invitation_status(target_family)`
  and `cancel_invitation(target_family)`, owner only, with tests in `supabase/tests/`.
- `family/InviteStatus.kt`: what the owner's phone last heard, `check`, `cancel`, `forget`, and
  `inviteLine` ("Invite code active · ends in 2 days").
- `family/JoinNotices.kt`, `family/PhoneSeenMembers.kt`: who the phone has seen, who is new, the
  notice's words.
- `family/FamilyService.kt`, `sync/backend/BackendFamily.kt`: the two new calls.
- `ui/FamilyScreen.kt`, `ui/FamilyTab.kt`, `ui/AppRoot.kt`, `ui/Flows.kt`, `NestBabyApplication.kt`:
  the row with "Cancel code" on the owner's Family tab, the dialog, and forgetting both on sign out.
- Design, README brought in step.
- The automatic review on the pull request raised two points, both fixed: a phone that was offline
  when it first asked now asks again every minute until the server answers (test first), and the
  line is recomputed every minute so it counts down and goes when the invite ends.
- Code review found one important issue (a late answer restored a cancelled invite); fixed with a
  test first. Nothing else found.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Only the owner can ask about or withdraw the invitation; a live one answers with its end 72 hours after it was made; used, expired and withdrawn ones are not live; withdrawing leaves no working code and does not touch a used one | `supabase/tests/run.sh` on a local database (tests seen failing first) | as stated | all checks passed | INTEGRATED | PASS |
| The phone's rules: status kept when offline, cancel failure said, line rounded down, nothing after the end | `InviteStatusTest` (13 tests, seen failing first) | "ends in 2 days / 1 day / 23 hours / 1 hour / under an hour" | passed | ISOLATED | PASS |
| Who is announced, when, and the words | `JoinNoticesTest` (6 tests, seen failing first) | nobody the first time; a later joiner by name until OK; forgotten on sign out | passed | ISOLATED | PASS |
| The Family tab row | two new screenshot tests, references inspected | row with "Cancel code"; failure line under it | as expected | ISOLATED | PASS |
| An answer that arrives after a cancel or a sign-out does not bring the invite back (code review finding) | new `InviteStatusTest` case, seen failing first | the row stays gone | passed | ISOLATED | PASS |
| Mutation testing stays at the bar | `:app:pitestDebug` | test strength at least 90% | 90% (741 of 824 detected); four assertions added for gaps it showed: a non-owner is not the owner, a nappy without rash reads back, blank lines and empty fields are left out of an import | ISOLATED | PASS |
| The two calls against the real server: the owner hears no invite, then one ending 72 hours after it was made, withdraws it and hears none; the other parent is refused both and withdraws nothing | `theOwnerSeesWhenTheInviteEndsAndCanWithdrawIt` in the two-phone suite, hand-started run 50504089593 on commit 96ff6b9 | as the design says | the job passed; its log does not list single tests | DEPLOYED | PASS |
| The dialog and the row on a device | none | | not run | DEPLOYED | NOT_ASSESSED |
| The screen asks again each minute until heard, and the line follows the clock | none: screen wiring in `ui/AppRoot.kt`, read only | | not run | STATIC | NOT_ASSESSED |

## Outstanding / next steps

- The migration was applied to the hosted project on 2026-12-19 with the owner's agreement; the
  hosted record carries the time it was applied, not the file's number.
- A parent who joins while the owner is signed out is not announced: signing in again counts as
  seeing the family for the first time.
- The notice appears when the app is next opened, not as a phone notification.
- Removing a parent is still not built, so the notice cannot yet offer it.

## References

- `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md` ("Invite the other parent")

## Change log

- 2026-12-19: created.
- 2026-12-19: two review points fixed (ask again after being offline; the line follows the clock).
- 2026-12-20: migration applied to the hosted project; both calls tested on two phones.
