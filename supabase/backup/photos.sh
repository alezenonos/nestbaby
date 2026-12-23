#!/usr/bin/env bash
# Removes the files of deleted photos and, when PHOTOS_COPIES is "on", keeps the photo files' backup.
# Copies are off for now, on purpose (the owner's decision, 2026-12-23).
#
#   SOURCE_DATABASE_URL=... PHOTOS_S3_ENDPOINT=... PHOTOS_S3_REGION=... PHOTOS_S3_ACCESS_KEY_ID=... \
#     PHOTOS_S3_SECRET_ACCESS_KEY=... BACKUP_S3_ENDPOINT=... BACKUP_S3_BUCKET=... \
#     AWS_ACCESS_KEY_ID=... AWS_SECRET_ACCESS_KEY=... [PHOTOS_COPIES=on] supabase/backup/photos.sh
#
# The phones encrypted the files, so they are copied as they are.
#
# 1. Lists the files in the store, then the photo records and the notes that deletes leave.
# 2. With copies on: copies every file the backup does not have, under photos/.
# 3. Removes the files of deleted photos from the store. With copies on, the backup has them all by then.
# 4. With copies on: removes the copies of photos deleted more than 40 days ago from the backup.
#
# A file is removed only with proof: no record, and a note that the photo was deleted. A
# file with neither record nor note means the database lost rows. It stays, and the run fails, as it
# does when the store lost a photo's file or the vault lost a photo's key. Any failed step ends the run
# before the steps after it. The output shows numbers only, never the connection string.
set -euo pipefail

: "${SOURCE_DATABASE_URL:?SOURCE_DATABASE_URL is not set}"
: "${BACKUP_S3_ENDPOINT:?BACKUP_S3_ENDPOINT is not set}"
: "${BACKUP_S3_BUCKET:?BACKUP_S3_BUCKET is not set}"

work="$(mktemp -d)"
chmod 700 "$work"
trap 'rm -rf "$work"' EXIT

query() {
  psql --no-psqlrc -qtAX -F ' ' -v ON_ERROR_STOP=1 -d "$SOURCE_DATABASE_URL" -c "$1" 2>/dev/null \
    || { echo "could not read the photo records (details hidden: they can show the password)" >&2; exit 1; }
}

if [ -z "${PHOTOS_S3_ENDPOINT:-}" ] || [ -z "${PHOTOS_S3_REGION:-}" ] \
  || [ -z "${PHOTOS_S3_ACCESS_KEY_ID:-}" ] || [ -z "${PHOTOS_S3_SECRET_ACCESS_KEY:-}" ]; then
  if [ "${PHOTOS_COPIES:-}" = "on" ] && [ "$(query 'select count(*) from public.photo')" != "0" ]; then
    echo "there are photos, but the PHOTOS_S3_ settings are missing: the photos have no backup" >&2
    exit 1
  fi
  # The privacy policy promises this clean-up, so a release with photos needs the settings.
  if [ "$(query 'select count(*) from public.deleted_photo')" != "0" ]; then
    echo "::warning::The PHOTOS_S3_ settings are missing: the files of deleted photos stay in the store"
  fi
  echo "the PHOTOS_S3_ settings are missing: nothing done"
  exit 0
fi

backup() { aws s3api --endpoint-url "$BACKUP_S3_ENDPOINT" "$1" --bucket "$BACKUP_S3_BUCKET" "${@:2}"; }
store() {
  AWS_ACCESS_KEY_ID="$PHOTOS_S3_ACCESS_KEY_ID" AWS_SECRET_ACCESS_KEY="$PHOTOS_S3_SECRET_ACCESS_KEY" \
    AWS_DEFAULT_REGION="$PHOTOS_S3_REGION" \
    aws s3api --endpoint-url "$PHOTOS_S3_ENDPOINT" "$1" --bucket photos "${@:2}"
}
copy() {
  local file
  file="$(mktemp "$work/file.XXXXXX")"
  store get-object --key "$1" "$file" > /dev/null \
    && backup put-object --key "photos/$1" --body "$file" --content-type application/octet-stream > /dev/null
  local result=$?
  rm -f "$file"
  return "$result"
}
remove_stored() { store delete-object --key "$1" > /dev/null; }
remove_copy() { backup delete-object --key "photos/$1" > /dev/null; }
export -f backup store copy remove_stored remove_copy
export work
# Runs a function for every line of a file, eight at a time; fails if any of them failed.
each() { xargs -P 8 -I '{}' bash -c "$1 \"\$1\"" _ '{}' < "$2"; }

