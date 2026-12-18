# Report: Sync proof, phone side (sign-in, local copy, two-phone test)

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (two-phone test must pass in CI) |
| Related | branch `claude/project-thread-izjtbr`; builds on the schema report `2026-12-18-sync-proof-schema.md` |

## Task

"Can we work on the authentication piece, [the backend] and the [sync service] aspects?" Goal:
step 1 of the build order, the sync proof: a parent signs in with email and password, the phone
keeps a local copy of the family's data, changes made offline upload when back online, and two
phones signed in to the same family see each other's changes. Proved by a test that runs two
phones against the real hosted services.

## Context

The backend schema, access rules, family and invitation functions, and the sync filter were done
in the previous task and are live. The hosted sync service was connected to the backend by
Alexandros during this task (database connection, sign-in tokens from the backend, sync filter
deployed); a replication slot owned by the sync role was confirmed active. The app had no network
code yet.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the backend settings live | committed in the repo; Gradle property or environment variable read at build time | Gradle property (`nestbaby.*` in `~/.gradle/gradle.properties`) or env var, baked into `BuildConfig` | No keys in commits (project rule); CI passes them from repository secrets | Agent, per standing rule |
| What happens to a change the server refuses | retry forever; drop silently; drop and report | Permanent refusals (data or constraint errors, permission denied) are dropped from the upload queue and reported on a flow; temporary ones (network, server) are retried | Matches the sync design ("temporary vs permanent failures"); a refused change must not block every later change | Agent, per approved design |
| Which error code to trust | the uploader's own stored code; the code on the exception | The code on the exception | The library's stored code is not reset between uploads, so a stale code could drop a change that should be retried | Agent |
| Signing out with unsent changes | sign out anyway; refuse; warn and let the parent choose | Warn with the count; sign out only when the parent accepts losing them | Sync design, "On the phone" | Agent, per approved design |
| Switching account on one phone | keep the old copy; clear it | Clear the local copy on sign-out and before connecting as a different person | One family's data must never show to another account | Agent |
| How the two-phone test gets accounts | create accounts in the test; two pre-made confirmed test accounts | Pre-made accounts, passed as secrets; A owns a test family, B joins it by invitation the first time | Sign-up needs email confirmation; test accounts never touch a real family | Agent; accounts created by Alexandros |
| Where the two-phone test runs | inside the normal integration job; its own job | Its own CI job, skipped with a warning when secrets are missing | Forks and fresh clones have no secrets; the rest of CI stays usable | Agent |
| How JSON columns upload | library default (sends the phone's text); convert JSON columns before upload | Convert: `SyncedTable.jsonColumns` marks them, `UploadValues` parses them, the uploader sends objects | Sent as text, the server stores a JSON string and its object check refuses every entry (found in automated review of PR 21) | Agent |
| PR and push | wait for review first; push when local checks pass | Push and open the PR when local checks pass | Only CI can test the secrets | Alexandros (decision card, 14:48) |

## What was done

- `app/src/main/kotlin/.../sync/`: `BackendConfig` (validated settings), `UploadFailure`
  (permanent vs temporary), `RejectedChanges` (flow of refused changes), `SyncLifecycle`
  (connect on sign-in, clear on sign-out or account switch), `SignOutGuard` (warn before losing
  unsent changes), `SyncedTables` (the tables and columns the phone keeps).
- `sync/backend/`: `Backend` (wires sign-in, the local database and the upload connector),
  `LocalSchema`, `ReportingUploader`. Thin wrappers over the libraries; covered by the two-phone
  test, excluded from unit coverage and mutation testing.
- `UploadValues` + `SyncedTable.jsonColumns`: JSON columns (entry details) upload as JSON objects;
  a test checks the list against the migrations' `jsonb` columns.
- Unit tests for each class above, including `SyncedTablesTest`, which reads the migrations and
  fails if the phone's table list drifts from the database's sync publication.
- `app/src/androidTest/.../sync/e2e/TwoPhoneSyncTest.kt`: entry logged offline on A reaches B and
  its delete follows; a delete wins over an offline edit; a refused entry is reported and undone on
  the phone; signing out clears the local copy.
- Build: pinned library versions, `BuildConfig` fields, default instrumentation filter that leaves
  the e2e package out of the ordinary integration job.
- CI: `sync-e2e` job. README: backend settings and the new test.

## Verification / evidence

- Local: the new unit tests pass (20 tests). Full `./gradlew ci` plus androidTest compilation:
  see the PR; local runs were slowed by download rate limits.
- Database side: replication slot for the sync role active (checked 14:42); two confirmed test
  accounts exist (checked 14:49).
- Two-phone test: runs only in CI (no hardware virtualisation in the agent container). Result to
  be recorded here once CI has run.

## Outstanding / next steps

- Record the CI result of the two-phone test.
- The accounts-and-family change (open PR) changes the family and invitation function signatures
  and adds a display name. Whichever merges second updates `TwoPhoneSyncTest` and `SyncedTables`.
- Risk: test-account passwords are passed as instrumentation arguments and could appear in the
  uploaded failure reports. They are test-only accounts in a test family; rotate them if a report
  is shared.
- No screens yet: sign-in and the sign-out warning have logic but no UI. That is step 2.

## References

- Sync design: `docs/superpowers/specs/2026-12-18-sync-design.md`
- Schema report: `docs/reports/2026-12-18-sync-proof-schema.md`

## Change log

- 2026-12-18: created.
