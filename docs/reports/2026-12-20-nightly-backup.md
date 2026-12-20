# Report: nightly encrypted backup

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and the storage setup) |
| Related | PR 62, branch `claude/project-thread-ygtje2` |

## Task

Alexandros asked for backups and disaster response so that no family loses data. On the free plan
the backend takes no automatic backups; he decided (2026-12-19) to stay on it with our own nightly
encrypted copy and a restore test. On 2026-12-20 he said "Go" to building that copy.

## Context

Nothing copied the backend database before this change. The assessment plan's C6 ("family data
can be restored after loss of the hosted backend") was NOT_ASSESSED.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Who can read a copy | Symmetric key in CI; public-key encryption | Public-key encryption: CI holds only the public key, the owner keeps the private key offline | A leaked CI secret or storage key cannot read any copy | Agent |
| How a copy is trusted | Trust the dump; check it opens; restore it and compare | Restore every copy into a throwaway database and compare every table's row count with counts taken in the same snapshot as the dump | Proves each night's copy restores, which is the backup plan's "restore test", without the private key | Agent |
| Consistent counts while parents log | Count before and after; one snapshot | Export a snapshot from a held-open session and use it for both the counts and the dump | Night feeds mean writes during the backup; a single snapshot makes the comparison exact | Agent |
| Scope | Whole database; `public` and `auth` | `public` (family data) and `auth` (accounts) | Everything needed to bring families back; hosted internals are rebuilt by a new project | Agent |
| Storage | Several EU object stores; GitHub artifacts | Any S3-compatible EU bucket with a 30-day delete lock; the provider, chosen 2026-12-20, is recorded outside the repository | Keeps data in the EU, and the workflow stays independent of the provider | Owner |
| How a recovery gets access rules and roles | Restore them from the dump; take them from the migrations | Migrations for schema, rules, grants and roles; the backup for data only (review finding on PR 62) | A dump cannot hold roles, and grants restored into a new project would sit on top of its client defaults; the migrations are the reviewed source of truth | Agent |
| Database credentials | Dedicated read-only role; the main database user | The connection string he provides, as the provider's own dump guidance uses | A dedicated role needs a migration on the live project and grants on `auth` that cannot be tested here; noted as a follow-up | Agent |

## What was done

- `supabase/backup/backup.sh`: snapshot, counts, dump, test restore, encryption; writes nothing
  unless every step passed, deletes the plain dump on exit, and prints only table names and counts.
- `supabase/backup/test.sh`: builds a source database from the migrations with made-up family data
  and checks a good run, decryption and a full restore, and three runs that must fail.
- `supabase/backup/install-tools.sh`: Postgres 17 client tools and age on CI runners.
- `.github/workflows/backup.yml`: nightly at 00:30 UTC and by hand; uploads under `daily/`, and
  under `monthly/` on the 1st; a failed scheduled run opens or comments on a `backup-failed` issue.
- CI's schema tests job and `scripts/local-ci.sh` also run the backup tests.
- `docs/runbooks/restore-from-backup.md`, README and the C6 row of the assessment plan.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A backup of a healthy database succeeds and leaves one encrypted file | `supabase/backup/test.sh` on local Postgres 16 | One `.dump.age`, no plain copy | As expected | INTEGRATED | PASS |
| The file does not show family data | same (searches the file for the baby's name) | Not found | Not found | INTEGRATED | PASS |
| The private key restores every row | same | Row counts equal the source for accounts, families, members, babies, entries | Equal | INTEGRATED | PASS |
| No key, no database, or a short restore fails and writes nothing | same | Each run fails; a short restore names the table | As expected | INTEGRATED | PASS |
| Output never shows family data | same (searches all run logs) | Not found | Not found | INTEGRATED | PASS |
| The runbook's recovery path brings back data, times, authors, access rules, revoked grants and the sync role | same: migrations into a fresh database, then a data-only restore with triggers off | Counts, server-set times and authors equal the source; grants and role as the migrations define | As expected; without triggers off the restore fails | INTEGRATED | PASS |
| The recovery path works on a new hosted project (its own accounts schema, and whether the main user may turn triggers off) | — | — | Not tried; needs a scratch hosted project | DEPLOYED | NOT_ASSESSED |
| Same on Postgres 17 in CI | CI schema tests job on PR 62, commit afdfb6a | Pass | Passed | INTEGRATED | PASS |
| The workflow backs up the live database and uploads | First hand-started run | A file under `daily/` | Needs his storage and secrets | DEPLOYED | BLOCKED |
| Upload is refused deletes for 30 days | Bucket lock rule | Delete refused | Configured by him in the storage provider | DEPLOYED | NOT_ASSESSED |
| Restore drill | Runbook, every three months | Counts match | Not done | DEPLOYED | NOT_ASSESSED |

The short-restore case is simulated with `NESTBABY_BACKUP_TEST_DROP_ROWS`, which only the test sets;
it deletes rows from the throwaway restore, never from the source.

## Outstanding / next steps

- Alexandros: create the bucket with the EU-only setting, lock and lifecycle
  rules, make the key pair, add the six secrets, run the workflow once (runbook, Setup).
- A dedicated read-only database role for the backup instead of the main user.
- Photo files are not covered; they need their own copy when photos arrive.
- Whether a nightly connection keeps the free backend from pausing is not known; do not rely on it.
