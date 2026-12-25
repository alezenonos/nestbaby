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
- Guests, other families and removed parents get neither photos nor keys.
- The server holds a photo no longer than it takes to reach the other parent (see Passing through).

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
  asks for no photo permission. Up to 3 photos per memory, the first one large; a photo can be taken off again.
- **Memories list:** the first photo across the top of the card. "Waiting to upload" until it is stored;
  nothing while there is no other parent to send it to.
- **A memory:** all its photos; a tap opens one full screen.
- **Not here yet:** a photo whose file has not arrived shows a plain placeholder, never an error. If the server no
  longer has it either, or there is no other parent it could come from, the memory's page says how a saved copy brings it back.
- **Signing out** says how many photos leave the phone and may not come back, and to save a copy first.
- **When the server ends the sign-in** (after a password change on another phone, for example) nobody was warned, so
  the encrypted photos stay on the phone until the same parent signs in again. Another parent signing in removes them.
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
- **Phones never delete or replace stored files.** The hourly clean-up removes files whose record is gone, when
  the database has a note of the delete (`deleted_photo`), and those of photos that every parent has. This
  covers deleted photos, memories, families and accounts in one place.
- **On the phone:** both copies of every photo are downloaded in the background, the small ones first. They sit in the app's private storage, are left out of platform backups, and are
  cleared with the rest of the family's data.

## Passing through

Decided by the human partner on 2026-12-23: we do not want to keep babies' photos, so the server is a letterbox, not
an album.

1. A phone uploads a photo only when the family has another active parent. Until then it waits on the phone.
2. The other parent's phone fetches the photo in full, in the background, and tells the server it has it
   (`photo_received`). So does the phone that added it, after the upload.
3. Every hour the server marks the photos that every active parent has (`photo.delivered_at`, synced to the
   phones) and removes their files. From then on the files can be neither read nor uploaded again.
4. The photo's record and its locked key stay, so the photo still opens on the phones.

What follows from it:

- The phones have the only copies. A new phone, or one where the parent signed out, starts without the photos handed
  over earlier. "Save a copy" is how they come back, so bringing a copy back also adds photos
  to memories that are still in the log: the id in the file's name says which photo it is.
- There is no backup of photo files. The families' keys are still in the weekly backup (nightly until 2026-12-25).
- The app warns before a sign-out that clears photos only this phone may have.
- A guest's phone counts for nothing here: guests get no photos.
- When a parent leaves, the remaining one is "every parent": what their account confirmed goes at the next hour.
- Sending photos again from one phone to a parent's new phone is left out for now.

Alternatives: keep the files and back them up (more than we want to hold); send them phone to phone without a server
(both apps must be open at the same time).

## Limits

Set by the human partner on 2026-12-23. The server holds both, so an app that was tampered with cannot pass them.

- **Three photos per memory**, one of them the main photo: the one added first.
  - Two parents who add at the same time can go over it. The photos that arrive last are refused, and that parent
    reads that the photo was not added and that the picture is still where they picked it from.
  - Photos of a saved folder that do not fit are counted on the screen as left out. The folder keeps them.
- **200 MB per family on the server at once** (50 MB until 2026-12-25), about 40 photos on their way. A file over it stays on the phone as
  "Waiting to upload" and is tried again, at least every ten minutes while the app is open. Room comes as the other
  parent's phone gets the photos. The last file that fits may go up to 10 MB over.

## The author's calls, for the human partner to check

- Two sizes: the size the camera took it (the human partner's choice of 2026-12-25, so that memories print sharp at a
  print studio; it was at most 2,048 pixels), and a small one of at most 960 pixels on the long side, sharp enough
  across a card. Both are drawn afresh, which drops the location and other hidden details. Photos over 6,000 pixels
  are made smaller, for they would not fit in the memory of many phones; the cameras' usual 12 and 24 megapixels
  stay whole. Three to five megabytes per photo is an estimate.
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
- A deleted photo's file stays in the store for up to an hour, unreadable to phones.
- Photos upload while the app is open. One added without signal waits for the next time it is opened with
  signal.
- A phone that has never had the family's key needs signal once before its first photo.

## Change log

- 2026-12-23: created and approved.
- 2026-12-23: backup part built; the sample-file check moves to the app part.
- 2026-12-23: app part built. The small copy is 960 pixels, not 480, which looked soft across a card. The
  backup's sample-file check gets its own change.
- 2026-12-23: the backup of photo files postponed (human partner).
- 2026-12-23: photos only pass through the server (human partner); see Passing through. Server and app parts
  built.
