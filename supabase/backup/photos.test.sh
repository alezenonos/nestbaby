#!/usr/bin/env bash
# Tests photos.sh against a throwaway database and a stand-in file store (fake_s3.py): every photo
# file gets a backup copy, files of deleted photos leave the store at once and the backup 40 days
# later, and nothing is deleted when the job cannot be sure.
# Usage: supabase/backup/photos.test.sh   (PG* environment variables select the server, as for
# supabase/tests/run.sh; needs python3 and the AWS command line client)
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
db="nestbaby_photos_$$"
server_pid=""
role_existed="$(psql --no-psqlrc -tA -d postgres \
  -c "select count(*) from pg_roles where rolname = 'powersync_role'")"
cleanup() {
  [ -z "$server_pid" ] || kill "$server_pid" 2>/dev/null || true
  dropdb --if-exists "$db"
  if [ "$role_existed" = "0" ]; then
    psql --no-psqlrc --quiet -d postgres -c 'drop role if exists powersync_role' >/dev/null
  fi
  rm -rf "$work"
}
trap cleanup EXIT

pass() { echo "ok: $1"; }
fail() { echo "FAILED: $1" >&2; cat "$work/run.log" >&2 2>/dev/null || true; exit 1; }
sql() { psql --no-psqlrc --quiet -tA -v ON_ERROR_STOP=1 -d "$db" -c "$1"; }

