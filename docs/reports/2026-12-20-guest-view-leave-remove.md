# Report: guest accounts, the guest's view, leaving and removing

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-m1ab4b`; design `docs/superpowers/specs/2026-12-20-guest-accounts-design.md`; earlier parts `2026-12-20-guest-accounts-server.md`, `2026-12-20-guest-invite-and-join.md` |

## Task

Part 3 of guest accounts, started on Alexandros's "Start": what a guest sees in the app, "Leave
this family", and Remove on the owner's Family tab. His earlier words set the limits: a guest logs
and sees the whole log, and "a guest should not see who logged it unless it is them".

## Context

The server already limits a guest (no memories, no other member's name, only their own entries to
change) and has the calls to remove a member and to leave. The app showed a guest the same screens
as a parent: an empty Memories tab, "Someone" on other people's entries, and Edit and Delete
buttons the server would refuse.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What a guest reads on other people's entries | Nothing; "Someone"; "Family" | "Family" | "Someone" already means a member who has gone; an empty author line reads as a fault | Agent |
| Someone else's entry opened by a guest | Hide it; show Edit and let the server refuse; read only | Read only, with a line saying why | A refusal after typing a change wastes the guest's effort | Agent |
| A feed a parent is timing, on a guest's phone | Let the guest stop it; watch only | Watch only; the guest's own timer starts a new feed | The server refuses a guest's change to it, and a half-done switch would leave two feeds running | Agent |
| Who gets Remove and Leave | Guests only; everyone but the owner | Everyone but the owner: Remove on a parent too, Leave for a parent too | The server allows both, and it closes the "no way to remove a parent" gap from the sign-in review | Agent, from the accepted design |
| Asking first | Act at once; ask | Ask, saying what stays | It takes a new invite to undo | Agent |
| A guest whose phone is on the Memories tab | Leave it; show Today | Show Today | Code review: the tab is gone from the bar, so the screen must not stay | Agent |
| A guest's Today | Keep the Memories card at zero; leave it out | Left out | A guest gets no memories | Agent |
| Leaving with changes still to upload | Leave anyway; warn and offer to lose them; wait | Wait: the leave is not sent and the screen says how many changes are waiting | Automated review: the server refuses a change from someone who has left, so "what you logged stays" would not hold | Agent |

## What was done

- Logic: `FamilyView.isGuest`, "Family" for names a guest's phone does not hold,
  `Entry.changeableBy`, `FeedTimer` working over the member's own feeds for a guest,
  `MemberChanges` (remove, leave, the message when one fails), the two questions.
- Adapter: the remove and leave calls.
- Screens: no Memories tab, memory choice or Memories card for a guest; a read-only Entry screen;
  a feed card a guest cannot open or stop; the Family tab's Remove, "Leave this family" and their
  questions; no parents group or import row for a guest.
- Design, README and this report.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A guest's phone names nobody else | `./gradlew :app:testDebugUnitTest` (family view) | "Family" for another member, own name kept | As expected; failed to compile first | ISOLATED | PASS |
| A guest changes only what they logged | Same (entry) | Own yes, others no; a parent anything | As expected | ISOLATED | PASS |
| A guest's timer leaves another's feed running | Same (feed timer) | Starts its own, the other still runs | As expected | ISOLATED | PASS |
| Remove and leave ask the server and report a failure | Same (member changes) | One call each; offline and refused messages; one request at a time | As expected | ISOLATED | PASS |
| A leave waits for this phone's uploads | Same (member changes), written first and failed first | No call with 1 or 3 waiting, the count in the message; the call once none wait | As expected | ISOLATED | PASS |
| The guest's and owner's screens look as designed | Screenshot tests, references committed | No Memories choice; read-only entry; Remove; Leave | Recorded and looked at | ISOLATED | PASS |
| Full local suite | `scripts/local-ci.sh` | All suites pass | See the table on the pull request | ISOLATED | See the pull request |
| The server refuses what the app hides | Schema tests from part 1 | Guest update, delete, memory read refused | Pass (unchanged) | ISOLATED | PASS |
| Remove and leave against the live backend | Not run: it would end a real test membership, and joining again needs a new code | | | DEPLOYED | NOT_ASSESSED |
| A guest's screens on a device, with the bottom bar and the confirm dialogs | Not run | | | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- The confirm dialogs and the three-tab bottom bar have no screenshot: they need state or the whole
  app around them. The emulator tests do not cover a guest.
- A member the owner removes can still lose what their own phone had not uploaded: the owner's
  phone cannot see another phone's queue. The same holds for an entry logged in the moment between
  the check and the leave.
- A removed member's phone goes back to "Create your baby's profile or join" with no word on why.
- After a member is removed and later joins again, the owner's phone has seen them before, so it
  shows no "joined" notice the second time.
- A removed guest's phone that stays offline keeps the copy it had (design, "one honest limit").
- Part 4: a three-phone test on the live backend, which needs a third test account.
