# Design: photos on memories

| | |
|---|---|
| Created | 2026-12-23 |
| Status | Approved by the human partner on 2026-12-23 |
| Builds on | `2026-12-18-app-blueprint.md` (step 7, journey J10), `2026-12-18-product-scope.md` (principles 7, 8, 10, 11), `2026-12-20-guest-accounts-design.md`, `2026-12-21-import-design.md` (photo names) |

## Why

A memory without its picture is half a memory, and the first family has photos in another app that it
must not lose. Photos are also the most private thing the app will hold.

## Goals

- A parent adds a photo to a memory in two taps; the other parent sees it.
- It works without signal: the photo shows at once and uploads later.
- Photos saved from the other app attach to the imported memories by file name, without a second import.
- A parent with a new phone signs in and sees every photo.
- Guests, other families and removed parents get neither photos nor keys.
- A photo is never lost because one service or one phone was (weaker while the backup is postponed, see Backup).

## Non-goals

- Video, photo editing, albums, sharing a photo out of the app.
- Photos on entries such as nappies. Their names stay saved with the entry.
- Keeping the original file. The original stays in the parent's gallery.

## Anti-goals

- Telling parents that only they can open their photos. Whoever runs the server could.
- A photo that carries the place it was taken.
- A recovery code a tired parent has to keep.

## What a parent sees

- **Memory form:** a row of photos with "+ Add photo", which opens the phone's own photo picker. The app
  asks for no photo permission. Up to 5 photos per memory; a photo can be taken off again.
- **Memories list:** the first photo across the top of the card. "Waiting to upload" until it is stored.
- **A memory:** all its photos; a tap opens one full screen.
- **Not here yet:** a photo whose file has not arrived shows a plain placeholder, never an error.
- **Import screen:** "Add saved photos" asks for a folder, then shows how many were found and which are
  missing, and adds them after a tap. Choosing the folder again skips photos already added.
- **Deleting** a photo, or its memory, removes it for both parents.

## The key

| Approach | Trade-off |
|---|---|
| **The server keeps the family's key (chosen by the human partner, 2026-12-22)** | Sign in and the photos open; nothing to write down. Whoever runs the server could open them, as is true of the log |
| Only the phones have it | Nobody else can open them. Every new phone needs an approval or a recovery code, and losing both phones and the code loses the photos |

How it works:

1. The phone makes a random key for each photo and encrypts the photo with it.
2. It encrypts that photo key with the family's key and stores the result on the photo's record.
3. The family's key is made by the server on first use and kept in the database's vault: encrypted at
   rest, apart from the files, and handed only to an active parent who asks.
4. On the phone the family's key is stored encrypted under a key in the hardware-backed key storage
   (principle 8), and cleared on sign-out or removal.
5. When a parent is removed or leaves, the key is retired: it still opens older photos, and new photos
   use a new key, also when their phone asks for the key at that very moment. The server also refuses that
   person the files and the keys.
6. A key whose secret is missing after a restore is retired and replaced, so new photos can still be added.

Because only the small photo keys are encrypted with the family's key, moving to phones-only keys later
means encrypting those again, not uploading the photos again.

## How it is stored

- **`photo`** (`id`, `family_id`, `memory_id`, `key_id`, `locked_key`, `source_name`, `author_id`,
  `created_at`), synced to parents only. A photo is added or removed, never changed. Deletes win, also when
  a photo arrives for a memory the other parent deleted.
- **`photo_key`** (`id`, `family_id`, `created_at`, `retired_at`), server only. The secret is in the vault.
- **Files** in a private store in the same EU region as the database: `<family>/<photo>/small` for lists
  and `<family>/<photo>/full`. A file is accepted and served only while its photo's record exists, so the
  record is always uploaded first, and a deleted photo cannot be read from that moment.
- **Phones never delete or replace stored files.** The nightly job removes files whose record is gone, when
  the database has a note of the delete (`deleted_photo`). This
  covers deleted photos, memories, families and accounts in one place.
- **On the phone:** small copies of every photo are downloaded in the background; the full one when it is
  first opened, then kept. They sit in the app's private storage, are left out of platform backups, and are
  cleared with the rest of the family's data.

## Backup

**Postponed on 2026-12-23** by the human partner: parents may not want their photos backed up. The script stays,
with copying switched off; it may come back as a choice for each family. Only the clean-up of deleted photos
and the backup of the families' keys run.

Today's nightly backup holds neither files nor usable keys. It gains:

- a copy of each new encrypted file, in the backup store, under a prefix the 40-day expiry rule does not
  touch (otherwise a photo would vanish from the backup 40 days after it was added);
- the families' keys, encrypted for the same private key and next to the database backup, so photos open
  again in a new project;
- removal of a file's backup copy 40 days after the delete;
- a check that a sample file from the backup opens with the key from the backup (added with the app part,
  which fixes the file format).

Photos do not reach the family's phones before this runs.

## The author's calls, for the human partner to check

- Up to 5 photos per memory. The app holds this limit, not the server, so two parents adding at the same
  time are never refused.
- Two sizes: at most 2,048 pixels on the long side, and a small one of at most 960, sharp
  enough across a card. Both are drawn afresh, which drops the location and other hidden details. About
  half a megabyte per photo is an estimate.
- No video. No photos on nappies for now.
- Stay on the free plan (1 GB of files) and look again when 700 MB is used.
- The privacy policy, its version, and "Save a copy" change before photos are released.

## Left to the builder

File format details, retry timing, wording of small texts, the picker's fallback on older phones.

## Build order

1. **Server:** tables, keys, file rules, sync filter, access tests.
2. **Backup:** files and keys, clean-up of files without a record.
3. **App:** add, see and remove photos; a two-phone test.
4. **Saved photos:** attach a folder to imported memories.
5. **Policy:** the policy pages and version, merged with the first app release that has photos.

## Known limits

- A removed parent's phone clears its copies when it next connects. A screenshot cannot be taken back.
- A photo added without signal in the moment before the other parent is removed still uses the old key.
  The server keeps the files from the removed parent all the same.
- The file store's delivery network keeps a copy of each file a person opened, for that person's sign-in only, until
  the sign-in token runs out. The app never asks for that copy. Someone who builds the request by hand could still
  get a file they had already opened, for that long, after it was deleted or they were removed.
- A deleted photo's file stays in the store until the next night, unreadable to phones.
- Without a photo backup, only the parents' phones have a photo if the store loses it: in full on the phone that
  added it and where it was opened, else the small copy. No phone sends it back by itself, and signing out,
  removing the app or changing phones clears its copies.
- Photos upload while the app is open. One added without signal waits for the next time it is opened with
  signal.
- A phone that has never had the family's key needs signal once before its first photo.

## Change log

- 2026-12-23: created and approved.
- 2026-12-23: backup part built; the sample-file check moves to the app part.
- 2026-12-23: app part built. The small copy is 960 pixels, not 480, which looked soft across a card. The
  backup's sample-file check gets its own change.
- 2026-12-23: the backup of photo files postponed (human partner); see Backup.
