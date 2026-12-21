# Guest accounts

| | |
|---|---|
| Created | 2026-12-20 |
| Status | Approved by the human partner on 2026-12-20 |
| Builds on | `2026-12-18-accounts-and-family-design.md` (families, invite codes), `2026-12-18-sync-design.md` (what each phone downloads) |

## Intent

A family has two parents. Other people look after the baby too: grandparents, a day carer, an aunt.
They should be able to log a feed or a nappy and see the day so far, without getting the family's
memories or its settings. This design adds a third kind of member, the guest, and the two ways a
membership ends: the owner removes someone, or someone leaves.

## Goals

- The owner invites a guest with a code, as they invite the other parent.
- A guest logs entries and sees the whole log of feeds, nappies and health.
- A guest sees no memories, changes no family settings and invites nobody.
- A guest sees no name but their own: not on entries, not on the Family tab.
- A guest says who they are from a short list, and the parents see it ("Maria · Grandmother").
- The owner removes a guest or the other parent; anyone but the owner can leave.
- A family has at most two parents; guests are not limited.

## Non-goals

- Access that ends by itself after some days. A guest stays until removed.
- Showing a guest only recent days. Decided by the human partner: the whole log.
- A guest editing the baby's profile, importing or exporting.
- Handing the family over to another owner.
- Photos on entries (a later step); when they come, guests do not get them.

## Anti-goals

- A guest code that can make a parent, or a parent code that can make a guest.
- Another member's name stored on a guest's phone, even if the screen would hide it.
- A removed member who keeps reading once their phone is online again, or writes anything but an
  entry of their own from the time they were a member.

## Who can do what

| | Owner | Parent | Guest |
|---|---|---|---|
| See the log (feeds, nappies, health) | yes | yes | yes |
| Add an entry | yes | yes | yes |
| Change or delete an entry | any | any | their own only |
| See who logged an entry | yes | yes | only "you" on their own |
| See, write, change memories | yes | yes | no |
| See the baby's profile | yes | yes | yes |
| Edit the baby's profile | yes | yes | no |
| See the members | all | all | themselves only |
| Invite, see or cancel the invite | yes | no | no |
| Remove a member | yes | no | no |
| Leave the family | no | yes | yes |

## Rules

- **Role is fixed when the code is made.** The owner makes either a parent code or a guest code. One
  code works at a time, whatever its kind; making a new one withdraws the old one.
- **Two parents.** The owner counts as one. While the family has two, a parent code is refused; a
  guest code is not, and a parent code made earlier stops working. When a parent leaves or is
  removed, a parent code can be made again.
- **Relationship.** A guest is one of: grandfather, grandmother, day carer, aunt, uncle,
  godfather, godmother. The owner says which when inviting, and the code carries it: the guest is
  not asked and cannot change it. The owner can instead choose "Let them choose"; the guest then
  picks when they join. Such a code sent without a relationship is answered "relationship needed":
  the code is not used up and the try does not count as a wrong attempt, so the app can then ask
  and send it again. Parents have no relationship label.
- **Names.** Entries carry the account id of who logged them, never a name. Names live on the
  membership, and a guest's phone receives only the guest's own membership, so there is no name on
  it to show.
- **Removing.** The owner removes any member but themselves. The membership is kept and marked
  removed, so the member's entries stay, with their name, for the parents.
- **Leaving.** Any member but the owner leaves by themselves, with the same result.
- **After removal.** The server refuses the removed member's reads and writes at once, with one
  exception so that what they logged stays: an entry of their own that happened while they
  were a member, which their phone had not sent yet, is still accepted. The membership records
  when it ended. They cannot change or delete anything, and a memory is not accepted. Their phone
  stops receiving the family's data the next time it is online; a phone that stays offline keeps the
  copy it already has until then.
- **Coming back.** A removed member can join again with a new code and takes the role of that code.

## Server

- Memberships gain the role `guest` and a relationship, which a guest must have and nobody else may.
- Invitations record the role they give and, for a guest, the relationship when the owner said it.
- Making an invitation takes the role (parent when not given, so phones in use keep working) and
  an optional relationship for a guest, refused when it is not on the list.
- Accepting an invitation takes an optional relationship (same reason) and gives the invitation's
  role. The invitation's relationship wins over what the guest sends.
- Two new calls: remove a member (owner only) and leave the family.
- Access rules: memories and the baby's profile edits are for parents; a guest reads only their own
  membership, and changes or deletes only entries they logged.
- The sync filter follows the access rules exactly: a guest's phone gets the family, the baby, the
  entries and the guest's own membership. The existing check that compares the filter with the
  access rules for every user covers guests.

Refusals the app must explain: "the family already has two parents", "only the family owner can
remove a member", "the owner cannot be removed", "the owner cannot leave the family".

## App (later parts)

1. Family tab: guests have their own group with "Invite a guest", which first asks the owner who
   the guest is (the list, or "Let them choose"); after the second parent joined, "Invite the other
   parent" goes. Joining with a guest code asks who you are only when the code does not say. The
   owner's notice reads "Maria (grandmother) joined as a guest".
2. The guest's view: no Memories tab and no memory to add, other people's entries read "Family",
   edit and delete only on their own entries, a feed someone else is timing can be watched but not
   stopped, "Leave this family" (for a parent too). The owner's Family tab lists "Maria ·
   Grandmother" with Remove, on a parent as well. Both ask first and say what stays.
3. A three-phone test against the real backend (owner, other parent, guest; a third test account
   that is in no family between runs): the guest joins with a code that says who they are, has the
   log but no memory and no member but themselves, reads "Family" on others' entries, and logs
   under their own name; removing the guest empties their phone and keeps what they logged; an
   entry the guest's phone had not sent arrives after the removal.

## Open

- The owner cannot yet tell from the server whether the live code is a parent or a guest code; the
  app part decides if it needs to.

## Decisions

- 2026-12-20, human partner: guests exist ("grandparents or day carer ... guest accounts with
  limited visibility"); a guest logs and sees the whole log; a guest sees no name but their own; the
  relationship list.
- 2026-12-20, human partner: the owner picks the relationship when inviting ("I would rather give
  the control to the parents and empower them"), with a general invite where the guest chooses as
  the other option.
- 2026-12-20, agent, accepted by the human partner: two parents at most, no automatic expiry, own
  entries only, remove and leave, the role fixed by the code.
