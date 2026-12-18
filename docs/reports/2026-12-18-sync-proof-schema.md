# Report: backend schema for the two-phone sync proof

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | branch `claude/project-thread-izjtbr`; design `docs/superpowers/specs/2026-12-18-sync-design.md` |

## Task

"The sync service is created. We need some tables in the backend first for the sync service to
connect to it." Goal: the backend's first schema, so the sync service can connect and the
two-phone proof described in the sync design can start.

## Context

The sync design (PR 6) fixes the data model, the access rules and the write path. The hosted
backend project and the sync service instance were created by the human partner on 2026-12-18
in EU regions; the backend database was empty. The sync service needs tables, a read-only
replication role and a publication before it can connect.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|---|---|---|---|---|
| Scope of the first migration | Only `entry` for the proof; the whole data model | The whole data model from the sync design | Six small tables; changing keys later costs more than writing them now | Agent |
| How a family is created and joined | Rows written through the sync upload path; server functions | Server functions: `create_family`, `create_invitation`, `revoke_invitation`, `accept_invitation` | They need checks a row rule cannot express (single-use codes, one family per account) and only happen online, at setup | Agent |
| `family_member` key | Composite key; its own `id` | Its own `id`, plus a unique (family, user) pair | The sync service needs a single-column id on every synced row | Agent |
| Invitations on phones | Synced; server only | Server only, left out of the publication | Phones never need the code hashes | Agent |
| Server-set fields | Trust the phone; set on the server | A trigger sets `created_at` and `updated_at`, sets `author_id` to the sender on insert and keeps it on edits | Principle 6 and attribution: the phone cannot rewrite history; edits sent as whole-row upserts still work | Agent |
| Soft deletes (`deleted_at`) | Add now; add when undo-delete is designed | Not now | Proposed by the backups work but not yet approved; adding a column later is a small migration | Agent |
| A row pointing at another family's child | Allowed; blocked | Blocked by a foreign key on (child, family) | Keeps every row inside one family without extra rules | Agent |
| Per-type checks on `details` | Full per-type schema now; later | Now: type in the first-release list and `details` is an object. Per-type fields come with each tracker | The trackers' fields are not designed yet | Agent |
| Replication role password | In the migration; set by hand | Set by hand in the hosted project | Secrets never go in the repository | Coordinator rule, agent |
| Server rejections | Drop and wait for the next download; undo explicitly | Undo on the phone, telling temporary and permanent failures apart (sync design, writing step 5) | Open item from the sync design review | Human partner (via review), agent wrote it |

## What was done

- `supabase/migrations/20261218094035_sync_proof_schema.sql`: the six tables, row-level access
  rules, the server-set-fields trigger, the four family functions, the replication role (no
  password) and the publication of the five synced tables.
- `supabase/migrations/20261218094331_deletes_win.sql`: each delete leaves a server-only marker,
  and an insert of a marked id is dropped, so a late edit sent as an upsert cannot bring a
  deleted entry or memory back (found by an automated PR review).
- `powersync/sync-config.yaml`: one stream every phone subscribes to automatically, with every
  row of the families the user is an active member of. Same condition as the access rules.
- `supabase/tests/`: `run.sh` builds a throwaway database, applies a stand-in for the hosted
  backend's built-ins (`hosted_shim.sql`), the migrations and the tests. The test file holds 44
  checks.
- CI: a new `database` job runs the tests on a Postgres 17 container.
- Sync design: writing step 5 now says how a rejected change is undone.
- README: the new command and folders.

## Verification / evidence

- Tests written first; with no migration the run failed. With the migration, all 40 checks pass
  on a local Postgres 16 (`supabase/tests/run.sh`).
- Mutation check: removing the "log entries as themselves" condition made the run fail at "a
  parent cannot log an entry in another person's name" (before the trigger took over setting the
  author on insert).
- A code review of the diff found three problems, all fixed with tests or checks: the other
  parent's edit failed when sent as an upsert, the migration failed if the publication had been
  made by hand, and the test script could drop a real replication role.
- The migration applies cleanly over a hand-made replication role and an empty publication, and
  sets the publication to the five tables.
- The sync config passes the sync service's own parser (`validateSyncConfig`, package version
  0.45.5) with no errors or warnings.
- The first migration was applied to the hosted project on 2026-12-18 with the human partner's
  approval; checked there: the publication holds the five tables, the replication role has
  replication and row-level bypass, row-level security is on everywhere, logical replication is
  on. The file was renamed to the version the hosted project recorded.
- The deletes-win migration: tests failed first (a delete followed by an upsert brought the entry
  back; deleting a whole family then failed on the marker), then passed. Applied to the hosted
  project with the human partner's approval and renamed to its recorded version.
- Not yet verified: the CI job, and the sync service connecting.

## Outstanding / next steps

- Human partner: approve applying the migration to the hosted project, set the replication role's
  password there, connect the sync service and paste the sync config.
- The phone side of the proof: sign-in on two emulators, the on-device database, the upload
  queue with the temporary and permanent failure handling, and the end-to-end check.
- A server function for removing a member and for account deletion (sync design).
- Rate limiting of invitation attempts. Codes are 10 characters from a 31-letter alphabet and
  expire after 72 hours.
- A parity test between the access rules and the sync config (sync design, Testing).

## References

- `docs/superpowers/specs/2026-12-18-sync-design.md`
- `docs/superpowers/specs/2026-12-18-product-scope.md`

## Change log

- 2026-12-18: created.
