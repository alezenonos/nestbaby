# Nightly backup: setup and restore

| | |
|---|---|
| Created | 2026-12-20 |
| Last edited | 2026-12-23 |

The backend database is copied every night by `.github/workflows/backup.yml`, which runs
`supabase/backup/backup.sh`. Each copy is checked by restoring it into a throwaway database before
it is kept, then encrypted for the owner's public key and uploaded to EU object storage. Only the
holder of the private key can read a copy. This runbook names no services; the chosen ones are
recorded outside the repository.

What a copy holds: every table in `public` (families, members, babies, entries, memories,
invitations, photo records) and `auth` (accounts). The families' photo keys are in a second file of the
same night, `nestbaby-<time>.photo-keys.age`, encrypted for the same public key.

**Photo files are not copied for now** (the owner's decision, 2026-12-23): if the photo store is lost,
the copies on the parents' phones are all there is, and no phone sends them back by itself. Ask parents not to
sign out or remove the app, and to save a copy (Family tab). The same nightly run still removes the files of deleted photos from the store, with
`supabase/backup/photos.sh`. To turn copying on, set `PHOTOS_COPIES: "on"` for that step in
`.github/workflows/backup.yml` and change the privacy policy first. It then copies each file under `photos/`,
still encrypted by the phones, and removes a copy 40 days after the photo was deleted. The script removes a file
only when the database holds a note that the photo was deleted (`deleted_photo`).

## Setup (once)

1. **Key pair.** On your own computer, with age 1.3 or newer, run
   `age-keygen -pq -o nestbaby-backup-key.txt` (a post-quantum key, so copies kept for a year stay
   safe against future computers; a classic key from plain `age-keygen` also works). The line
   starting `age1` that it prints is the public key. Keep the file, which holds the private key, in two
   places offline (for example a password manager and a USB stick). Never put it in the repository,
   in CI or in the storage account. Without it the backups cannot be read by anyone, including you.
2. **Storage.** A bucket that keeps data in the EU only, with:
   - a lock rule that refuses deletes and overwrites for 30 days, so a leaked key cannot erase
     the last 30 days of copies. It does not protect a photo's copy that is older than that: someone with
     all the repository secrets could delete those from both stores;
   - lifecycle rules that delete `daily/` and `monthly/` objects after 40 days, as the
     [privacy policy](../legal/privacy-policy.md) says. **No such rule for `photos/`**,
     or every photo would leave the backup 40 days after it was added;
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
   | `PHOTOS_S3_ENDPOINT`, `PHOTOS_S3_REGION` | The photo store's S3-compatible endpoint URL and region |
   | `PHOTOS_S3_ACCESS_KEY_ID`, `PHOTOS_S3_SECRET_ACCESS_KEY` | A server-side access key of the photo store |

   The photo settings are needed before a release with photos: without them the files of deleted photos stay in
   the store, which the privacy policy says they do not. Until then the run only warns.
   The photo store's access key can read and delete every stored file, so it belongs in these secrets only.

5. Run the workflow once by hand (Actions > Nightly backup > Run workflow) and check a file appears
   under `daily/`.

## When a backup fails

A failed scheduled run opens an issue labelled `backup-failed`, or comments on the open one. The
run's log says which step failed: missing settings, the database unreachable, a test restore that
came back short (it names the tables), the upload, or the photo files:

- *No record and no note of a delete*: the database may have lost rows. Nothing was removed. Find out why
  before anything else.
- *Missing from the store* (only with copying on): the store lost files that the backup still has. Copy those
  back (Restoring, step 4.6).
- *Key is missing from the vault*: restore the keys (Restoring, step 4.5) from a backup that has them, within
  40 days.

Fix the cause and run the workflow by hand; close the issue once a run succeeds.

## Restoring

1. Download the copy you want from the bucket (newest under `daily/`, older under `monthly/`).
2. Decrypt it: `age -d -i nestbaby-backup-key.txt -o restore.dump nestbaby-<time>.dump.age`.
3. Look before you restore: `pg_restore --list restore.dump` lists what it holds.
4. **Whole database lost:**
   1. Switch the nightly backup off (Actions > Nightly backup > Disable workflow), so that it does not run
      half way through. Create a new backend project in an EU region.
   2. Apply every file in `supabase/migrations/`, in name order, from the repository as it was on
      the backup's date. The migrations, not the backup, bring back the access rules, the revoked
      grants on server-only tables and the sync service's role. Then set that role's password by
      hand, as the first migration says.
   3. Load only the backup's data, with triggers off so server-set times and authors stay as they
      were:
      `PGOPTIONS='-c session_replication_role=replica' pg_restore --data-only --exit-on-error -d "<new database URL>" restore.dump`
   4. Check row counts against the backup run's log line `source rows: ...`.
   5. Give the new vault the photo keys from the same night:
      `age -d -i nestbaby-backup-key.txt nestbaby-<time>.photo-keys.age | supabase/backup/restore-photo-keys.sh "<new database URL>"`.
      Do this before a phone connects, or the family gets a new key and older photos wait for this step.
   6. If photo files were copied: copy them into the new project's `photos` bucket under the same names, without the
      leading `photos/`: download them with `aws s3 sync "s3://<backup bucket>/photos" photos --endpoint-url <backup endpoint>`,
      then upload them with `aws s3 sync photos s3://photos --endpoint-url <photo store endpoint> --content-type application/octet-stream`
      and that store's access key. Do not run the nightly job before this is done.
   7. Point the sync service at the new project and check that a test phone syncs, then point the
      app at it. Point the nightly job's settings at it too, switch the job on and run it by hand.

   `supabase/backup/test.sh` runs steps 2 to 5 on a local Postgres, so the path is tested on every
   change.
5. **One family's rows damaged:** restore into a scratch database, not the live one, and copy only
   that family's rows (filter every table by its `family_id`) into the live database. Have a second
   person review the script before it runs. If the family was deleted, its photos need two more steps
   before its phones connect: restore the keys (step 4.5, which adds only keys whose `photo_key` row is there), and copy
   `photos/<family id>/` back into the store (step 4.6).
6. **Repeat the deletions.** A copy brings back accounts deleted after it was made. Before phones
   connect again, delete them again with `remove_account` (see
   [deleting an account](delete-an-account.md)): those asked for by email are in the mailbox. For
   those done in the app, compare the accounts in the old database with the restored ones while the old
   one can still be read. If it cannot, write to the restored accounts, say which day the copy is from,
   and offer to delete again.
7. Delete `restore.dump` when done: it is the families' data in readable form.

## Restore drill (every three months)

Restore the latest copy into a scratch database, compare the row counts with that night's log, and
note the date and result in a task report. An untested backup does not count.

`supabase/backup/drill.sh` does it on your own computer, which needs a local Postgres of the
backend's major version or newer and age 1.3 or newer. Download that night's `.dump.age` and
`.photo-keys.age` (step 1), copy the `source rows: ...` and `photo keys: N` lines from that night's
run log, then:

```bash
SOURCE_ROWS='<the line, without "source rows: ">' SOURCE_PHOTO_KEYS=<N> \
  supabase/backup/drill.sh nestbaby-<time>.dump.age nestbaby-backup-key.txt nestbaby-<time>.photo-keys.age
```

It builds a throwaway database from the migrations, loads the copy's data as step 4 does, compares
every table's count (a table missing from either side fails too), and restores the photo keys,
checking all N come back. It ends with `DRILL PASSED` or names the tables that
differ, and deletes the database and the decrypted copy either way. It does not copy photo files.
