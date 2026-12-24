#!/usr/bin/env bash
# Tests backup.sh against a throwaway source database on a local Postgres: the backup must come
# out encrypted, restore to the same rows, and fail loudly when it cannot be trusted.
# Usage: supabase/backup/test.sh   (PG* environment variables select the server, as for
# supabase/tests/run.sh; needs age 1.3 or newer and the Postgres client tools of the server's
# major version)
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
source_db="nestbaby_backup_source_$$"
verify_db="nestbaby_backup_verify_$$"
role_existed="$(psql --no-psqlrc -tA -d postgres \
  -c "select count(*) from pg_roles where rolname = 'powersync_role'")"
cleanup() {
  dropdb --if-exists "$source_db"
  dropdb --if-exists "$verify_db"
  if [ "$role_existed" = "0" ]; then
    psql --no-psqlrc --quiet -d postgres -c 'drop role if exists powersync_role' >/dev/null
  fi
  rm -rf "$work"
}
trap cleanup EXIT

pass() { echo "ok: $1"; }
fail() { echo "FAILED: $1" >&2; exit 1; }

# A source database shaped like the hosted one, with one family's data in it.
createdb "$source_db"
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$source_db" -f "$here/../tests/hosted_shim.sql"
for migration in "$here"/../migrations/*.sql; do
  psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$source_db" -f "$migration" 2>/dev/null
done
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$source_db" <<'SQL'
insert into auth.users (id) values ('00000000-0000-0000-0000-0000000000a1');
set role authenticated;
select set_config('request.jwt.claims', '{"sub": "00000000-0000-0000-0000-0000000000a1"}', false);
select family_id from public.create_family(
  'aaaaaaaa-0000-4000-8000-000000000001', 'Zoeprivatename', '2026-10-01', 'Alex') \g /dev/null
insert into public.entry (id, family_id, child_id, type, occurred_at, time_zone, details, author_id)
select gen_random_uuid(), family_id, 'aaaaaaaa-0000-4000-8000-000000000001', 'bottle',
       now() - n * interval '3 hours', 'Europe/Nicosia', '{"amount_ml": 120}',
       '00000000-0000-0000-0000-0000000000a1'
  from public.family_member, generate_series(1, 25) n;
select key_id from public.family_member m, public.photo_keys(m.family_id) \g /dev/null
SQL
photo_key="$(psql --no-psqlrc -tA -d "$source_db" -c "select secret from vault.secrets where name like 'photo_key:%'")"
[ "${#photo_key}" -eq 44 ] || fail "the source has a photo key"

# A post-quantum key, the kind age-keygen -pq makes and the owner's key is.
age-keygen -pq -o "$work/identity.txt" 2>/dev/null \
  || fail "age-keygen makes a post-quantum key (needs age 1.3 or newer: supabase/backup/install-tools.sh)"
recipient="$(age-keygen -y "$work/identity.txt")"
source_url="postgresql:///$source_db"
verify_url="postgresql:///postgres"

# A good run ------------------------------------------------------------------------------

SOURCE_DATABASE_URL="$source_url" VERIFY_DATABASE_URL="$verify_url" AGE_RECIPIENT="$recipient" \
  "$here/backup.sh" "$work/out" > "$work/run.log" 2>&1 || { cat "$work/run.log"; fail "a backup of a healthy database succeeds"; }
pass "a backup of a healthy database succeeds"

shopt -s nullglob
files=("$work"/out/*)
[ "${#files[@]}" -eq 2 ] && [[ "${files[0]}" == *.dump.age ]] && [[ "${files[1]}" == *.photo-keys.age ]] \
  || fail "the backup leaves the database and the photo keys, encrypted, and no plain copy (found: ${files[*]})"
pass "the backup leaves the database and the photo keys, encrypted, and no plain copy"
backup="${files[0]}"
backup_keys="${files[1]}"

if grep -a -q -F -e "Zoeprivatename" -e "$photo_key" "$backup" "$backup_keys"; then
  fail "the backup files do not contain family data or keys in readable form"
fi
pass "the backup files do not contain family data or keys in readable form"

# Restoring with the private key gives back every row.
age -d -i "$work/identity.txt" -o "$work/restored.dump" "$backup" \
  || fail "the private key decrypts the backup"
pass "the private key decrypts the backup"
createdb "$verify_db"
pg_restore --no-owner --no-privileges -d "$verify_db" "$work/restored.dump" 2>/dev/null || true
for table in auth.users public.family public.family_member public.child public.entry; do
  want="$(psql --no-psqlrc -tA -d "$source_db" -c "select count(*) from $table")"
  got="$(psql --no-psqlrc -tA -d "$verify_db" -c "select count(*) from $table")"
  [ "$want" = "$got" ] || fail "restoring $table gives back all $want rows (got $got)"
done
pass "restoring the backup gives back every row of the family's tables"
grep -q "Zoeprivatename" <(psql --no-psqlrc -tA -d "$verify_db" -c "select name from public.child") \
  || fail "restored data reads as it was saved"
pass "restored data reads as it was saved"

# The runbook's recovery path ---------------------------------------------------------------
# A new project gets its schema, access rules and roles from the migrations, then only the
# backup's data, with triggers off so server-set times and authors stay as they were.

recovery_db="nestbaby_backup_recovery_$$"
createdb "$recovery_db"
trap 'dropdb --if-exists "$recovery_db"; cleanup' EXIT
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$recovery_db" -f "$here/../tests/hosted_shim.sql"
for migration in "$here"/../migrations/*.sql; do
  psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$recovery_db" -f "$migration" 2>/dev/null
done
PGOPTIONS='-c session_replication_role=replica' \
  pg_restore --data-only --exit-on-error -d "$recovery_db" "$work/restored.dump" \
  || fail "the backup's data restores into a database built from the migrations"
for table in auth.users public.family public.family_member public.child public.entry; do
  want="$(psql --no-psqlrc -tA -d "$source_db" -c "select count(*) from $table")"
  got="$(psql --no-psqlrc -tA -d "$recovery_db" -c "select count(*) from $table")"
  [ "$want" = "$got" ] || fail "the recovery path gives back all $want rows of $table (got $got)"
done
pass "the recovery path gives back every row"
query="select string_agg(id::text || created_at::text || author_id::text, ',' order by id) from public.entry"
[ "$(psql --no-psqlrc -tA -d "$source_db" -c "$query")" = "$(psql --no-psqlrc -tA -d "$recovery_db" -c "$query")" ] \
  || fail "the recovery path keeps each entry's server-set time and author"
pass "the recovery path keeps each entry's server-set time and author"
age -d -i "$work/identity.txt" "$backup_keys" | "$here/restore-photo-keys.sh" "postgresql:///$recovery_db" \
  > "$work/keys.log" 2>&1 || { cat "$work/keys.log"; fail "the photo keys restore"; }
[ "$(psql --no-psqlrc -qtA -d "$recovery_db" -c "set request.jwt.claims = '{\"sub\": \"00000000-0000-0000-0000-0000000000a1\"}'" \
      -c "select k.secret from public.family_member m, public.photo_keys(m.family_id) k where k.in_use")" = "$photo_key" ] \
  || fail "after a recovery a parent gets the same photo key as before"
pass "after a recovery a parent gets the same photo key as before"
echo '[{"id": "bbbbbbbb-0000-4000-8000-0000000000ee", "secret": "of a deleted family"}]' \
  | "$here/restore-photo-keys.sh" "postgresql:///$recovery_db" >> "$work/keys.log" 2>&1
[ "$(psql --no-psqlrc -tA -d "$recovery_db" -c "select count(*) from vault.secrets where name like 'photo_key:%'")" = "1" ] \
  || fail "a key of a family that is not there is not restored"
pass "a key of a family that is not there is not restored"
[ "$(psql --no-psqlrc -tA -d "$recovery_db" -c "select
      not has_table_privilege('authenticated', 'public.deleted_record', 'truncate')
      and not has_table_privilege('authenticated', 'public.invitation_attempt', 'select')
      and exists (select 1 from pg_roles where rolname = 'powersync_role' and rolreplication)
      and (select bool_and(relrowsecurity) from pg_class
            where oid in ('public.entry'::regclass, 'public.memory'::regclass))")" = "t" ] \
  || fail "the recovery path has the access rules, revoked grants and sync role of the migrations"
pass "the recovery path has the access rules, revoked grants and sync role of the migrations"

# Runs that must fail ---------------------------------------------------------------------

if SOURCE_DATABASE_URL="$source_url" VERIFY_DATABASE_URL="$verify_url" AGE_RECIPIENT="" \
     "$here/backup.sh" "$work/out2" > "$work/run2.log" 2>&1; then
  fail "a backup without an encryption key fails"
fi
[ ! -e "$work/out2" ] || [ -z "$(ls -A "$work/out2")" ] || fail "a backup without an encryption key writes nothing"
pass "a backup without an encryption key fails and writes nothing"

if SOURCE_DATABASE_URL="postgresql:///no_such_database_$$" VERIFY_DATABASE_URL="$verify_url" \
     AGE_RECIPIENT="$recipient" "$here/backup.sh" "$work/out3" > "$work/run3.log" 2>&1; then
  fail "a backup of an unreachable database fails"
fi
pass "a backup of an unreachable database fails"

# A connection string the client cannot read (here a password with an unencoded "%") must fail
# without its text reaching the output: CI masks a secret only when all of it appears.
if SOURCE_DATABASE_URL="postgresql://postgres:Hx7%uLeakedSecret@localhost/postgres" \
     VERIFY_DATABASE_URL="$verify_url" AGE_RECIPIENT="$recipient" \
     "$here/backup.sh" "$work/out5" > "$work/run5.log" 2>&1; then
  fail "a backup with an unreadable connection string fails"
fi
grep -q "LeakedSecret" "$work/run5.log" && fail "a failed connection never shows the connection string"
grep -q "percent-encoded" "$work/run5.log" || fail "the failure says the password must be percent-encoded"
pass "a backup with an unreadable connection string fails without showing it"

# A restore check that comes back short must fail the backup. NESTBABY_BACKUP_TEST_DROP_ROWS
# exists only so this test can simulate a broken restore.
if SOURCE_DATABASE_URL="$source_url" VERIFY_DATABASE_URL="$verify_url" AGE_RECIPIENT="$recipient" \
     NESTBABY_BACKUP_TEST_DROP_ROWS=public.entry "$here/backup.sh" "$work/out4" > "$work/run4.log" 2>&1; then
  fail "a backup whose test restore is missing rows fails"
fi
grep -q "public.entry" "$work/run4.log" || fail "the failure names the table that came back short"
[ ! -e "$work/out4" ] || [ -z "$(ls -A "$work/out4")" ] || fail "a backup whose test restore is missing rows writes nothing"
pass "a backup whose test restore is missing rows fails, names the table and writes nothing"

# The restore drill: the owner restores a real copy on their own computer and compares its counts
# with that night's "source rows" and "photo keys" lines.
source_rows="$(sed -n 's/^source rows: //p' "$work/run.log")"
source_keys="$(sed -n 's/^photo keys: //p' "$work/run.log")"
[ -n "$source_rows" ] && [ "$source_keys" = "1" ] || fail "the backup log has the source rows and photo keys lines"
drill() { "$here/drill.sh" "$backup" "$work/identity.txt" "$backup_keys"; }
SOURCE_ROWS="$source_rows" SOURCE_PHOTO_KEYS="$source_keys" drill > "$work/drill.log" 2>&1 \
  || { cat "$work/drill.log"; fail "a drill on a good copy passes"; }
grep -q "^restored rows: $source_rows$" "$work/drill.log" || fail "the drill shows the restored counts"
grep -q "^1 photo keys restored$" "$work/drill.log" || fail "the drill restores the photo keys"
pass "a drill on a good copy restores every row and the photo keys"
if SOURCE_ROWS="${source_rows/public.entry=25/public.entry=26}" SOURCE_PHOTO_KEYS=1 drill > "$work/drill2.log" 2>&1; then
  fail "a drill whose counts differ from the source fails"
fi
grep -q "public.entry" "$work/drill2.log" || fail "a failed drill names the table"
pass "a drill whose counts differ from the source fails and names the table"
if SOURCE_ROWS="${source_rows%% *}" SOURCE_PHOTO_KEYS=1 drill > "$work/drill3.log" 2>&1; then
  fail "a drill given only part of the source rows line fails"
fi
grep -q "public.entry" "$work/drill3.log" || fail "a drill given part of the line names the tables it was not given"
for bad in " " "public.entry=25 rows" ; do
  if SOURCE_ROWS="$bad" SOURCE_PHOTO_KEYS=1 drill > "$work/drill4.log" 2>&1; then
    fail "a drill given an empty or garbled source rows line fails"
  fi
done
pass "a drill given part of the line, or a garbled one, fails"
if SOURCE_ROWS="$source_rows" SOURCE_PHOTO_KEYS=2 drill > "$work/drill5.log" 2>&1; then
  fail "a drill whose photo keys do not all come back fails"
fi
pass "a drill whose photo keys do not all come back fails"
[ -z "$(psql --no-psqlrc -tA -d postgres -c "select datname from pg_database where datname like 'nestbaby_drill_%'")" ] \
  || fail "the drill leaves no database behind"
pass "the drill leaves no database behind"
# This server already has the sync role from the migrations above, with the rights they give it.
psql --no-psqlrc --quiet -d postgres -c 'alter role powersync_role nobypassrls' >/dev/null
if SOURCE_ROWS="$source_rows" SOURCE_PHOTO_KEYS=1 drill > "$work/drill7.log" 2>&1; then
  fail "a drill that would change an existing sync role refuses to start"
fi
grep -q "role named powersync_role" "$work/drill7.log" || fail "the refusal names the role"
[ "$(psql --no-psqlrc -tA -d postgres -c "select rolbypassrls from pg_roles where rolname = 'powersync_role'")" = "f" ] \
  || fail "the refused drill leaves the existing role as it was"
psql --no-psqlrc --quiet -d postgres -c 'alter role powersync_role bypassrls' >/dev/null
pass "a drill that would change an existing sync role refuses to start and leaves it alone"

# A real copy has the hosted accounts schema: more columns in auth.users, more auth tables.
hosted_db="nestbaby_backup_hosted_$$"
createdb "$hosted_db"
trap 'dropdb --if-exists "$hosted_db"; dropdb --if-exists "$recovery_db"; cleanup' EXIT
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$hosted_db" <<'SQL'
create schema auth;
create table auth.users (id uuid primary key, email text, raw_user_meta_data jsonb);
create table auth.identities (id uuid primary key, user_id uuid references auth.users, provider text);
SQL
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$hosted_db" -f "$here/../tests/hosted_shim.sql"
for migration in "$here"/../migrations/*.sql; do
  psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$hosted_db" -f "$migration" 2>/dev/null
done
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$hosted_db" <<'SQL'
insert into auth.users (id, email) values ('00000000-0000-0000-0000-0000000000b1', 'b@example.test');
insert into auth.identities values (gen_random_uuid(), '00000000-0000-0000-0000-0000000000b1', 'email');
set role authenticated;
select set_config('request.jwt.claims', '{"sub": "00000000-0000-0000-0000-0000000000b1"}', false);
select family_id from public.create_family(
  'bbbbbbbb-0000-4000-8000-000000000001', 'Hosted', '2026-10-01', 'Bo') \g /dev/null
SQL
SOURCE_DATABASE_URL="postgresql:///$hosted_db" VERIFY_DATABASE_URL="$verify_url" AGE_RECIPIENT="$recipient" \
  "$here/backup.sh" "$work/out6" > "$work/run6.log" 2>&1 || { cat "$work/run6.log"; fail "a hosted-shaped backup succeeds"; }
hosted_files=("$work"/out6/*)
SOURCE_ROWS="$(sed -n 's/^source rows: //p' "$work/run6.log")" \
  SOURCE_PHOTO_KEYS="$(sed -n 's/^photo keys: //p' "$work/run6.log")" \
  "$here/drill.sh" "${hosted_files[0]}" "$work/identity.txt" "${hosted_files[1]}" > "$work/drill6.log" 2>&1 \
  || { cat "$work/drill6.log"; fail "a drill on a copy with the hosted accounts schema passes"; }
pass "a drill on a copy with the hosted accounts schema passes"

grep -q -F -e "Zoeprivatename" -e "$photo_key" "$work/run.log" "$work/run2.log" "$work/run3.log" \
  "$work/run4.log" "$work/keys.log" "$work/drill.log" "$work/drill2.log" "$work/drill3.log" "$work/drill6.log" && fail "the backup's output never shows family data"
pass "the backup's output never shows family data"

echo "All backup checks passed."
