# Report: guest accounts, the server part

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (live backend changed; follow-up fix for the app's invite call awaiting review) |
| Related | PR 45 (merged), the follow-up pull request from branch `claude/project-thread-m1ab4b`; design `docs/superpowers/specs/2026-12-20-guest-accounts-design.md` |

## Task

Alexandros: "A family has parent A and parent B e.g. father, mother. Then you might want to invite
grandparents or day carer. These would be guest accounts with limited visibility." He then chose
that a guest logs and sees the whole log, said "a guest should not see who logged it unless it is
them", gave the list of relationships a guest can say they are, and approved the rest of the
proposal ("Sounds good"), which starts with the server part.

Goal as understood: the server knows a guest role with those limits, a limit of two parents, and
the two ways a membership ends, each proved by tests, without changing what phones in use do today.

## Context

A family had an owner and any number of parents; every member read and changed everything. The only
way a membership ended was by hand in the database. The sync filter gave every active member every
row of the family.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What a guest sees and does | Recent days only; the whole log; log only | Logs and sees the whole log; no memories, no settings, no inviting | His pick on a decision card | Human |
| Names | Guests see member names; guests see none but their own | None but their own | His comment on the design page | Human |
| Relationship | Free text; a list | A list: grandfather, grandmother, day carer, aunt, uncle, godfather, godmother | His comment | Human |
| Who picks the relationship | The guest when joining; the owner when inviting | The guest when joining, at the time of this part. Since changed by the human partner: the owner picks, see `2026-12-20-guest-invite-and-join.md` | Proposed as the default and offered to him | Agent, then human |
| How the app learns a code is a guest code | A separate "what is this code" call; a refusal that asks for the relationship | A guest code sent without a relationship is answered "relationship needed", unused and uncounted | No new call that tells a stranger about codes; the join screen needs no choice up front | Agent |
| Parents per family | Unlimited; two | Two, the owner included; guests unlimited | Accepted with the proposal | Agent, accepted by the human |
| Keeping names off a guest's phone | Hide in the app; do not send | Do not send: a guest reads only their own membership, in the access rules and in the sync filter. Entries carry an account id, never a name | The anti-goal is a name stored on the guest's phone | Agent |
| Guest and other people's entries | Any; own only | Change and delete own only | Accepted with the proposal | Agent, accepted by the human |
| Removal | Delete the membership; mark it removed | Mark removed | The member's entries keep their name for the parents, and the existing "removed sees nothing" rules already apply | Agent |
| Phones in use | New required arguments; optional ones | The role and the relationship are optional: without a role a code is a parent code, as before | The installed app keeps working before and after the change | Agent |
| Identifying the member to remove | Membership id; account id | Account id | Phones already hold it on every membership, and it reads the same as the other calls | Agent |

## What was done

- `docs/superpowers/specs/2026-12-20-guest-accounts-design.md`: the design, with the table of who
  can do what.
- `supabase/migrations/20261220140000_guest_accounts.sql`:
  - memberships accept the role `guest` and gain `relationship` (required for a guest, refused for
    anyone else); invitations record the role they give;
  - `is_family_parent`, and access rules rewritten with it: memories and edits of the baby's profile
    for parents only; a guest reads only their own membership and changes or deletes only entries
    they logged;
  - `create_invitation(target_family, invited_role default 'parent')`: refuses a parent code while
    the family has two parents;
  - `accept_invitation(code, display_name, relationship default null)`: gives the code's role;
  - `remove_member(member_user)` (owner only, never the owner) and `leave_family()` (anyone but the
    owner).
- `powersync/sync-config.yaml`: a guest's phone gets the family, the baby, the entries and the
  guest's own membership; memories and the other memberships go to parents only.
- `supabase/tests/guest_accounts.test.sql`: 62 checks on one family with an owner, a parent, two
  guests, a later parent and an outsider.
- `supabase/tests/sync_parity.py`: accepts more than one query per table (memberships now have two).
- Two existing tests changed because the rule changed: where they invited a third parent
  (`family_isolation.test.sql`, the member who is later removed, and its unused code;
  `sync_proof_schema.test.sql`, the code made to test the invite status) they now make a guest code.
  Nothing else in them changed.
- README and the accounts design's change log point at the new design.
- `app/.../sync/SyncedTables.kt`: the phone's copy of a membership gains the `relationship` column,
  as the test that compares the phone's tables with the migrations requires. No screen reads it yet.

## Verification / evidence

Expected values come from the design's table and rules, not from the code.

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The guest tests fail without the change | `supabase/tests/run.sh` before the migration existed | Fail | Failed at the first guest call (no such function) | INTEGRATED | PASS |
| A guest sees the log, the baby and themselves; no memories, no other member | `supabase/tests/run.sh` on local Postgres 16 | Counts 1 family, 1 member (themselves), 1 baby, 1 entry, 0 memories | As expected | INTEGRATED | PASS |
| A guest logs, and changes or deletes only their own entries, also when sent as an upsert | same | Own: changed. A parent's: nothing changes, upsert refused | As expected; the parent's entry, the baby and the memory are unchanged afterwards | INTEGRATED | PASS |
| A guest cannot write memories, edit the baby, invite, see or cancel an invite, or remove anyone | same | Each refused or changes nothing | As expected | INTEGRATED | PASS |
| A guest code makes a guest with the picked relationship, never a parent; a parent code makes a parent whatever is sent | same | Role from the code | As expected | INTEGRATED | PASS |
| A guest code without a relationship is answered, stays usable and counts no attempt | same | "relationship needed", then joins, 0 attempts | As expected | INTEGRATED | PASS |
| A third parent is refused; allowed again when a parent left | same | Refused, then allowed | As expected | INTEGRATED | PASS |
| The owner removes a member; only the owner; never themselves | same | Membership marked removed, entries stay, removed member sees nothing and writes nothing | As expected | INTEGRATED | PASS |
| Anyone but the owner can leave | same | Guest and parent leave and see nothing; owner and outsider refused | As expected | INTEGRATED | PASS |
| A phone that sends no role and no relationship works as before | same (two-argument and one-argument calls) | The other parent joins as a parent | As expected | INTEGRATED | PASS |
| A parent code made before the limit, still unused, cannot add a third parent | same; the check was added first and failed | "invitation is not valid", nobody joins | As expected | INTEGRATED | PASS |
| The earlier schema and isolation tests still pass | same | All pass | All pass (182 checks in the run) | INTEGRATED | PASS |
| The sync filter gives every user, guests included, exactly what the access rules allow | parity check in the same run | No difference | No difference: 6 users over 52 rows in the guest file, 5 over 56, 4 over 7 | INTEGRATED | PASS |
| The parity check notices a filter that ignores guests | Ran with the previous sync filter and the new rules, then restored | Fails | Failed, naming the guest's extra memberships and the memory | INTEGRATED | PASS |
| The guest checks notice a weakened rule | Seven temporary rules, one at a time, each giving every member what only parents should have | Fail | Six failed with the matching check; one did not, see below | INTEGRATED | PARTIAL |
| The sync filter is in a form the sync service accepts | The sync service's own parser (`validateSyncConfig`, package 0.45.5) | No errors or warnings | None. A first form (`role IN (...)`) was rejected and replaced | STATIC | PASS |
| App build and checks unaffected | `scripts/local-ci.sh` | Pass | See the pull request's table | ISOLATED | See PR |
| The real sync service delivers a membership that two of the filter's queries select | — | — | Not run; the parser accepts it, a real phone has not received it | DEPLOYED | NOT_ASSESSED |
| The migration is on the live backend | Read back from the live database after the human partner ran the file (2026-12-20 15:57 UTC) | The new constraints, the nine rewritten rules, the five functions, none callable signed out | All present; signed-out role cannot call any; the one family still has one owner and one parent | DEPLOYED | PASS |
| The sync filter is deployed | The human partner pasted and deployed it (16:06 UTC); the agent cannot read the sync service | — | His word; then the two-phone run below | DEPLOYED | PARTIAL |
| Two parents still share the log with the new filter | Two-phone tests, hand-started run 50648058357 on main after the deploy | Entries, edits, deletes and the feed timer reach the other phone | Those tests passed | DEPLOYED | PASS |
| A family with two parents is refused a parent code on the live backend | same run | Refused | Refused: the two invite tests, which asked for a parent code, failed with it | DEPLOYED | PASS (the tests themselves were out of date, see below) |
| A guest on the live backend and sync service | — | — | No guest exists; the app cannot invite one yet | DEPLOYED | NOT_ASSESSED |
| The app with a guest | — | — | No screens yet; the installed app does not know the role `guest` | — | NOT_ASSESSED |

The weakened rule that no check caught: letting every member delete memories. A guest cannot read
memories, and a delete only reaches rows the member can read, so the delete still removes nothing.
The same holds for changing a memory. The read rule is what the tests prove there; the parent-only
change and delete rules are kept as a second barrier.

A finding while testing: the first version of the membership rule compared the member with the
signed-in account through a wrapped call, which the database works out once per statement. The
isolation test that signs in as several users inside one statement then showed one user another's
membership. A real request has one user, so this was not reachable from a phone, but the rule now
makes the comparison per row.

The code review of the diff (the repository's review skill) raised two points. One was real and is
fixed test-first: only making a code checked the two-parent limit, so a parent code made before
this change and still unused could have added a third parent; accepting now checks it too. The
other asked whether a guest could add or delete a baby or change the family record: checked, no
client has those rights at all (the first migration grants read on the family and read and update
on the baby, nothing more).

GitHub's first run on the pull request failed one unit test, `SyncedTablesTest`: the phone's copy
of the membership table lacked the new column. That is the test doing its job; the column was
added and the test passes. The local run before the push had not caught it because the build tool
reused an earlier result for the unit tests: it does not know they read the migration files. That
gap in the local checks is older than this change and is not fixed here.

After the live change the two-phone run on main failed two tests. Both ask the owner of the test
family, which has two parents, for an invite code; the app's call sends no role, so it asks for a
parent code, which the server now refuses as designed. The agent had told the human partner that
nothing changes for the two parents; that was wrong in this one respect: the Invite button of a
family with two parents is refused until the app can ask for a guest code. The follow-up change
gives the app's invite call a guest option, turns the refusal into "This family already has two
parents." instead of a general error, and makes the two tests ask for a guest code after checking
the parent code is refused. The Family tab does not offer the guest invite yet: joining as a guest
needs its own screen, which is the next part.

## Outstanding / next steps

- Until the app can invite a guest, the owner of a family with two parents who taps Invite reads
  "This family already has two parents." and gets no code.
- Owed by the human: whether the guest or the owner picks the relationship.
- Owed by the human: whether "a guest never receives memories or another member's name" should
  become a critical instance in the assessment plan. Not added here: naming critical instances is
  the owner's call.
- The app parts: invite a guest and join as one; the guest's view and Remove; a three-phone test
  against the real backend (needs a third test account).
- The unit tests read the migration files, but the build does not count them as an input, so a
  local run can reuse a stale pass after a migration changes. Worth a small fix of its own.
- The owner cannot ask the server whether the live code is a parent or a guest code; decide in the
  app part whether the Family tab needs it.
- A family that already had three or more parents would keep them; the live backend's one family
  has two.

## References

- Design: `docs/superpowers/specs/2026-12-20-guest-accounts-design.md`.
- Earlier: `docs/reports/2026-12-20-family-isolation-tests.md` (the parity check),
  `docs/reports/2026-12-19-invite-status-and-join-notice.md`.

## Change log

- 2026-12-20: created.
- 2026-12-20: live backend changed and checked; the two-phone result and the follow-up fix.
