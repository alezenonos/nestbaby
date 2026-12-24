#!/usr/bin/env bash
# Tests check-photos.sh against a throwaway database: it passes when the hourly clean-up does its work, and
# fails when files stay that should have gone, or when the database lost records or keys.
# Usage: supabase/backup/check-photos.test.sh   (PG* environment variables select the server, as for
# supabase/tests/run.sh)
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
log="$(mktemp)"
db="nestbaby_photos_$$"
role_existed="$(psql --no-psqlrc -tA -d postgres \
  -c "select count(*) from pg_roles where rolname = 'powersync_role'")"
cleanup() {
  dropdb --if-exists "$db"
  if [ "$role_existed" = "0" ]; then
    psql --no-psqlrc --quiet -d postgres -c 'drop role if exists powersync_role' >/dev/null
  fi
  rm -f "$log"
}
trap cleanup EXIT

sql() { psql --no-psqlrc --quiet -tA -v ON_ERROR_STOP=1 -d "$db" -c "$1" > /dev/null; }
check() { SOURCE_DATABASE_URL="${source:-postgresql:///$db}" "$here/check-photos.sh" > "$log" 2>&1; }
fail() { echo "FAILED: $1" >&2; cat "$log" >&2; exit 1; }
passes() { check || fail "$1"; echo "ok: $1"; }
# The check fails and its output has the words $1.
stops_with() { ! check || fail "$2"; grep -q "$1" "$log" || fail "$2"; echo "ok: $2"; }

createdb "$db"
psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$here/../tests/hosted_shim.sql"
for migration in "$here"/../migrations/*.sql; do
  psql --no-psqlrc --quiet -v ON_ERROR_STOP=1 -d "$db" -f "$migration" > /dev/null 2>&1
done

family="aaaaaaaa-0000-4000-8000-0000000000ff"
key="aaaaaaaa-0000-4000-8000-0000000000ee"
memory="aaaaaaaa-0000-4000-8000-000000000021"
sql "insert into auth.users (id) values ('00000000-0000-0000-0000-0000000000a1');
insert into public.family (id) values ('$family');
insert into public.child (id, family_id, name, birth_date)
  values ('aaaaaaaa-0000-4000-8000-000000000001', '$family', 'Mia', '2026-10-01');
insert into public.memory (id, family_id, child_id, title, occurred_on, author_id)
  values ('$memory', '$family', 'aaaaaaaa-0000-4000-8000-000000000001', 'First walk', '2026-12-06',
          '00000000-0000-0000-0000-0000000000a1');
insert into public.photo_key (id, family_id) values ('$key', '$family');
select vault.create_secret('made-up key', 'photo_key:$key');"
waiting="aaaaaaaa-0000-4000-8000-000000000041"
delivered="aaaaaaaa-0000-4000-8000-000000000042"
gone="aaaaaaaa-0000-4000-8000-000000000043"
unknown="aaaaaaaa-0000-4000-8000-000000000044"
for photo in "$waiting" "$delivered" "$gone"; do
  sql "insert into public.photo (id, family_id, memory_id, key_id, locked_key, author_id)
       values ('$photo', '$family', '$memory', '$key', 'locked', '00000000-0000-0000-0000-0000000000a1');
       insert into storage.objects (bucket_id, name) values ('photos', '$family/$photo/full')"
done
sql "insert into storage.objects (bucket_id, name) values ('photos', 'notes.txt')"

passes "photos that wait for the other parent are fine"
sql "update public.photo set delivered_at = now() - interval '2 hours' where id = '$delivered';
     delete from public.photo where id = '$gone'"
passes "files that the next hour clears are fine"

# The clean-up itself notes the hand-over, so a stopped one leaves no note: only what the phones said shows it.
parent="00000000-0000-0000-0000-0000000000a1"
sql "insert into public.family_member (family_id, user_id, role, display_name)
       values ('$family', '$parent', 'owner', 'Sam');
     insert into public.photo_receipt (photo_id, user_id) values ('$waiting', '$parent')"
passes "a photo that every parent has since a moment ago is fine"
sql "update public.photo_receipt set received_at = now() - interval '25 hours'"
stops_with "1 photo file(s) should have left" "a photo that every parent has for a day is reported, noted or not"
sql "delete from public.photo_receipt"

sql "update public.photo set delivered_at = now() - interval '25 hours' where id = '$delivered'"
stops_with "1 photo file(s) should have left" "a delivered photo that stays for a day is reported"
sql "delete from storage.objects where name like '%$delivered%'"
passes "a delivered photo without a file is as it should be"
sql "update public.deleted_photo set deleted_at = now() - interval '25 hours'"
stops_with "1 photo file(s) should have left" "a deleted photo that stays for a day is reported"
sql "delete from storage.objects where name like '%$gone%'"

sql "insert into storage.objects (bucket_id, name) values ('photos', '$family/$unknown/full')"
stops_with "did the database lose rows" "a file without a record or a note of a delete is reported"
sql "delete from storage.objects where name like '%$unknown%'"

sql "delete from vault.secrets where name = 'photo_key:$key'"
stops_with "2 photo(s) whose key" "a lost key is reported"

source="postgresql://postgres:hunter2@127.0.0.1:1/nowhere" stops_with "could not read" \
  "a database that cannot be reached fails the check"
! grep -q hunter2 "$log" || fail "the connection string stays hidden"
echo "All photo checks passed."
