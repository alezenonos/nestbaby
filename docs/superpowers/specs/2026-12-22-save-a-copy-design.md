# Design: save a copy

| | |
|---|---|
| Date | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | What it does: approved 2026-12-19. The file's columns and how a copy comes back: the author's calls, left to this design by the blueprint |
| Builds on | `2026-12-18-app-blueprint.md` (step 6b, journey J12), `2026-12-21-import-design.md` |

## Why

A family's records are theirs. They can keep them outside the app, open them in a spreadsheet, take them
to another app, and put them back if they are lost.

## What a parent sees

1. Family, "Save a copy" says what is in the file and that anyone who has it can read it.
   It says how many photos there are, how many are new and about how large they are, and to put the file off
   this phone.
2. The phone's own save screen asks where it goes. The app needs no cloud account and no permission.
3. "Copy saved" with how many records and photos, "Saved, but only on this phone" (see "The reminder"),
   or that it could not be saved there. A new file that failed halfway is
   deleted, so it cannot pass for a backup. An older file picked to be replaced is never deleted; the
   parent is told it may be damaged.
4. To put records back: "Bring in your history", choose the .zip file. The same summary, confirmation and
   undo as for another app's file.

Either parent can do it. Guests cannot (guest accounts design).

## The file

`nestbaby-copy-2026-12-22.zip`, not encrypted, with:

- `entries.csv`: Date, Time, Kind, Detail, Amount, Note, Logged by, Baby, Time zone, then for bringing
  it back: Record id, Record type, Moment, Ended, Data.
- `memories.csv`: Date, Title, Note, Written by, Photos (file names), Baby, then Record id, Data.
- `photos/`: each memory's photos in full size, named by the memory's day and the photo's id.
- `read-me.txt`: whose log it is, what the columns mean, how to put it back.

The first columns are for people. `Data` holds the record exactly as stored, so nothing is lost by
rounding or wording, and a kind of record this version cannot read is still in the file. Date and Time
are on the clock of the place where the entry was logged.

A cell that a spreadsheet would run as a formula starts with an apostrophe instead: a guest can type
into the log, and a parent opens the file.

It holds what is on this phone. Records hidden by undoing an import are not in it.

## Bringing a copy back

- A record the family still has stays as it is, even if it changed since.
- Any other record gets a new id, derived from the family and the old id: the same each time, so
  bringing the copy in twice adds nothing. The old id cannot be used again: the server never takes back
  the id of a deleted record, and another family may still have it.
- Family, baby and author are the signed-in parent's, never the file's (C5). As with any import, the
  records say "Another app": the names in the file must not reach guests. Changed
  2026-12-23 (issue 106): when exactly one member of the family has the name in "Logged by", the entry
  keeps that member's id (never the name) and shows who it was; guests still read "Family". Memories
  still say "Another app".
- A breastfeed that was still being timed is left out, so its timer does not start again.
- Whatever cannot be read, or the server would refuse, is counted in the summary.

## The reminder

Approved by the owner on 2026-12-26, from sketches. Photos live only on the parents' phones, so they are lost with
a phone unless a copy holds them.

- A card above the memories says how many new photos are only on this phone, or on both parents' phones. "Save a copy"
  opens that screen; "Not now" hides the card for a week. There is no notification, and guests never see it.
- The card shows once a week at most: a copy hides it for a week too, even when a photo is added the next day.
- The Family tab's "Save a copy" row says how many photos are in no copy, also in the weeks the card is hidden.
- A photo counts on the phone of the parent who added it. One added by a parent who left counts for the other.
  Only photos a copy would hold count: the full picture is here, and its memory is on show. Nappy photos never do.
- The last copy counts, not the ones before: the parent is told that older copies can go, unless this one is
  without a photo, or a memory names one that is not in the app (its records were brought back, its photos were not).
- A copy saved on the phone itself counts for nothing, and the screen says why. The app knows it by the address of the
  place: the phone's own storage (memory cards too), downloads and media. Any other place counts.
- Which photos are in a copy is kept on this phone only, for as long as the photos: when the server ends a session both
  stay for the same parent, and signing out or leaving the family removes both. If saving over an older copy fails, that
  copy may be damaged, so it counts no more.

## Approaches

| Approach | Trade-off |
|---|---|
| **Readable columns and the exact record side by side (chosen)** | Good in a spreadsheet and lossless on the way back. Editing the readable columns changes nothing when it is brought back; the read-me says so |
| Readable columns only, read back from those | Edits would come back, but every wording becomes a file format, and details without a column are lost |
| The other app's columns | Apps that read its files could read ours, but it has no place for some of our records |

## Known limits

- Photos come back in a second step, once the records are here: the app takes them out of the same `.zip` file
  (since 2026-12-26; before that a parent had to unzip it and choose its `photos` folder, which still works). A
  memory that is still here gets back the photos this phone lost, found by the id in the file's name.
- While photos are taken out, the phone needs free space for the whole file a second time: it may be in the cloud, and
  a zip file is read from its end, so it is copied to the app's cache first. That copy and one photo at a time are not
  encrypted. They are deleted when the parent is done or leaves, and at the app's next start if it was stopped.
- A full photo that is not on the phone is fetched first. One that cannot be is left out, and the app says so.
- A copy brought into a family whose phone has not yet received the other parent's latest records can
  bring in a second one of those.
- A record that was brought back, then deleted, does not come back a second time.
- In another family, records first imported from the other app and restored from a copy are not
  recognised when that app's own file is chosen there too.
- A table over 20 MB is not read back, the same limit as for another app's file. That is about ten
  years of entries at 15 a day.
- The baby's profile (birth date, girl or boy) is in the read-me only.

- The app sees that a cloud drive took the file, not that it finished sending it or that it is still there. The screen
  says to look.
- A new phone does not know of copies saved before, so photos brought back from one are counted as new until the
  next copy.
- The size is an estimate: a photo that is not on this phone yet is taken to be as large as the others.

## Change log

- 2026-12-22: created.
- 2026-12-23: photos are in the file.
- 2026-12-26: the reminder.
