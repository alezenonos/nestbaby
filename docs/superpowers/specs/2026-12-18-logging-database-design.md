# Logging part 2: entries in the phone's database

Status: draft for approval, 2026-12-18. It follows
[the forms and Entry screen design](2026-12-18-logging-forms-and-entry-design.md) (part 1, merged)
and builds on the merged sync proof.

## Why

Part 1 gave every kind of entry a form and an Entry screen, but entries live in memory: they are
lost when the app closes and the other parent never sees them. Part 2 keeps them in the phone's
database, so they survive closing the app, can be logged without a connection, and reach the
other parent's phone through sync.

## Goals

- Every add, edit and delete from the forms and the Entry screen is saved in the phone's
  database (table `entry`) and syncs to the family.
- Today, Timeline and the Entry screen show what is in the database, including entries the
  other parent logged, and update by themselves when a change arrives.
- "Logged by" and "Last changed by" show family members' names.
- **Each phone shows every time on its own clock** (decided by Alexandros 2026-12-18): a dose
  given at 14:00 in Cyprus shows as 13:00 on a phone set to London time.
- A change the server refuses is not lost without a word: the app says it could not be saved.

## Non-goals

- Sign-in, family setup and the opening screen: the accounts work builds them.
- Showing whether the phone is online or how many changes wait to upload (later).
- Memories, reminders, import, photos.
- Changing what the forms ask or how screens look, beyond the refusal message.

## Anti-goals

- A medicine dose, unit or time that reads differently from what was entered (assurance
  critical instance C3).
- An entry saved under the wrong family or child (C1).
- A phone able to claim someone else logged or changed an entry.

## Constraints

- The phone's database and its sync come from the sync proof: `Backend.database`, local table
  `entry` with every column stored as text, ids made on the phone, `details` as a JSON object.
  Changes are uploaded by the sync proof's uploader, which already reports refusals
  (`Backend.rejectedChanges`).
- The server fills in `created_at`, `updated_at` and `author_id` and keeps `author_id` on edits.
  Applied migrations are never edited; a new one is applied to the live project only with
  Alexandros's OK.
- The family, child and signed-in user come from the accounts work, through a small interface
  this work defines (below). Until a family exists there is nothing to log into.
- Without backend settings (screenshot tests, fresh clones) the app keeps opening the sample
  draft, matching the accounts work's rule.
- Project rules: test first, Kover 80%, PIT 90%, screenshot tests for screens, every claim in
  the report gets a status and evidence class.

## Approaches

1. **A database-backed store behind the existing `EntryStore` (picked).** A new
   `DatabaseEntryStore` writes with SQL to the local `entry` table and builds the `Logbook` from
   a watched query. A pure, unit-tested converter turns an `Entry` into a row and back. Screens
   do not change, since part 1 put them behind `EntryStore` for exactly this.
2. **Keep the in-memory store and copy it to the database.** Two copies of the truth that can
   disagree, and changes from the other phone would have to be merged into memory. Rejected.
3. **A separate local database next to the sync one.** Then something else must move data into
   the synced tables; it duplicates the sync proof's work. Rejected.

## Design

### What the store needs from the accounts work

`logbook/LogContext.kt` (agreed with the accounts thread, which adapts its `FamilyView` to it):

```kotlin
interface LogContext {
    val authorId: String      // signed-in user
    val familyId: String
    val childId: String
    fun nameOf(userId: String): String   // display name; unknown ids give "Someone"
}
```

The store takes a `Flow<LogContext?>`. While it is null the book is empty and writes are refused
(they cannot happen: the screens are not reachable before a family exists).

### Rows and entries

One converter, unit tested per entry kind with expected values written from this table:

| Kind | `type` | `details` |
|---|---|---|
| Bottle | bottle | `{"ml": 120, "milk": "formula"}` (+ `"note"` when not blank, + `"brand"` and `"variation"` when given; see the 2026-12-19 formula brands design) |
| Breastfeed | breastfeed | `{"side": "left", "minutes": 12}` |
| Solids | solids | `{"food": "Banana"}` (+ `"size"`: taste, little, half or all, + `"grams"`, each when given, + `"marks"` for the foods somebody marked: `[{"food": "Egg", "taste": "loved", "reaction": "Red cheeks"}]`, with taste loved, ok or not_keen; a blank reaction is one without words) |
| Nappy | nappy | `{"kind": "wet", "rash": false}` (+ `"note"`; when dirty and given, + `"texture"`: runny, mushy, soft, firm, pebbly or slimy, + `"colour"`: yellow, brown, green, black, red or grey) |
| Medicine | medicine | `{"name": "Calpol", "amount": "2.5", "unit": "ml"}` |
| Temperature | temperature | `{"tenths": 379}` |
| Vaccine | vaccine | `{"name": "MMR"}` |
| Growth | growth | `{"grams": 5240, "length_mm": 580, "head_mm": 385}`, any of them left out when not measured |

- The medicine `amount` is stored exactly as the form produced it (text), never as a number, so
  "2.5" cannot come back as "2.50" or "2,5".
