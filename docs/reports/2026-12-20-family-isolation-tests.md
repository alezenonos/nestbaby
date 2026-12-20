# Report: family isolation and sync parity tests

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting CI and review) |
| Related | branch `claude/project-thread-ygtje2` |

## Task

Alexandros asked for backups, disaster response and protection against unauthorised access, and
then for a guarantee that "no personal data are mixed up either on purpose or by accident". The
security plan (kept outside the repository) lists the gaps; he said "Go" to the first proposed
change: server tests that prove two families cannot reach each other's data, plus the parity
check between the sync filter and the access rules that the sync design asks for.

## Context

The access rules and their tests already existed (one family, plus outsiders, removed members and
signed-out users). Nothing checked two populated families against each other, and nothing checked
that the sync configuration, which the sync service applies with a role that bypasses the access
rules, gives each user the same rows the access rules do. That parity test was listed as
outstanding in the sync design.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to check parity | Parse the configuration with the sync service's own library (needs a Node dependency and lockfile); restate the filter in SQL (would not catch drift); run the configuration's own queries as text | Run the configuration's own query text, with the user id substituted, as the database owner, and compare with what each user reads through the access rules | Tests the file that is actually deployed, needs only `python3`, which CI runners and the release workflow already have | Agent |
| Format changes to the configuration | Best-effort parsing; strict | Strict: the script accepts only the file's current shape and stops on anything else | A new stream or condition cannot be silently skipped; whoever changes the shape must extend the check | Agent |
| Test databases | One shared database for all test files; one per file | One fresh database per test file | The new file's data would otherwise change the old file's counts; files stay independent | Agent |
| Claim labels | None; C2 only | `C2` on every cross-family check, `C1 C2` where an entry, memory or baby would be moved to another family | The release gate reads the labels as evidence for the assessment plan's critical claims | Agent |

## What was done

- `supabase/tests/family_isolation.test.sql`: families A (owner, parent, a removed parent) and B
  (owner), plus a user with no family. 40 labelled checks: each user sees only their own family in
  every synced table; the other family's users cannot log into, edit, delete, overwrite by reusing
  an id in an upsert, or move rows into the other family (entries, memories, baby), cannot add
  themselves as members, cannot create, inspect, withdraw, revoke or accept the other family's
  invitations; one family's code joins only that family; at the end every row is unchanged.
- `supabase/tests/sync_parity.py`: prints SQL that, for every user in the database, compares the
  rows the sync configuration selects with the rows the access rules show, for every synced table,
  and checks the configuration and the replication publication list the same tables.
- `supabase/tests/run.sh`: a fresh database per test file, and the parity check after each file.
- README test table and the C2 row of the assessment plan updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Two families cannot read or change each other's data on the server | `supabase/tests/run.sh` on local Postgres 16 | Every cross-family read returns nothing, every write is refused or changes nothing (sync design, Access) | 40 C2 checks ok | INTEGRATED | PASS |
| The existing schema tests still pass with one database per file | same | All pass | All pass | INTEGRATED | PASS |
| The sync filter gives each user exactly what the access rules allow | parity check in the same run | No difference (sync design, Testing) | No difference: 5 users over 52 rows, 4 users over 6 rows | INTEGRATED | PASS |
| The parity check catches drift | Removed `AND status = 'active'` from the configuration, ran again, restored | Fails | Failed, naming the removed parent's rows | INTEGRATED | PASS |
| The isolation checks catch a weakened rule | Temporary migrations that let everyone read entries, read memberships, or log entries in any family | Fails | Each failed with the matching check | INTEGRATED | PASS |
| Same on the hosted major version | CI "Backend schema tests" job, Postgres 17 | Pass | Not run yet | INTEGRATED | NOT_ASSESSED |
| The real sync service applies the configuration as the check assumes | — | — | The check runs the query text in Postgres, not in the sync service | DEPLOYED | NOT_ASSESSED |
| Live backend | — | — | Not checked; no change to the live project | DEPLOYED | NOT_ASSESSED |

A finding from the weakened-rule runs: replacing the entry edit rule with one that allows every
row did not make any check fail, because the read rule still hides other families' rows from an
edit, and a row moved to another family no longer passes it. The isolation holds through the read
rule; the edit rule on its own is not what the tests prove.

## Outstanding / next steps

- CI on Postgres 17, and Alexandros's review.
- From the security plan: emulator tests that signing out or being removed wipes the phone before
  another account syncs (C7), an import scoping test (C5), photo storage path rules, and a logging
  rule; backups and restore (C6) are separate.
