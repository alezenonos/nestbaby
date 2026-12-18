# Report: accounts and family, design and server side

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete for the server side; the migration is not applied to the hosted project, and the app side is not started |
| Related | Branch `claude/project-thread-m1ab4b`; spec `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md`; migration `supabase/migrations/20261218142500_accounts_and_family.sql` |

## Task

After approving the app blueprint, the human asked to plan step 2 (accounts and family) and then to
"work on the authentication piece" and the backend and sync aspects. Goal as understood: design the
step, and build the part of it that does not depend on the phone side of the sync proof.

## Context

The sync-proof schema already had families, memberships, invitations and the functions to create a
family and to create, withdraw and accept an invitation. A membership held no name, although the
timeline shows who logged each entry. The phone side of the sync proof (sign-in, on-device
database, upload queue) is being built separately and comes before any screen of this step.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Email confirmation | Confirm later; confirm first by link; confirm first by a 6-digit code | Confirm first by a 6-digit code | The human first chose confirm-later. Checking the sign-in service showed that whoever owns the mailbox can always get into an account by email (the confirmation itself signs them in, and so does a password reset), so a mistyped address would hand the account over, and it cannot be prevented without writing our own sign-in. A code typed into the app keeps the parent in the app | Human, on the agent's recommendation |
| Password reset | Link; code typed into the app | Code | Same flow as confirmation, no browser round trip | Agent |
| Where a parent's name lives | Sign-in profile data; a column on the membership | A `display_name` column on the membership | It syncs to the other parent with the rest of the family's data and follows the same access rules | Agent |
| How a name is changed | Direct update with a column rule; a function | `set_display_name` | Memberships have no direct write access today; a function keeps it that way | Agent |
| Active invite codes | Many; one | One: creating a code withdraws earlier unused ones | Matches the Family screen ("is a code active") | Agent |
| Wrong invitation attempts | Raise an error; answer with a refusal | `accept_invitation` returns `(family_id, refusal)` | An error rolls the transaction back, which would also undo the record of the attempt | Agent |
| Attempt limit | Left to the builder by the design | 5 wrong attempts per account per hour | 31^10 possible codes; five an hour makes guessing pointless and still forgives typing mistakes | Agent |
| A written implementation plan | Plan document; build directly | Built directly, test first | One migration and one test file; the design names every change | Agent |

## What was done

- Design: `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md`.
- Migration `20261218142500_accounts_and_family.sql`:
  - `family_member.display_name` (1 to 50 characters; existing rows get `Parent`).
  - `create_family(child_id, child_name, birth_date, display_name)` replaces the three-argument
    version.
  - `accept_invitation(code, display_name)` replaces the one-argument version and returns
    `(family_id, refusal)`; `refusal` is null, `invitation is not valid` or `too many attempts`.
    Not being signed in, already being in a family and a bad display name are still raised.
  - `set_display_name(display_name)`.
  - `create_invitation` withdraws the family's earlier unused codes.
  - `invitation_attempt`, a server-only table.
- Tests in `supabase/tests/sync_proof_schema.test.sql` extended and updated for the new signatures.
- The sync configuration needs no change: it already sends every column of `family_member`.

## Verification / evidence

- Tests were written first and failed with "No function matches the given name and argument types"
  before the migration existed.
- `supabase/tests/run.sh` on a local Postgres 16: all checks pass (the hosted project and CI use
  Postgres 17; CI on the pull request is the check on 17).
- Not verified: anything on the hosted project. The migration has not been applied there.
- Not run: `./gradlew ci`; no app code changed.

## Outstanding / next steps

- **Human partner:** approve applying the migration to the hosted project. Because it replaces two
  functions, anything already calling the old signatures must change with it; the sync-proof thread
  has been told.
- **Human partner, sign-in service settings** (not code in this repository): require a confirmed
  email; make the confirmation and password-reset emails carry a 6-digit code instead of a link;
  minimum password length 8. Before any family beyond the first: a proper email sender, because
  the built-in one is for testing and limits emails per hour.
- App side of this step: the screens, form rules and messages in the design. Waits for the phone
  side of the sync proof.
- Removing a member and deleting an account (blueprint step 8) are still not built.
- `invitation_attempt` rows are never cleaned up; they are small, and account deletion removes
  them. A periodic clean-up can come with step 8.

## References

- `docs/superpowers/specs/2026-12-18-app-blueprint.md`
- `docs/reports/2026-12-18-sync-proof-schema.md`

## Change log

- 2026-12-18: created.