- `occurred_at` is the moment, in UTC (ISO-8601 with `Z`); `time_zone` is the phone's zone id
  when the entry was logged or last edited (for example `Asia/Nicosia`). Reading converts the
  moment to the phone's current zone. `ended_at` stays empty (my call: breastfeed minutes live in
  `details`; the feed timer can set `ended_at` later if it needs to).
- Enum values are stored as lower-case words, not positions, so reordering an enum never changes
  saved data.
- A row the converter cannot read (an unknown type, a missing field, from a newer app version) is
  left out of the book and counted, never shown wrongly and never crashing the list (my call).

### Who logged and who changed

- New migration adds `entry.updated_by uuid` and sets it in `set_record_times` from the signed-in
  user on every insert and update, so a phone cannot set it. A new trigger function or a
  replacement of `set_record_times` with `create or replace` in the new migration; the existing
  migration is not edited. `memory` gets the same column for later (my call: same trigger, one
  change).
- `updated_by` is added to `entry` in `SyncedTables.kt`; `SyncedTablesTest` checks it against the
  migrations. The sync config reads `SELECT *`, so it needs no change.
- On screen: `by = nameOf(author_id)` (the signed-in parent's own entries keep showing "You", as
  today, so their own screenshots do not change; my call), `changedBy = nameOf(updated_by)` when `updated_at` is later
  than `created_at`, otherwise none. "Last changed by" still shows only when it differs from the
  author (part 1's rule).
- Rows already on the server have no `updated_by`; the migration does not guess one. An empty
  `updated_by` shows no "Last changed by" (my call: never show a name we don't know).
- Until the server has seen a change, the phone shows the local values: a new entry shows the
  signed-in parent as author; an edit shows them as last changer.

### Writes

- Add: `INSERT` with the phone-made id, family, child, author (the server overwrites author with
  the signed-in user anyway), type, times and details.
- Edit: `UPDATE` of type, times and details only. Family, child and author never change.
- Delete: `DELETE` by id. The server's "deletes win" rule already covers a late edit from the
  other phone.
- Writes run on a coroutine scope the store is given, so the forms stay as they are (they call
  `add`, `update`, `delete` and close).

### When the server refuses a change

`Backend.rejectedChanges` already reports refused uploads; the phone drops the change and the
next download puts the server's version back. The app shows a short message (snackbar):
"A change couldn't be saved. It has been undone on this phone." Only for table `entry`.

### Wiring

The store, converter, migration and their tests do not wait for the accounts app. The running app
switches to the database store in whichever change lands second (this one or the accounts app
side): until a `LogContext` source exists, the app keeps the sample draft. Device and two-phone
tests build a `LogContext` straight from the sync proof's test accounts and their family.

- `NestBabyApp` takes an `EntryStore`. With backend settings, `MainActivity` builds the
  `Backend` once and passes a `DatabaseEntryStore`; without, the sample `InMemoryEntryStore` as
  today.
- Part 1's rotation `Saver` for the in-memory logbook goes for the database store: the database
  outlives rotation. The sample store keeps it.
- The accounts work owns `ui/AppRoot.kt` and the opening screens; this work changes
  `NestBabyApp`'s store wiring only.

### Small fixes carried from part 1

- `parseAmount` accepts only `0-9` digits (`\d` also matches other scripts' digits).
- A device test that a half-filled form survives rotation.

## Testing

- Converter: one test per kind, both directions, values from the table above; unknown type and
  missing field are skipped. Time zone: a row at `12:00Z` reads as 14:00 on `Asia/Nicosia` and
  12:00 on `Europe/London` (winter), values worked out by hand.
- Store logic against a fake database seam (unit, JVM); the real `PowerSyncDatabase` in a device
  test: add, edit, delete, and a book update after each.
- Migration: backend schema tests check `updated_by` is set from the signed-in user on insert and
  update, and that a value sent by the phone is ignored.
- Two-phone test (extends the sync proof's): an entry logged on phone A appears on phone B with
  A's name, and B's edit shows "Last changed by" B on A.
- Screenshots unchanged except the refusal message.

### Both parents editing one entry offline

The approved sync design says the last change the server receives wins, column by column. Edits
send only changed columns, so one parent changing the time and the other the dose both survive.
Two edits to the same entry's `details` (for example both change the dose) keep the later one.
**Open for Alexandros**, because assurance item C4 says sync must never silently overwrite. See
"Needs Alexandros".

### Evidence that may be blocked

Device and two-phone tests run against the hosted project. They need the `updated_by` migration
and the accounts migration (for `display_name`) applied live. Until then those tests are written
and marked BLOCKED in the report, and the evidence is the local schema tests (ISOLATED).

## Left to the builder

- Exact SQL text, class names inside the store, and how the fake database seam is shaped.
- Snackbar placement and wording polish within the sentence above.

## Needs Alexandros

- Approval of this design.
- Whether "later edit wins" for two edits to the same entry is acceptable for now (C4 marked
  PARTIAL), or the phone must tell a parent their edit was replaced.
- OK before the `updated_by` migration is applied to the live project.
