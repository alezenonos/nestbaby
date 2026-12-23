#!/usr/bin/env bash
# Makes one encrypted backup of the backend database and proves it restores before keeping it.
#
#   SOURCE_DATABASE_URL=... VERIFY_DATABASE_URL=... AGE_RECIPIENT=age1... \
#     supabase/backup/backup.sh OUT_DIR
#
# 1. Opens a read-only snapshot of the source and counts the rows of every table in `public`
#    and of `auth.users` (the accounts) in it.
# 2. Dumps those two schemas from the same snapshot, so the counts and the dump agree even while
#    parents keep logging. Owners and grants stay in the dump as a record; a recovery takes its
#    access rules, grants and roles from the migrations, not from the dump (see the runbook).
# 3. Restores the dump into a fresh database on the verify server (a throwaway Postgres of the
#    same major version) and checks every count matches. A short table fails the run.
# 4. Encrypts the dump for AGE_RECIPIENT (a public key; the private key never comes near this
#    script) and writes OUT_DIR/nestbaby-<UTC time>.dump.age. The families' photo keys, which the
#    vault encrypts in a way only this project can undo, go next to it as .photo-keys.age. Nothing is
#    written to OUT_DIR unless every step passed, and the plain files are deleted on exit.
#
# Restoring: docs/runbooks/restore-from-backup.md. The output names tables and counts, never
# row contents or the connection string: restore errors go to a file inside the deleted work
# folder and only their number is shown.
set -euo pipefail

out_dir="${1:?usage: backup.sh OUT_DIR}"
: "${SOURCE_DATABASE_URL:?SOURCE_DATABASE_URL is not set}"
: "${VERIFY_DATABASE_URL:?VERIFY_DATABASE_URL is not set}"
if [ -z "${AGE_RECIPIENT:-}" ]; then
  echo "AGE_RECIPIENT is not set: refusing to make an unencrypted backup" >&2
  exit 1
fi

work="$(mktemp -d)"
chmod 700 "$work"
check_db="nestbaby_backup_check_$$"
snapshot_pid=""
cleanup() {
  if [ -n "$snapshot_pid" ]; then
    kill "$snapshot_pid" 2>/dev/null || true
  fi
  psql --no-psqlrc --quiet -d "$VERIFY_DATABASE_URL" \
    -c "drop database if exists $check_db" >/dev/null 2>&1 || true
  rm -rf "$work"
}
trap cleanup EXIT

stamp="$(date -u +%Y%m%dT%H%M%SZ)"
name="nestbaby-$stamp.dump"

count_sql="select string_agg(t || '=' || n, ' ' order by t) from (
  select 'auth.users' as t, (select count(*) from auth.users) as n
  union all
  select format('%I.%I', schemaname, tablename),
         (xpath('/row/n/text()', query_to_xml(
            format('select count(*) as n from %I.%I', schemaname, tablename), false, true, '')))[1]::text::bigint
    from pg_tables where schemaname = 'public') counts;"

# 1. A snapshot held open by a background session, and the counts inside it.
coproc SNAPSHOT { psql --no-psqlrc -qtAX -v ON_ERROR_STOP=1 -d "$SOURCE_DATABASE_URL" 2>"$work/snapshot.err"; }
snapshot_pid="$SNAPSHOT_PID"
echo "begin isolation level repeatable read read only; select pg_export_snapshot();" >&"${SNAPSHOT[1]}"
if ! read -r -t 60 snapshot <&"${SNAPSHOT[0]}" || [ -z "$snapshot" ]; then
  # The client's own message can quote the connection string, password included, and CI hides a
  # secret only when all of it appears. So say what kind of failure it was, never its text.
  echo "could not open a snapshot of the source database" >&2
  if grep -q "percent-encoded" "$work/snapshot.err"; then
    echo "the connection string is not valid: a password with symbols such as % must be percent-encoded" >&2
  elif grep -q "password authentication failed" "$work/snapshot.err"; then
    echo "the database refused the password" >&2
  else
    echo "check the connection string and that the database is reachable (details hidden: they can show the password)" >&2
  fi
  exit 1
fi
echo "$count_sql" >&"${SNAPSHOT[1]}"
read -r -t 300 counts <&"${SNAPSHOT[0]}"
echo "source rows: $counts"
# All keys as one line of JSON, from the same snapshot, never shown.
echo "select coalesce(json_agg(json_build_object('id', k.id, 'secret', s.decrypted_secret)), '[]')::jsonb
  from public.photo_key k join vault.decrypted_secrets s on s.name = 'photo_key:' || k.id;" >&"${SNAPSHOT[1]}"
if ! read -r -t 300 photo_keys <&"${SNAPSHOT[0]}" || [ -z "$photo_keys" ]; then
  echo "could not read the photo keys" >&2
  exit 1
fi
printf '%s\n' "$photo_keys" > "$work/$name.keys"
unset photo_keys
echo "photo keys: $(python3 -c 'import json, sys; print(len(json.load(sys.stdin)))' < "$work/$name.keys")"

# 2. The dump, from the same snapshot.
pg_dump --dbname="$SOURCE_DATABASE_URL" --snapshot="$snapshot" --format=custom \
  --schema=public --schema=auth --file="$work/$name"
echo "commit;" >&"${SNAPSHOT[1]}"
exec {SNAPSHOT[1]}>&-
wait "$snapshot_pid" || true
snapshot_pid=""
echo "dumped $(du -h "$work/$name" | cut -f1)"

# 3. A test restore. Errors such as missing hosted-only roles are expected and do not matter;
#    the row counts decide.
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$VERIFY_DATABASE_URL" -c "create database $check_db" >/dev/null
# The verify server's URL, pointed at the new database.
check_url="$(python3 -c 'import sys, urllib.parse as u; p = u.urlsplit(sys.argv[1]); print(f"{p.scheme}://{p.netloc}/{sys.argv[2]}" + (f"?{p.query}" if p.query else ""))' \
  "$VERIFY_DATABASE_URL" "$check_db")"
pg_restore --no-owner --no-privileges --dbname="$check_url" "$work/$name" 2>"$work/restore.err" || true
echo "test restore finished with $(grep -c '^pg_restore: error' "$work/restore.err" || true) ignored errors"
if [ -n "${NESTBABY_BACKUP_TEST_DROP_ROWS:-}" ]; then
  # Only for supabase/backup/test.sh: makes the test restore come back short.
  psql --no-psqlrc --quiet -d "$check_url" -c "delete from $NESTBABY_BACKUP_TEST_DROP_ROWS" >/dev/null
fi
restored="$(psql --no-psqlrc -qtAX -d "$check_url" -c "$count_sql" 2>/dev/null || true)"
short=""
for pair in $counts; do
  table="${pair%%=*}"
  if [[ " $restored " != *" $pair "* ]]; then
    short="$short $table"
  fi
done
if [ -n "$short" ]; then
  echo "the test restore does not match the source in:$short" >&2
  echo "restored rows: $restored" >&2
  exit 1
fi
echo "test restore matches the source in every table"

# 4. Encrypt, then publish to OUT_DIR in one step.
age --encrypt --recipient "$AGE_RECIPIENT" --output "$work/$name.age" "$work/$name"
keys_name="${name%.dump}.photo-keys.age"
age --encrypt --recipient "$AGE_RECIPIENT" --output "$work/$keys_name" "$work/$name.keys"
mkdir -p "$out_dir"
mv "$work/$name.age" "$work/$keys_name" "$out_dir/"
echo "wrote $out_dir/$name.age and $out_dir/$keys_name"
