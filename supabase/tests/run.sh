#!/usr/bin/env bash
# Runs the database tests on a throwaway database in a local Postgres.
# Usage: supabase/tests/run.sh   (PG* environment variables select the server; the
# connecting user must be able to create databases and roles)
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
db="nestbaby_test_$$"

createdb "$db"
# Roles belong to the whole server. The sync role is dropped afterwards only if this run
# created it, so a real one on the server is left alone.
role_existed="$(psql --no-psqlrc -tA -d postgres \
  -c "select count(*) from pg_roles where rolname = 'powersync_role'")"
cleanup() {
  dropdb --if-exists "$db"
  if [ "$role_existed" = "0" ]; then
    psql --no-psqlrc --quiet -d postgres -c 'drop role if exists powersync_role' >/dev/null
  fi
}
trap cleanup EXIT

run() { psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$1"; }

run "$here/hosted_shim.sql"
for migration in "$here"/../migrations/*.sql; do
  run "$migration"
done
for test in "$here"/*.test.sql; do
  run "$test"
done
