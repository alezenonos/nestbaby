# Report: guest accounts, inviting a guest and joining as one

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review; the server change is not on the live backend) |
| Related | Branch `claude/project-thread-m1ab4b`; design `docs/superpowers/specs/2026-12-20-guest-accounts-design.md`; server part `docs/reports/2026-12-20-guest-accounts-server.md` |

## Task

Part 2 of guest accounts: the app invites a guest, a guest joins, and the owner is told. On who
says what the guest is to the baby, Alexandros: "Both options could be possible. Either the parent
decide and the invite is specific. Or a guest is invited (general) and the guest chooses? I would
rather give the control to the parents and empower them".

Goal as understood: the owner picks who the guest is when inviting and the code carries it; "Let
them choose" makes a general code and the guest picks when joining.

## Context

The server already had the guest role, with the relationship sent by the guest when joining. The
app could only invite the other parent, and its Family tab listed every member under "Parents".

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Who says the relationship | The guest; the owner; both | The owner when inviting, with "Let them choose" for a general invite | His words above | Human |
| Can a guest change what the owner picked | Yes; no | No: the code's relationship wins over what the guest sends | "Give the control to the parents" | Agent, reading his words |
| Where the relationship travels | In the share text only; on the invitation | On the invitation, on the server | The share text can be edited; the server cannot be talked round | Agent |
| A relationship outside the list when inviting | Store it; refuse | Refuse | Same list as for joining | Agent |
| Family tab layout | One list; parents and guests apart | A "Guests" group with "Invite a guest"; "Invite the other parent" only while the family has one parent | With two parents a parent code is refused anyway | Agent |
| Where the working code shows | Under parents or guests by a guess; in its own group | Its own "Invite code" group | Code review: the server does not say whom the code is for, so placing it by a guess could pass a guest code off as the parent's | Agent |
| Notice wording when a parent and a guest join together | Two notices; one | One, with the parent wording and the guest named with their relationship | Rare; one notice to read | Agent |
| Older servers | Always send the relationship; only when picked | Only when picked | Inviting a parent or a general guest keeps working before the server change is live | Agent |

## What was done

- Server: migration `20261220180000_invitation_relationship.sql`. Invitations gain a relationship
  (list-checked, guest codes only). Making an invitation takes it as a third, optional value.
  Accepting uses the invitation's relationship when it has one and ignores the caller's.
- App logic (`family/`): `Relationship`, the steps `InviteGuest` and `WhoAreYou`, the guest fields of
  `Invite`, `inviteGuestAs`, `joinAs`, the result `NEEDS_RELATIONSHIP`, `canInviteParent`, a guest's
  member line, the guest notice, the guest share text.
- App screens (`ui/`): the guest pick screen, the who-are-you screen, guest wording on the invite
  screen, the "Guests" group on the Family tab.
- Adapter: the invite call sends the relationship when picked; the join call sends the guest's pick;
  the member query reads the relationship.
- Design, README and this report.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The owner's pick is stored and the guest is not asked | `supabase/tests/run.sh`, guest accounts file | Joins as grandmother with no relationship sent | As expected | ISOLATED | PASS |
| The guest cannot change the owner's pick | Same | Code made as aunt, accepted as godmother, member is aunt | As expected | ISOLATED | PASS |
| A relationship outside the list is refused when inviting | Same | Refused | As expected; failed first with "function does not exist" | ISOLATED | PASS |
| A parent invitation cannot carry a relationship | Same | Refused by the table | As expected | ISOLATED | PASS |
| Earlier schema checks still hold | Same, all files | All pass, sync filter matches access rules | 187 checks pass | ISOLATED | PASS |
| App logic: guest invite, pick, join, notice, lines | `./gradlew :app:testDebugUnitTest` | The wording and steps of the design | Pass; failed to compile before the code existed | ISOLATED | PASS |
| New screens look as designed | Screenshot tests, references committed | Pick list with "Let them choose"; guest group | Recorded and looked at | ISOLATED | PASS |
| Full local suite | `scripts/local-ci.sh` | All suites pass | See the table on the pull request | ISOLATED | See the pull request |
| The server change on the live backend | Not applied | | | DEPLOYED | NOT_ASSESSED |
| A guest invited and joining on real phones | Needs the live change and a third account | | | DEPLOYED | NOT_ASSESSED |
| The new screens on a device, with a screen reader | Not run | | | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Apply the migration to the live backend (the human partner decides when). Until then, inviting a
  guest with a picked relationship fails with "Something went wrong"; a parent invite and "Let them
  choose" work.
- A guest who joins today sees the app as a parent would, with less data: the Memories tab still
  shows its sample memories and other people's entries carry "Someone". The guest's own view, "Leave
  this family" and the owner's Remove are part 3.
- The Family tab cannot say whether the live code is a parent's or a guest's, or for whom; the
  server does not tell the owner.
- A three-phone test (part 4) needs a third test account.
- Open from the server part: whether "a guest never receives memories or another member's name"
  becomes a critical instance in the assessment plan.