createdb "$db"
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$here/../tests/hosted_shim.sql"
for migration in "$here"/../migrations/*.sql; do
  psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$migration" 2>/dev/null
done

family="aaaaaaaa-0000-4000-8000-0000000000ff"
key="aaaaaaaa-0000-4000-8000-0000000000ee"
kept="aaaaaaaa-0000-4000-8000-000000000041"
gone="aaaaaaaa-0000-4000-8000-000000000042"
waiting="aaaaaaaa-0000-4000-8000-000000000043"
sql "insert into auth.users (id) values ('00000000-0000-0000-0000-0000000000a1');
insert into public.family (id) values ('$family');
insert into public.child (id, family_id, name, birth_date)
  values ('aaaaaaaa-0000-4000-8000-000000000001', '$family', 'Mia', '2026-10-01');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
  values ('aaaaaaaa-0000-4000-8000-000000000021', '$family', 'aaaaaaaa-0000-4000-8000-000000000001',
          'First walk', '2026-12-06', '00000000-0000-0000-0000-0000000000a1');
insert into public.photo_key (id, family_id) values ('$key', '$family');
select vault.create_secret('made-up key', 'photo_key:$key');" > /dev/null
add_photo() {
  sql "insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
       values ('$1', '$family', 'aaaaaaaa-0000-4000-8000-000000000021', '$key', 'locked',
               '00000000-0000-0000-0000-0000000000a1')"
}
# The waiting photo's record is here but its phone has not sent the files yet.
add_photo "$kept"; add_photo "$gone"; add_photo "$waiting"

# Makes everything under the backup store whose path holds this photo's id look this many days old.
age_copies() {
  python3 -c 'import os, pathlib, sys, time
when = time.time() - int(sys.argv[3]) * 86400
for f in pathlib.Path(sys.argv[1]).rglob("*"):
    if f.is_file() and sys.argv[2] in str(f): os.utime(f, (when, when))' "$work/s3/backup" "$1" "$2"
}
modified() { python3 -c 'import os, sys; print(os.stat(sys.argv[1]).st_mtime)' "$1"; }

mkdir -p "$work/s3/photos/$family/$kept" "$work/s3/photos/$family/$gone" "$work/s3/backup"
store="$work/s3/photos/$family"
backup="$work/s3/backup/photos/$family"
for photo in "$kept" "$gone"; do
  for size in small full; do echo "encrypted $photo $size" > "$store/$photo/$size"; done
done
echo "not a photo" > "$work/s3/photos/notes.txt"

python3 "$here/fake_s3.py" "$work/s3" > "$work/port" &
server_pid=$!
for _ in $(seq 50); do [ -s "$work/port" ] && break; sleep 0.1; done
endpoint="http://127.0.0.1:$(cat "$work/port")"

run() {
  env SOURCE_DATABASE_URL="${source:-postgresql:///$db}" \
    PHOTOS_S3_ENDPOINT="${photos_endpoint-$endpoint}" PHOTOS_S3_REGION=eu-central-1 \
    PHOTOS_S3_ACCESS_KEY_ID="${photos_id-test}" PHOTOS_S3_SECRET_ACCESS_KEY=test \
    BACKUP_S3_ENDPOINT="$endpoint" BACKUP_S3_BUCKET=backup \
    AWS_ACCESS_KEY_ID=test AWS_SECRET_ACCESS_KEY=test AWS_DEFAULT_REGION=auto PHOTOS_COPIES="${copies-on}" \
    "$here/photos.sh" > "$work/run.log" 2>&1
}

# Without copies, as the nightly run is for now -----------------------------------------------------

early="aaaaaaaa-0000-4000-8000-000000000045"
add_photo "$early"
mkdir -p "$store/$early"; echo "encrypted early" > "$store/$early/full"
sql "delete from public.photo where id = '$early'"
copies="" run || fail "a run without copies succeeds"
[ -z "$(find "$work/s3/backup" -type f)" ] || fail "a run without copies sends no photo to the backup"
pass "a run without copies sends no photo to the backup"
[ ! -e "$store/$early/full" ] && [ -e "$store/$kept/full" ] && [ -e "$store/$gone/full" ] \
  || fail "a run without copies clears only the files of deleted photos"
pass "a run without copies clears only the files of deleted photos"
photos_id="" copies="" run || fail "without copies and without the store's keys the run succeeds"
grep -q "^::warning::" "$work/run.log" || fail "it warns that files of deleted photos stay in the store"
[ -e "$store/$kept/full" ] || fail "it deletes nothing"
pass "without copies and without the store's keys the run warns and succeeds"
sql "create table public.away as select * from public.photo; truncate public.photo"
if copies="" run; then fail "without copies, a database that lost its photo records fails the run"; fi
[ -e "$store/$kept/full" ] || fail "without copies, a database that lost its photo records deletes nothing"
sql "insert into public.photo select * from public.away; drop table public.away"
pass "without copies, a database that lost its photo records fails the run and deletes nothing"

# Copying -----------------------------------------------------------------------------------------

run || fail "a run over a healthy store succeeds"
for photo in "$kept" "$gone"; do
  for size in small full; do
    cmp -s "$store/$photo/$size" "$backup/$photo/$size" || fail "every photo file gets the same copy in the backup"
  done
done
pass "every photo file gets the same copy in the backup"
[ ! -e "$work/s3/backup/photos/notes.txt" ] && [ -e "$work/s3/photos/notes.txt" ] \
  || fail "a file that is not a photo is left alone"
pass "a file that is not a photo is left alone"

age_copies "$kept" 2
before="$(modified "$backup/$kept/full")"
run || fail "a second run succeeds"
[ "$(modified "$backup/$kept/full")" = "$before" ] || fail "a file already in the backup is not sent again"
pass "a file already in the backup is not sent again"

# A deleted photo ---------------------------------------------------------------------------------

sql "delete from public.photo where id = '$gone'"
run || fail "a run after a photo was deleted succeeds"
[ ! -e "$store/$gone/full" ] && [ ! -e "$store/$gone/small" ] || fail "a deleted photo's files leave the store"
[ -e "$store/$kept/full" ] && [ -e "$store/$kept/small" ] || fail "the other photos' files stay in the store"
[ -e "$backup/$gone/full" ] || fail "a deleted photo's copy stays in the backup at first"
pass "a deleted photo's files leave the store, and its copy stays in the backup"

# A note of the delete that is this many days old.
age_note() { sql "update public.deleted_photo set deleted_at = now() - interval '$2 days' where id = '$1'"; }
age_copies "$gone" 39; age_note "$gone" 39
run || fail "a run 39 days later succeeds"
[ -e "$backup/$gone/full" ] || fail "the copy is still there after 39 days"
pass "the copy is still there after 39 days"

age_copies "$gone" 41; age_note "$gone" 41
age_copies "$kept" 200
run || fail "a run 41 days later succeeds"
[ -z "$(find "$work/s3/backup" -path "*$gone*" -type f)" ] || fail "after 40 days nothing of the photo is left"
[ -e "$backup/$kept/full" ] || fail "an old copy of a photo that still exists is kept"
pass "after 40 days the copy goes, and old copies of photos that still exist stay"

# A deleted family ----------------------------------------------------------------------------------

other_family="bbbbbbbb-0000-4000-8000-0000000000ff"
other="bbbbbbbb-0000-4000-8000-000000000041"
other_store="$work/s3/photos/$other_family/$other"
other_backup="$work/s3/backup/photos/$other_family/$other"
sql "insert into public.family (id) values ('$other_family');
insert into public.child (id, family_id, name, birth_date)
  values ('bbbbbbbb-0000-4000-8000-000000000001', '$other_family', 'Leo', '2026-09-15');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
  values ('bbbbbbbb-0000-4000-8000-000000000021', '$other_family', 'bbbbbbbb-0000-4000-8000-000000000001',
          'First smile', '2026-12-06', '00000000-0000-0000-0000-0000000000a1');
insert into public.photo_key (id, family_id) values ('bbbbbbbb-0000-4000-8000-0000000000ee', '$other_family');
insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
  values ('$other', '$other_family', 'bbbbbbbb-0000-4000-8000-000000000021',
          'bbbbbbbb-0000-4000-8000-0000000000ee', 'locked', '00000000-0000-0000-0000-0000000000a1');
delete from public.family where id = '$other_family'"
mkdir -p "$other_store"; echo "encrypted other" > "$other_store/full"
run || fail "a run after a family was deleted succeeds"
[ ! -e "$other_store/full" ] && [ -e "$other_backup/full" ] \
  || fail "a deleted family's files leave the store once the backup has them"
pass "a deleted family's files leave the store once the backup has them"
age_copies "$other" 41; age_note "$other" 41
# Also when copies were switched off in the meantime.
copies="" run || fail "a run 41 days after a family was deleted succeeds"
[ ! -e "$other_backup/full" ] || fail "after 40 days a deleted family's copies are gone, with copies off too"
pass "after 40 days a deleted family's copies are gone, with copies off too"

# The database lost its rows ------------------------------------------------------------------------

files() { find "$work/s3" -type f | sort; }
all="$(files)"
sql "create table public.away as select * from public.photo; truncate public.photo;
create table public.notes_away as select * from public.deleted_photo; truncate public.deleted_photo"
age_copies "$kept" 200
if run; then fail "a run on a database that lost its photo records fails"; fi
grep -q "did the database lose rows" "$work/run.log" || fail "the failure says rows may be lost"
[ "$(files)" = "$all" ] || fail "a run on a database that lost its photo records deletes nothing"
sql "insert into public.photo select * from public.away; drop table public.away;
insert into public.deleted_photo select * from public.notes_away; drop table public.notes_away"
run || fail "a run with the records back succeeds"
pass "a run on a database that lost its photo records fails and deletes nothing"

# Runs that must fail -----------------------------------------------------------------------------

all="$(files)"
if source="postgresql:///no_such_database_$$" run; then fail "a run without the database fails"; fi
[ "$(files)" = "$all" ] || fail "a run without the database deletes nothing"
pass "a run without the database fails and deletes nothing"

if photos_endpoint="http://127.0.0.1:1" run; then fail "a run without the file store fails"; fi
[ "$(files)" = "$all" ] || fail "a run without the file store deletes nothing"
pass "a run without the file store fails and deletes nothing"

mv "$work/s3/backup" "$work/s3/backup-away"
quick="aaaaaaaa-0000-4000-8000-000000000044"
add_photo "$quick"
mkdir -p "$store/$quick"; echo "encrypted quick" > "$store/$quick/full"
sql "delete from public.photo where id = '$quick'"
if run; then fail "a run without the backup store fails"; fi
[ -e "$store/$quick/full" ] || fail "a run without the backup store deletes nothing"
rm -rf "$work/s3/backup"; mv "$work/s3/backup-away" "$work/s3/backup"
pass "a run without the backup store fails and deletes nothing"
run || fail "the next run succeeds"
[ -e "$backup/$quick/full" ] && [ ! -e "$store/$quick/full" ] \
  || fail "a photo deleted before it had a copy is copied, then leaves the store"
pass "a photo deleted before it had a copy is copied, then leaves the store"

mv "$store/$kept/full" "$work/lost"
if run; then fail "a photo missing from the store fails the run"; fi
grep -q "1 photo file" "$work/run.log" || fail "the failure says how many files are missing"
[ -e "$backup/$kept/full" ] || fail "the missing file's copy is kept"
pass "a photo missing from the store fails the run and keeps its copy"
mv "$work/lost" "$store/$kept/full"

sql "delete from vault.secrets"
if run; then fail "photos without their key fail the run"; fi
grep -q "2 photo(s) whose key is missing" "$work/run.log" || fail "the failure says how many photos have no key"
pass "photos without their key fail the run"

# Before the store's keys are set -------------------------------------------------------------------

if photos_id="" run; then fail "photos without the store's keys fail the run"; fi
pass "photos without the store's keys fail the run"
sql "delete from public.photo"
photos_id="" run || fail "without photos and without the store's keys there is nothing to do"
pass "without photos and without the store's keys there is nothing to do"

echo "All photo backup checks passed."