id='[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}'
# Keeps the lines that name a photo's file, and drops the rest.
photo_files() { { grep -E "^$id/$id/(small|full)$" || true; } | LC_ALL=C sort; }
count() { wc -l < "$1" | tr -d ' '; }
# Prints the files of $2 whose photo is in the state $1: recorded, deleted, expired (deleted more than
# 40 days ago, so also deleted) or unknown.
in_state() {
  awk -v wanted="$1" -F '[ /]' '
    FILENAME == ARGV[1] { if ($1 == "photo") recorded[$2] = 1; else { deleted[$2] = 1; if ($3 == "t") expired[$2] = 1 }; next }
    { if ($2 in recorded) is = "recorded"
      else if ($2 in expired) is = "expired"
      else if ($2 in deleted) is = "deleted"
      else is = "unknown"
      if (is == wanted || (is == "expired" && wanted == "deleted")) print }' "$work/facts" "$2"
}

# 1. What there is. The store comes before the records: a phone sends a photo's record first, so every
#    file on the list had one.
store list-objects-v2 --query 'Contents[].[Key]' --output text > "$work/list"
photo_files < "$work/list" > "$work/stored"
query "select 'photo', id, '' from public.photo
       union all select 'gone', id, (deleted_at < now() - interval '40 days')::text from public.deleted_photo" \
  | sed 's/ true$/ t/' > "$work/facts"
if [ "${PHOTOS_COPIES:-}" = "on" ]; then
  backup list-objects-v2 --prefix photos/ --query 'Contents[].[Key]' --output text > "$work/list"
  sed 's,^photos/,,' "$work/list" | photo_files > "$work/copied"
else
  : > "$work/copied"
fi

# 2. Copies.
if [ "${PHOTOS_COPIES:-}" = "on" ]; then
  LC_ALL=C comm -23 "$work/stored" "$work/copied" > "$work/new"
  each copy "$work/new"
  echo "photo files: $(count "$work/stored") in the store, $(count "$work/new") newly copied"
else
  echo "photo files: $(count "$work/stored") in the store; copies are switched off"
fi

# 3. Files of deleted photos leave the store.
in_state deleted "$work/stored" > "$work/clear"
each remove_stored "$work/clear"
echo "files of deleted photos removed from the store: $(count "$work/clear")"

# 4. Their copies stay for 40 days.
in_state expired "$work/copied" > "$work/expired"
each remove_copy "$work/expired"
echo "copies removed from the backup after 40 days: $(count "$work/expired")"

# What needs a person: the run fails, and nothing above touched these files.
failed=0
LC_ALL=C sort -u "$work/stored" "$work/copied" > "$work/all"
in_state unknown "$work/all" > "$work/unknown"
if [ -s "$work/unknown" ]; then
  echo "$(count "$work/unknown") photo file(s) have no record and no note of a delete: did the database lose rows?" >&2
  failed=1
fi
LC_ALL=C comm -23 "$work/copied" "$work/stored" > "$work/not_stored"
in_state recorded "$work/not_stored" > "$work/lost"
if [ -s "$work/lost" ]; then
  echo "$(count "$work/lost") photo file(s) missing from the store; the backup has them" >&2
  failed=1
fi
keyless="$(query "select count(*) from public.photo p
  where not exists (select 1 from vault.secrets s where s.name = 'photo_key:' || p.key_id)")"
if [ "$keyless" != "0" ]; then
  echo "$keyless photo(s) whose key is missing from the vault: restore the keys before the last backup with them expires" >&2
  failed=1
fi
if [ "$failed" != "0" ]; then
  echo "see docs/runbooks/restore-from-backup.md, When a backup fails" >&2
fi
exit "$failed"
