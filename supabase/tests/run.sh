#!/usr/bin/env bash
# Runs the database tests, each test file on its own throwaway database in a local Postgres,
# then checks on that same database that the sync filter hands each user exactly the rows the
# access rules let them read (sync_parity.py).
# Usage: supabase/tests/run.sh   (PG* environment variables select the server; the
# connecting user must be able to create databases and roles; needs python3)
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
db=""

# Roles belong to the whole server. The sync role is dropped afterwards only if this run
# created it, so a real one on the server is left alone.
role_existed="$(psql --no-psqlrc -tA -d postgres \
  -c "select count(*) from pg_roles where rolname = 'powersync_role'")"
cleanup() {
  if [ -n "$db" ]; then
    dropdb --if-exists "$db"
  fi
  if [ "$role_existed" = "0" ]; then
    psql --no-psqlrc --quiet -d postgres -c 'drop role if exists powersync_role' >/dev/null
  fi
}
trap cleanup EXIT

run() { psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$1"; }

for test in "$here"/*.test.sql; do
  # A fresh database per file, so one file's data cannot make another's checks pass or fail.
  db="nestbaby_test_$$_$(basename "$test" .test.sql)"
  createdb "$db"
  run "$here/hosted_shim.sql"
  for migration in "$here"/../migrations/*.sql; do
    run "$migration"
  done
  run "$test"
  python3 "$here/sync_parity.py" "$here/../../powersync/sync-config.yaml" \
    | psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db"
  dropdb "$db"
  db=""
done
