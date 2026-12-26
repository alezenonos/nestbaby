# Design: bring in history from another app

| | |
|---|---|
| Date | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | Approved 2026-12-21 |
| Builds on | `2026-12-18-app-blueprint.md` (step 6, journey J9), report `2026-12-18-import-from-another-app.md` (the reader) |

## Why

The family has about 5,000 records in another app. Until they are here, nobody can stop using that app.

## Goals

- A parent picks the export file, sees what will come in, and confirms. Both parents then see it.
- Importing the same file again never makes duplicates.
- An import can be undone in one tap, and brought back.
- Nothing is lost silently: whatever does not come in is counted, with the reason.

## Non-goals

- Photos (step 7). Their file names are kept, so they attach later without importing again.
- The "Save a copy" export (step 6b).
- Sleep rows. They are counted as left out; importing the same file again after that feature exists
  adds them. Growth rows came in this way on 2026-12-22.

## Anti-goals

- A record that says something the file does not: an invented dose, amount or milk.
- An import that writes into any family but the importing parent's.

## What a parent sees

1. Family, "Bring in your history" opens the Import screen: how to export from the other app, a
   "Choose the file" button, and earlier imports, each with Undo or Bring back.
2. The file is read on the phone. A summary shows the baby's name in the file and here, counts per
   kind, how many are here already, what is left out and why, and photos mentioned.
3. If some bottles do not say which milk, the summary asks once: formula or expressed milk.
4. "Bring in 5,105 records" saves them and shows them in the Timeline and Memories at once. They
   upload in the background; the other parent sees them after the next sync.

Guests do not see the row (guest accounts design).

### Right after signing up (added 2026-12-25)

A parent without a family can start from the file: "Bring my baby from another app" reads it on the phone
and opens "Is this your baby?" with the name, birth date and sex it holds, all of which can be changed.
What the file does not say, or a birth date in the future, is left for the parent. Saving creates the family
as usual; once the phone has it, the same file's summary (step 2 above) opens, and after it the invite for the
other parent. Nothing is saved from the file before the parent agrees to the summary. The file is kept only in
memory: if the app closes in between, the parent chooses it again from the Family tab. A file is dropped as
soon as the parent goes back, creates the profile by hand, joins with a code or signs out.

## Row mapping

| In the file | Becomes |
|---|---|
| Bottle with one milk | One bottle, amount rounded to a whole ml |
| Bottle with both milks | Two bottles at the same time, one per milk |
| Bottle without an amount | A bottle that says "amount not recorded" |
| Breastfeed on both sides | Two sides of one feed, the second starting where the first ends |
| Breastfeed without a length | A breastfeed that says "length not recorded" |
| Solids | One entry naming every food, with no size or weight; without a food it says "food not recorded" |
| Nappy | The same kind, with colour and texture (the first the app knows, the file's own words are kept); a blowout is written in the note |
| Medicine | One entry per dose. The file's `DROP` is the app's drops. No dose in the file: "dose not recorded". A unit the app does not have: left out, with the reason |
| Temperature | To a tenth of a degree; outside what the form accepts (34 to 43 °C): left out, with the reason |
| Vaccine | One entry per vaccine |
| Growth | One entry for what was measured together, to the gram and the millimetre. A measurement outside what the form accepts, or a row in other units than kg and cm: left out, with the reason |
| First or milestone | A memory; its photo's file name is kept |

Notes on kinds that have no note in the app, photo names and meals are kept inside the entry and
survive an edit, but do not show yet.

## How it is stored

- **Identifier.** Each record's id is derived from the family's id, the file's row id and, for a row
  that becomes several records, its part. The same file gives the same ids on either parent's phone.
- **`import_batch` table** (`id`, `family_id`, `created_by`, `created_at`, `undone_at`), synced to
  every member. `import_id` on `entry` and `memory` points at it, tied to the same family.
- **Undo** sets `undone_at`. Entries and memories of an undone import are left out wherever the app
  reads them. **Bring back** clears it. Importing a file whose records belong to an undone import
  brings that import back, then adds only what is new.
- **Never overwrites.** An imported row is uploaded as "insert, or leave what is there". A record
  either parent changed keeps the change; one they deleted stays deleted (deletes win).
- **All or nothing on the phone.** One import is saved in one step, so closing the app halfway leaves
  either everything or nothing. It uploads in groups of rows, not one request per row; a row the
  server refuses is dropped on its own, without its group.
- **Family and baby** come from the signed-in parent, never from the file. If the parent signs out or
  changes family between the summary and the tap, nothing is saved.
- **Author.** The importing parent is stored as author. The app shows "another app" instead of a
  name, because the file's names cannot be shown to guests and do not match accounts.

## Approaches

| Approach | Trade-off |
|---|---|
| **On the phone, through normal sync (chosen)** | Works offline, no new server code beyond a table, and the usual access rules apply. The upload takes a while in the background |
| Upload the file and import on the server | Faster upload, but the private file leaves the phone and the server needs its own reader |
| Undo by deleting the records | No new table, but deletes win, so the same file could never be imported again |

The first was set in the blueprint, agreed 2026-12-18.

## Changes from the blueprint

- Importing again after undo brings the old import back, instead of moving its rows to the new one:
  one change to upload instead of thousands.
- No `source` column: a row with an `import_id` is imported.
- Undone records are kept, hidden, with no automatic removal yet. That belongs with account deletion.
- The photo folder is not asked for until photos exist (step 7).

## Records in both apps (added 2026-12-26)

A family that uses both apps for a while has the same feed in each. A new record of the file is a likely double when
the log has a record of the same kind at most 15 minutes away, which the file does not have itself, and:

| Kind | Also the same |
|---|---|
| Bottle | The milk, when the file says it |
| Breastfeed | The side |
| Nappy | Whether it was dirty |
| Medicine, vaccine, cream | The name, whatever its capitals |
| Temperature | The reading |
| Solids, growth | Nothing more |

Amounts may differ, as they are typed twice. Each record in the log answers for one in the file, the nearest in
time, so two feeds close together stay two.

The summary lists every likely double beside the record it looks like, ticked. Ticked ones are left out, and the end
says how many. Unticking one brings it in. Nothing in the log is changed, and the choice is not kept: choosing a file
again asks again, so a wrong one can be put right.

## Order of release

The database change first, then the sync configuration, then the app. An app with this change against
a database without it cannot upload an import.

## Known limits

- A mixed bottle counts as two feeds in that day's total.
- A record deleted in nestbaby and imported again shows until the next sync, then goes.
- Events logged in both apps are recognised only as "Records in both apps" says. Ones further apart, or with another
  medicine name, appear twice. Memories, allergies and conditions are not compared.
- An import made before 2026-12-26 may hold doubles. Undoing it and choosing the file again brings it back
  whole, doubles included.
- A row corrected in the other app after it was imported keeps its first version here, and a row
  deleted there stays here. Told to the human partner 2026-12-21.
- A file with records of more than one baby is refused: a family has one baby here, and the records
  would mix.
- If both parents bring in the same file before their phones have synced, the records belong to the
  import that reached the server first, and undoing the other one hides nothing. If that first import
  was undone, the records hide on both phones; choosing the file again brings them back.
- Recognising rows across two exports relies on the other app keeping its row ids; checked with one
  real export only.

## Change log

- 2026-12-26: likely doubles are pointed out and left out unless the parent unticks them.
- 2026-12-21: created and approved.
- 2026-12-22: growth rows come in (step 3 of `2026-12-21-growth-design.md`).
