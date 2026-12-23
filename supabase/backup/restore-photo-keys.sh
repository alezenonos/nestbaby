#!/usr/bin/env bash
# Puts the families' photo keys from a backup into a new project's vault, after its rows are restored.
#
#   age -d -i KEY_FILE nestbaby-<time>.photo-keys.age | supabase/backup/restore-photo-keys.sh DATABASE_URL
#
# Reads the keys from standard input, so they are never in a file or on a command line. Adds only keys
# whose row is in photo_key, and leaves a key that is there already alone. Prints only how many it added.
set -euo pipefail

url="${1:?usage: restore-photo-keys.sh DATABASE_URL}"
{
  echo "create temp table backup_keys (line jsonb);"
  echo "copy backup_keys from stdin with (format csv, quote e'\\x01', delimiter e'\\x02');"
  cat
  echo "\\."
  echo "select count(vault.create_secret(k ->> 'secret', 'photo_key:' || (k ->> 'id'))) || ' photo keys restored'
          from backup_keys, jsonb_array_elements(line) k
         where exists (select 1 from public.photo_key r where r.id::text = k ->> 'id')
           and not exists (select 1 from vault.secrets s where s.name = 'photo_key:' || (k ->> 'id'));"
} | psql --no-psqlrc -qtAX -v ON_ERROR_STOP=1 -d "$url"
