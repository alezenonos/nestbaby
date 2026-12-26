# A photo on a dirty nappy, for the doctor

Approved by the owner on 2026-12-26 from sketches, "Build it as drawn".

## What a parent gets

- The nappy form has a small "Add a photo" button when the nappy is dirty. It asks for the nappy only, not the baby,
  and offers the phone's camera or a photo already on the phone. One photo per nappy.
- The photo stays covered: on the form, and on the nappy's own screen until a tap. The Timeline marks a nappy that has
  one, and its Nappies filter opens a list that shows each photo at once, newest first.
- A nappy photo can be deleted without the nappy. Deleting the nappy, or changing it to one that is not dirty, deletes
  the photo.
- When photos are over 30 days old (by the nappy's date) the Timeline asks whether they can go. "Keep them" asks again
  30 days later. Nothing is deleted without an answer, and there is no notification. Each parent is asked on their own
  phone.
- Red, pale or grey, and black after the first three days show "Call the doctor about this colour. Don't wait for the
  next visit."

## Who sees it, and where it goes

- Parents only. A guest neither adds a photo nor is told that there is one; the server refuses both.
- It takes the path of a memory's photo: encrypted on the phone, passed through the server, removed there once both
  parents have it.
- Never in memories, the album, prints or a saved copy, whose file is not encrypted. The app says so where it matters:
  when saving a copy and when signing out.
- A photo taken in the app goes into the app's cache, not the gallery, and is deleted there once it is saved or given
  up, at sign-out, and after a day if the app was stopped in between.
- No photo for a rash (that would be the baby's skin) and no button that sends a photo.

## How

One pipeline for both. `photo.memory_id` may be empty and `photo.entry_id` is new; exactly one is set. The access rules,
keys, file store and hand-over do not change, nor does the sync filter. An entry takes one photo, a memory three. On the
phone, photos are looked up by the id of what they are on, so whatever goes through the memories never meets a nappy's.

The server, not only the app, takes the photo off a nappy that is not dirty after all: a guest may correct one they
logged. The app asks for the family's key before it opens the camera, as a photo it takes has no other copy until it
is saved.

**Order of release.** The migration goes live first: an app with this change names `entry_id` when it adds any photo.
Then both phones update before a nappy photo is added: an older app cannot read a photo
that is not on a memory, and closes.
