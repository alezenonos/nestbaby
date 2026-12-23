#!/usr/bin/env bash
# Checks that photos only pass through the server, and that the database has what it needs to open the rest.
#
#   SOURCE_DATABASE_URL=... supabase/backup/check-photos.sh
#
# The hourly clean-up (supabase/functions/clear-photos) removes the files of photos that both parents have and
# of deleted photos. Nobody sees it fail, so the nightly run looks for what it left behind. Changes
# nothing. The output shows numbers only, never the connection string.
set -euo pipefail

: "${SOURCE_DATABASE_URL:?SOURCE_DATABASE_URL is not set}"

counts="$(psql --no-psqlrc -qtAX -F ' ' -v ON_ERROR_STOP=1 -d "$SOURCE_DATABASE_URL" 2>/dev/null <<'SQL'
with file as (
  select o.name, split_part(o.name, '/', 2) as photo_id from storage.objects o
   where o.bucket_id = 'photos'
     and o.name ~ '^[0-9a-f-]{36}/[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}/(small|full)$'
), known as (
  select f.name, p.id is not null as recorded, d.id is not null as deleted,
         -- Not only what the clean-up noted: one that has stopped notes nothing.
         coalesce(p.delivered_at, public.photo_with_all_since(p.id, p.family_id),
                  case when p.id is null then d.deleted_at end) as done_at
    from file f
    left join public.photo p on p.id::text = f.photo_id
    left join public.deleted_photo d on d.id::text = f.photo_id
)
select count(*),
       count(*) filter (where done_at < now() - interval '1 day'),
       count(*) filter (where not recorded and not deleted),
       (select count(*) from public.photo p
         where not exists (select 1 from vault.secrets s where s.name = 'photo_key:' || p.key_id))
  from known;
SQL
)" || { echo "could not read the photo records (details hidden: they can show the password)" >&2; exit 1; }
read -r files late unknown keyless <<< "$counts"
echo "photo files on the server: $files"

failed=0
report() { echo "$1" >&2; failed=1; }
[ "$late" = "0" ] || report "$late photo file(s) should have left more than a day ago: is the hourly clean-up running?"
[ "$unknown" = "0" ] || report "$unknown photo file(s) have no record and no note of a delete: did the database lose rows?"
[ "$keyless" = "0" ] || report "$keyless photo(s) whose key is missing from the vault: restore the keys before the last backup with them expires"
[ "$failed" = "0" ] || echo "see docs/runbooks/restore-from-backup.md, When a backup fails" >&2
exit "$failed"
