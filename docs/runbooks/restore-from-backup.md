# Weekly backup: setup and restore

| | |
|---|---|
| Created | 2026-12-20 |
| Last edited | 2026-12-25 |

The backend database is copied once a week (Mondays, 00:30 UTC) by `.github/workflows/backup.yml`, which runs
`supabase/backup/backup.sh`. Each copy is checked by restoring it into a throwaway database before
it is kept, then encrypted for the owner's public key and uploaded to EU object storage. Only the
holder of the private key can read a copy. This runbook names no services; the chosen ones are
recorded outside the repository.

What a copy holds: every table in `public` (families, members, babies, entries, memories,
invitations, photo records) and `auth` (accounts). The families' photo keys are in a second file of the
same run, `nestbaby-<time>.photo-keys.age`, encrypted for the same public key.

**Photo files are not copied**, on purpose (the owner's decision, 2026-12-23): they only pass through the server.
An hourly clean-up removes a photo's files once every parent's phone has the photo, and those of deleted photos.
The weekly run checks that this happens (`supabase/backup/check-photos.sh`).

## Setup (once)

1. **Key pair.** On your own computer, with age 1.3 or newer, run
   `age-keygen -pq -o nestbaby-backup-key.txt` (a post-quantum key, so copies kept for a year stay
   safe against future computers; a classic key from plain `age-keygen` also works). The line
   starting `age1` that it prints is the public key. Keep the file, which holds the private key, in two
   places offline (for example a password manager and a USB stick). Never put it in the repository,
   in CI or in the storage account. Without it the backups cannot be read by anyone, including you.
2. **Storage.** A bucket that keeps data in the EU only, with:
   - a lock rule that refuses deletes and overwrites for 30 days, so a leaked key cannot erase
     the last 30 days of copies;
   - lifecycle rules that delete `daily/` and `monthly/` objects after 40 days, as the
     [privacy policy](../legal/privacy-policy.md) says;
   - an access key that can list, read, write and delete objects in this bucket only.
3. **Database connection.** A connection string for the backend database that keeps one session
   open (the backup holds a snapshot while it dumps, which a transaction-pooled connection cannot do).
   A password with symbols such as `%`, `#` or `!` must be percent-encoded in it; a password of
   letters and digits avoids that.
4. **Repository secrets** (Settings > Secrets and variables > Actions):

   | Secret | Value |
   |---|---|
   | `BACKUP_DATABASE_URL` | The connection string from step 3 |
   | `BACKUP_AGE_RECIPIENT` | The public key from step 1 (`age1...`) |
   | `BACKUP_S3_ENDPOINT` | The bucket's S3-compatible endpoint URL |
   | `BACKUP_S3_BUCKET` | The bucket name |
   | `BACKUP_S3_ACCESS_KEY_ID`, `BACKUP_S3_SECRET_ACCESS_KEY` | The access key from step 2 |

5. Run the workflow once by hand (Actions > Weekly backup > Run workflow) and check a file appears
   under `daily/` (the folder kept its first name when the copies went from nightly to weekly, so the
   bucket's rules did not need to change). The first run of each month also copies its files to `monthly/`.

## Setup of the hourly photo clean-up (once per project)

The database starts it at seven minutes past every hour, and decides which files go. A small server function,
`supabase/functions/clear-photos`, removes them.

1. Apply the migrations. They make the schedule, and the token that only the database and the function's
   check know.
2. Deploy the function, with the platform's own sign-in check off: the function has the token checked instead. It
   needs no secrets of its own.
3. Put the function's address in the vault:
   `select vault.create_secret('<address of clear-photos>', 'photo_cleanup_url');`
4. Start it once with `select public.start_photo_cleanup();`. A few seconds later,
   `select status_code, content from net._http_response order by created desc limit 1;` shows 200 and how many
   files went.

## When a backup fails

A failed scheduled run opens an issue labelled `backup-failed`, or comments on the open one. The
run's log says which step failed: missing settings, the database unreachable, a test restore that
came back short (it names the tables), the upload, or the photo files:

- *No record and no note of a delete*: the database may have lost rows. Nothing was removed. Find out why
  before anything else.
- *Should have left more than a day ago*: the hourly clean-up is not working. Look at `cron.job_run_details`, then
  `net._http_response` (the last six hours) and the function's own log. Until it works again, photos stay on the
  server, encrypted. Nothing is lost.
- *Key is missing from the vault*: restore the keys (Restoring, step 4.5) from a backup that has them, within
  40 days.

Fix the cause and run the workflow by hand; close the issue once a run succeeds.

## Restoring

1. Download the copy you want from the bucket (newest under `daily/`, older under `monthly/`).
2. Decrypt it: `age -d -i nestbaby-backup-key.txt -o restore.dump nestbaby-<time>.dump.age`.
3. Look before you restore: `pg_restore --list restore.dump` lists what it holds.
4. **Whole database lost:**
   1. Switch the weekly backup off (Actions > Weekly backup > Disable workflow), so that it does not run
      half way through. Create a new backend project in an EU region.
   2. Apply every file in `supabase/migrations/`, in name order, from the repository as it was on
      the backup's date. The migrations, not the backup, bring back the access rules, the revoked
      grants on server-only tables and the sync service's role. Then set that role's password by
      hand, as the first migration says.
   3. Load only the backup's data, with triggers off so server-set times and authors stay as they
      were:
      `PGOPTIONS='-c session_replication_role=replica' pg_restore --data-only --exit-on-error -d "<new database URL>" restore.dump`
   4. Check row counts against the backup run's log line `source rows: ...`.
   5. Give the new vault the photo keys from the same run:
      `age -d -i nestbaby-backup-key.txt nestbaby-<time>.photo-keys.age | supabase/backup/restore-photo-keys.sh "<new database URL>"`.
      Do this before a phone connects, or the family gets a new key and older photos wait for this step.
   6. Set up the hourly photo clean-up in the new project (see above). Photos that still waited on the old server for
      the other parent are only on the phone that added them, and it does not send them again.
   7. Point the sync service at the new project and check that a test phone syncs, then point the
      app at it. Point the weekly job's settings at it too, switch the job on and run it by hand.

   `supabase/backup/test.sh` runs steps 2 to 5 on a local Postgres, so the path is tested on every
   change.
5. **One family's rows damaged:** restore into a scratch database, not the live one, and copy only
   that family's rows (filter every table by its `family_id`) into the live database. In the same
   transaction, switch off the trigger `entry_count_new` on `entry` before the copy and on again after it, or the
   daily limit refuses them; leave the other triggers on, for they keep deleted entries out. Have a second
   person review the script before it runs. If the family was deleted, restore its photo keys
   before its phones connect (step 4.5, which adds only keys whose `photo_key` row is there).
6. **Repeat the deletions.** A copy brings back accounts deleted after it was made. Before phones
   connect again, delete them again with `remove_account` (see
   [deleting an account](delete-an-account.md)): those asked for by email are in the mailbox. For
   those done in the app, compare the accounts in the old database with the restored ones while the old
   one can still be read. If it cannot, write to the restored accounts, say which day the copy is from,
   and offer to delete again.
7. Delete `restore.dump` when done: it is the families' data in readable form.

## Restore drill (every three months)

Restore the latest copy into a scratch database, compare the row counts with that run's log, and
note the date and result in a task report. An untested backup does not count.

`supabase/backup/drill.sh` does it on your own computer, which needs a local Postgres of the
backend's major version or newer and age 1.3 or newer. Download that run's `.dump.age` and
`.photo-keys.age` (step 1), copy the `source rows: ...` and `photo keys: N` lines from that run's
run log, then:

```bash
SOURCE_ROWS='<the line, without "source rows: ">' SOURCE_PHOTO_KEYS=<N> \
  supabase/backup/drill.sh nestbaby-<time>.dump.age nestbaby-backup-key.txt nestbaby-<time>.photo-keys.age
```

It builds a throwaway database from the migrations, loads the copy's data as step 4 does, compares
every table's count (a table missing from either side fails too), and restores the photo keys,
checking all N come back. It ends with `DRILL PASSED` or names the tables that
differ, and deletes the database and the decrypted copy either way. It does not copy photo files.
