#!/usr/bin/env bash
# The restore drill: proves a real backup copy can be brought back, on the owner's own computer.
#
#   SOURCE_ROWS='auth.users=3 public.child=1 ...' SOURCE_PHOTO_KEYS=1 \
#     supabase/backup/drill.sh nestbaby-<time>.dump.age KEY_FILE nestbaby-<time>.photo-keys.age
#
# SOURCE_ROWS and SOURCE_PHOTO_KEYS are the "source rows: ..." and "photo keys: N" lines from that
# night's backup run log, without their labels.
# Needs a local Postgres of the backend's major version or newer (PG* variables select it; the user
# must be able to create databases and roles), age 1.3 or newer, and the repository at the copy's date.
#
# Builds a throwaway database from the migrations, as a real recovery does (runbook, Restoring step 4),
# decrypts the copy and loads its data, then checks that the tables and their row counts are exactly
# those in SOURCE_ROWS and that every photo key comes back. A plain Postgres has no hosted accounts
# schema, so the copy's own `auth` tables are created first. Load errors are counted, not shown; the
# counts decide, as in backup.sh. Fails, naming the tables, if anything differs. Prints counts only, never row contents. The database and the decrypted copy are
# deleted when it ends, whatever happens.
set -euo pipefail

backup="${1:?usage: drill.sh BACKUP.dump.age KEY_FILE PHOTO_KEYS.age}"
identity="${2:?usage: drill.sh BACKUP.dump.age KEY_FILE PHOTO_KEYS.age}"
photo_keys="${3:?usage: drill.sh BACKUP.dump.age KEY_FILE PHOTO_KEYS.age}"
# A cut-short or empty line must not pass: every word is a table and a count, and there are some.
pair_re='^[a-z_]+\.[a-z_]+=[0-9]+$'
words=0
for pair in ${SOURCE_ROWS:-}; do
  [[ "$pair" =~ $pair_re ]] || { echo "SOURCE_ROWS has '$pair', not table=count: copy the whole line" >&2; exit 2; }
  words=$((words + 1))
done
[ "$words" -gt 0 ] || { echo "SOURCE_ROWS is empty: copy the source rows line from the backup run log" >&2; exit 2; }
[[ "${SOURCE_PHOTO_KEYS:-}" =~ ^[0-9]+$ ]] \
  || { echo "SOURCE_PHOTO_KEYS must be the number from the run log's photo keys line" >&2; exit 2; }

here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
chmod 700 "$work"
db="nestbaby_drill_$$"
# The migrations give the sync role server-wide rights (replication, bypassing row security, login).
# Roles belong to the whole server, so a role of that name that lacks them would be changed for every
# database on it: refuse instead. One that has them already is left as it is, and kept afterwards.
role="$(psql --no-psqlrc -tA -d postgres -c "select rolreplication and rolbypassrls and rolcanlogin
  from pg_roles where rolname = 'powersync_role'")"
if [ "$role" = "f" ]; then
  echo "this Postgres has a role named powersync_role that the migrations would change: run the drill on a Postgres of its own" >&2
  rm -rf "$work"
  exit 2
fi
cleanup() {
  dropdb --if-exists "$db" 2>/dev/null || true
  if [ -z "$role" ]; then
    psql --no-psqlrc --quiet -d postgres -c 'drop role if exists powersync_role' >/dev/null 2>&1 || true
  fi
  rm -rf "$work"
}
trap cleanup EXIT

age -d -i "$identity" -o "$work/restore.dump" "$backup"
echo "copy decrypted"

createdb "$db"
# The copy's accounts tables, as the hosted backend has them; the stand-in below then keeps them.
psql --no-psqlrc --quiet -d "$db" -c 'create schema auth' >/dev/null
pg_restore --schema-only --schema=auth --no-owner --no-privileges -d "$db" "$work/restore.dump" \
  2>"$work/auth.err" || true
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$here/../tests/hosted_shim.sql" >/dev/null
for migration in "$here"/../migrations/*.sql; do
  psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$migration" >/dev/null 2>&1
done
echo "database built from the migrations"

PGOPTIONS='-c session_replication_role=replica' \
  pg_restore --data-only -d "$db" "$work/restore.dump" 2>"$work/load.err" || true
echo "data loaded ($(grep -c '^pg_restore: error' "$work/load.err" || true) errors ignored; the counts decide)"

# The same count as backup.sh, so the two lines compare word for word.
restored="$(psql --no-psqlrc -qtAX -d "$db" -c "select string_agg(t || '=' || n, ' ' order by t) from (
  select 'auth.users' as t, (select count(*) from auth.users) as n
  union all
  select format('%I.%I', schemaname, tablename),
         (xpath('/row/n/text()', query_to_xml(
            format('select count(*) as n from %I.%I', schemaname, tablename), false, true, '')))[1]::text::bigint
    from pg_tables where schemaname = 'public') counts;")"
echo "restored rows: $restored"

# Both ways round: a table short or missing here, or one here the backup run never counted.
differ=""
for pair in $SOURCE_ROWS; do
  [[ " $restored " == *" $pair "* ]] || differ="$differ ${pair%%=*}"
done
for pair in $restored; do
  [[ " $(echo $SOURCE_ROWS) " == *" ${pair%%=*}="* ]] || differ="$differ ${pair%%=*}"
done
if [ -n "$differ" ]; then
  echo "DRILL FAILED: the restored copy differs from the backup run in:$differ" >&2
  exit 1
fi

keys_line="$(age -d -i "$identity" "$photo_keys" | "$here/restore-photo-keys.sh" "postgresql:///$db")"
echo "$keys_line"
if [ "$keys_line" != "$SOURCE_PHOTO_KEYS photo keys restored" ]; then
  echo "DRILL FAILED: the backup run had $SOURCE_PHOTO_KEYS photo keys" >&2
  exit 1
fi

echo "DRILL PASSED: every table has the rows the backup run counted, and every photo key came back"
