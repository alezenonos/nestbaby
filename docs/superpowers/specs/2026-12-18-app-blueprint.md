# nestbaby app blueprint

| | |
|---|---|
| Created | 2026-12-18 |
| Last edited | 2026-12-23 |
| Status | Approved by the human partner on 2026-12-18 |
| Builds on | `2026-12-18-product-scope.md`, `2026-12-18-sync-design.md`, `2026-12-18-food-catalogue-design.md` |

## Purpose

One page that every later change is checked against: the order things are built in, the journeys a
parent takes through the app, the screens and how they connect, and how the parts fit together.
Like the other specs it names no products, vendors or technologies.

It is a map, not a detailed design. Reminders, import and photos each get their own design document
when they are about to be built; this page fixes only what those designs must fit into.

## Why

The scope and the sync design say what the app does and how data moves. Since they were written, two
things were pulled forward (feed and nappy reminders, and bringing in history from another app) and
photos were confirmed as a planned step. Nothing yet shows the whole app in one place, so each new
piece risks being designed on its own. The first family to use the app is the human partner's own,
which already has months of records in another app; the build order follows what that family needs.

## Goals

- A build order in which every step leaves an app the family can use.
- Every journey named, with the screens it passes through and the step that delivers it.
- A screen map that shows every screen and how a parent reaches it.
- Diagrams of the parts and of the three new flows (reminders, import, photos).
- The few data-model additions those flows need, named now so the first tables do not have to be
  reworked.

## Non-goals

- The detailed design of reminders, import or photos.
- Visual design: colours, type and spacing are settled on the screens themselves.
- Anything the scope lists as later or out of scope (sleep, other carers, a second baby).

## Anti-goals

- A release polished for strangers at the cost of what the first family needs. There is no public
  release line yet.
- An import that loses photos for good because photos were not planned for.
- A reminder that needs a server to send it, or that rings both phones from one shared setting.
- A page so long that nobody checks a change against it.

## Constraints

- Every architecture principle in the scope holds, in particular local first (4), server-enforced
  access (2), two kinds of time (6), privacy on the device (7), encryption (8) and EU data (11).
- The sync design's components and tables are the starting point; this page only adds to them.
- English, metric units, European formats.
- Records, not advice: no screen or reminder tells a parent what a baby should be doing.

## Approaches

| Approach | Trade-off | Chosen |
|---|---|---|
| One short blueprint (this page), a small edit to the scope, and a detailed design per feature when it is built | One page to check against; each document stays narrow; photo and reminder details are designed close to when they are built | Yes, picked by the human partner |
| One large design covering everything now | Nothing left open, but long, and the photo design would be written weeks before it is built | No |
| Visual drafts only, nothing in the repository | Least work, but the repository would have nothing to build from | No |

## Build order

Decided by the human partner: logging and sync first, then import, then photos, for one family.
The finer ordering inside that is the author's call.

| Step | What it delivers | Journeys | Status on 2026-12-19 |
|---|---|---|---|
| 1. Sync proof | The spike described in the sync design: two phones, one family, one entry made offline and seen on the other | none yet | Built |
| 2. Accounts and family | Create an account and sign in with email and password, create the baby's profile, invite and join, sign out | J1, J2, J11 (sign out) | Built, including invite status and the "joined" notice |
| 3. Logging | Feeds (live timer and by hand), nappies, health; Today and Timeline; an entry's detail with edit and delete; offline and sync status | J3, J4, J5, J6 | Built; the feed timer shows on both phones (J3) |
| 4. Memories | Free-form memories as text | J7 | Built (2026-12-20): saved and synced; a memory's own screen with edit and delete |
| 5. Reminders | Feed, nappy and "forgot to log?" reminders, set per phone | J8 | Built |
| 6. Import | Bring in records from another app's export file; memories keep their photos' file names | J9 | Built (design `2026-12-21-import-design.md`) |
| 6b. Save a copy | One file with the family's entries, memories and (after step 7) photos, saved wherever the parent picks through the phone's own "save to" screen; the importer reads it back to restore | J12 | Built (design `2026-12-22-save-a-copy-design.md`) |
| 7. Photos | Photos on memories; photos saved from the other app attach to imported memories | J10 | Built (design `2026-12-23-photos-on-memories-design.md`) |
| 8. Leaving | Remove a parent, delete an account | J11 (the rest) | Built (design `2026-12-22-delete-account-design.md`) |

Step 5 before step 6 is the author's call: reminders are small and depend only on logging. Step 8
is last because one family does not need it yet; it must be done before any other family uses the
app.

## Journeys

Parent A is the first to sign up; Parent B joins by invitation.

| | Journey | What happens | Screens |
|---|---|---|---|
| J1 | Set up the family | A creates an account, creates the baby's profile, and gets an invite code to share | Welcome, Create account, Baby profile, Invite |
| J2 | Join the family | B creates their own account, enters the code, and sees everything logged so far | Welcome, Create account, Join, Today |
| J3 | A feed across two phones | A starts the feed timer; B sees a feed in progress and can stop it | Today, Log, Feed timer |
| J4 | Log quickly | Either parent logs a bottle, solids, a nappy, a medicine dose, a temperature or a vaccine in a few taps | Log, the form for that kind |
| J5 | Log with no signal | The entry is saved at once and marked as waiting; it uploads when signal returns | any form, Today |
| J6 | Look back and correct | A parent opens Today or Timeline, taps an entry, sees who logged it and who last changed it, and edits or deletes it | Today, Timeline, Entry |
| J7 | Keep a memory | A parent writes what happened, when, and a note; either parent can open it later to edit or delete it | Memories, New memory, Memory |
| J8 | Be reminded | A phone reminds its own parent that it is time to feed, or that nothing has been logged for a long time; tapping the reminder opens the right form | Reminders, a notification, the form |
| J9 | Bring in history | A parent picks the other app's export file and, optionally, a folder of saved photos; checks a summary of what will come in, what is left out and which photos are missing; confirms; both parents then see the history | Family, Import, Import summary, Timeline |
| J10 | Photos (step 7) | A parent adds a photo to a memory; the other parent sees it. Photos from the folder chosen during import attach to their memories without importing again | Memories, New memory, Import |
| J11 | Leave | A parent signs out (the phone's copy is cleared); the owner removes the other parent; a parent deletes their account | Family |
| J12 | Keep a copy (step 6b) | Either parent taps "Save a copy", is told the file is readable by anyone who has it, and picks where it goes (a cloud drive, the phone, an email); later they can open it in a spreadsheet, take it to another app, or import it back | Family, the phone's save screen, Import |

## Screen map

```mermaid
flowchart TD
  Welcome --> CreateAccount[Create account / sign in]
  Welcome --> Join[Join with a code]
  CreateAccount --> BabyProfile[Baby profile]
  BabyProfile --> Invite
  Invite --> Today
  Join --> Today

  subgraph Tabs
    Today
    Timeline
    Memories
    Family[Family and settings]
  end

  Today --> Log[Log something]
  Timeline --> Log
  Log --> FeedTimer[Feed timer]
  Log --> Bottle[Bottle / breastfeed / solids form]
  Log --> Nappy
  Log --> Health[Medicine / temperature / vaccine]
  Today --> Entry[Entry: who, when, edit, delete]
  Timeline --> Entry
  Entry --> Bottle
  Memories --> NewMemory[New memory]
  Memories --> Memory[Memory: who, when, edit, delete]
  Memory --> NewMemory
  Family --> Invite
  Family --> Reminders
  Family --> Import
  Import --> ImportSummary[Import summary]
  ImportSummary --> Timeline
  Notification[[Reminder notification]] --> Log
```

The four tabs and the Log button are on every tab screen. Every other screen has a back arrow.

Drafts of these screens exist as clickable mock-ups kept outside the repository, like the names of
the chosen services (see the sync design). The human partner shares them with whoever builds a
step. A memory's own screen is the author's addition and has no draft yet.

## How the parts fit

```mermaid
flowchart LR
  subgraph PhoneA[Parent A's phone]
    ScreensA[Screens] <--> LocalA[(On-device database)]
    LocalA --> QueueA[Upload queue]
    LocalA --> RemA[Reminder scheduler]
    ImportA[Importer] --> LocalA
    SettingsA[Reminder settings, this phone only] --> RemA
  end
  subgraph Server[Server side, EU]
    SignIn[Sign-in]
    DB[(Authoritative database with access rules)]
    Sync[Sync service]
    Files[(File storage, step 7)]
  end
  subgraph PhoneB[Parent B's phone]
    LocalB[(On-device database)] <--> ScreensB[Screens]
    LocalB --> RemB[Reminder scheduler]
  end
  QueueA -- upload --> DB
  DB --> Sync
  Sync -- stream --> LocalA
  Sync -- stream --> LocalB
  SignIn -. token .-> PhoneA
  SignIn -. token .-> PhoneB
  PhoneA -. encrypted photos, step 7 .-> Files
  Files -. step 7 .-> PhoneB
```

Screens, the on-device database, the upload queue, the sync service, sign-in and the authoritative
database are exactly as in the sync design. The reminder scheduler, the importer and file storage
are new.

### Reminders

```mermaid
sequenceDiagram
  participant A as Parent A's phone
  participant S as Server side
  participant B as Parent B's phone
  Note over A,B: Both phones hold the same entries. Each has its own reminder settings.
  A->>A: Entry saved locally: reschedule A's reminders from the latest feed and nappy
  A->>S: Upload the entry
  S->>B: Stream the entry
  B->>B: Entry arrives: reschedule B's reminders
  Note over B: If B's phone has not synced, its reminder still rings
```

- A reminder is a notification the phone schedules for itself from its own copy of the data. No
  server sends it.
- Settings (which reminders, after how many hours, quiet hours) live on the phone only and are not
  synced, so each parent chooses their own. Decided by the human partner.
- An entry by either parent counts. Whenever the local data changes, by a local save or by sync, the
  phone works out the next reminder time again. Author's call.
- Known limit, accepted: a phone that has not received the other parent's entry (no signal, or the
  system has stopped the app from syncing in the background) can ring although the baby was fed.
- Three kinds: time to feed, time to check the nappy, and "forgot to log?" after a long gap with
  nothing logged at all. Quiet hours suppress all three. Author's call on quiet hours.
- Medicine-dose reminders stay in "Later".

### Import

```mermaid
sequenceDiagram
  participant P as Parent
  participant I as Importer (on the phone)
  participant L as On-device database
  participant Q as Upload queue
  P->>I: Pick the export file (and a photo folder)
  I->>I: Read rows, map each to an entry or a memory, match photo file names
  I->>P: Summary: counts per kind, rows left out, photos missing
  P->>I: Confirm
  I->>L: Save entries and memories in one batch
  L->>Q: Queued like any other change
```

- The file is read on the phone; it is never uploaded as a file. Imported rows become ordinary
  entries and memories and reach the other parent through normal sync.
- Nothing is saved until the parent has seen the summary and confirmed.
- **No duplicates.** Each imported row's identifier is derived from the family and the source row,
  and never changes. Importing the same file again adds only rows that are not there yet. It never
  overwrites a row a parent has edited, and a row a parent has deleted stays deleted (deletes win,
  as in the sync design). Author's call.
- **Undo.** Each import is a record of its own, and each imported row carries its import's
  identifier. Undoing an import marks that import as undone; its rows are kept but hidden
  everywhere, and other imports' rows are untouched. Importing the same file again brings
  the undone import back, so nothing is duplicated and nothing a parent deleted comes back. Hidden
  rows are kept until the family's data is deleted. Author's call, changed by the import design.
- **Left out.** Kinds the app does not track yet are counted in the summary and skipped.
- **Attribution.** Imported rows are stored with the importing parent as author and show "Another app".
- **Photos.** Until step 7, a memory keeps the file names of its photos and nothing else. In step 7
  the parent points at the folder again (or it was remembered) and the files attach.
- The first supported export format lists photo file names on its rows; the photo files themselves
  are saved by the parent separately. The exact columns are described in the import design.
- The export file is private family data: it never goes into the repository or test fixtures.
  Tests use made-up rows.

### Photos (step 7, outline only)

The design is in `2026-12-23-photos-on-memories-design.md`.

- A photo belongs to a memory. The memory row holds references; the file itself lives on the parents'
  phones, and in file storage in the EU only until both have it.
- Local first still holds: the photo shows at once on the phone that added it and uploads in the
  background.
- Photos are encrypted on the phone before upload (principle 8). Both parents' phones must be able to
  open them, so the family needs a key that is shared between its members and withheld from a removed
  member. How that key is made, shared and replaced is the main question for the photo design.
- Deleting a memory, or removing its photo, removes the file from storage.

## Additions to the data model

To be folded into the sync design when each step is built. Named now so step 1's tables leave room.

| Step | Addition | Why |
|---|---|---|
| 3 | `updated_by` on `entry` and `memory` | The Entry screen shows who last changed a record. Only the last change is shown, not a history |
| 6 | `import_id` on `entry` and `memory` (empty for what was logged in the app); an `import_batch` table (`id`, `family_id`, `created_by`, `created_at`, `undone_at`) | Marks imported rows, lets one import be undone without touching another, and lets the same file be imported again afterwards |
| 6 | Photo file names on `memory` (a list of names, no files) | Lets step 7 attach photos without importing again |
| 7 | Photo references on `memory`, a file store, and a family key | Photos |
| 5 | Nothing on the server | Reminder settings stay on the phone |

## Decided by the human partner

- 2026-12-19: the hosted backend stays on its free plan, which makes no automatic backups, and the
  family's data is kept safe by our own nightly encrypted copy with a tested restore. Changed 2026-12-25: the copy is
  made once a week, to be revisited when many families use the app. A paid plan
  waits until another family joins, photos near the free storage limit, or the backend is paused.

- This blueprint approach (one short page; detailed designs later).
- The first user is their own family; no public release line for now.
- Order: logging and sync, then import, then photos.
- Photos are a planned step, not an option.
- Reminders are per parent, on each phone, with no server push.
- Import reads an export file, and photos are matched by file name from a folder the parent saved.
- Both parents use Android phones for the first release. Another platform is not planned for yet.
- Sign-in: email and password first. Signing in with an account from two outside providers (the
  phone platform's own account and a social network account) is added later.
- A dark theme comes after the first logging screens (built 2026-12-25).
- Exporting the family's data ("Save a copy") is built straight after import, as step 6b, through the
  phone's own save screen. An automatic regular copy to the parent's cloud drive is designed later,
  after step 8. A cloud service that the phone platform cannot write to waits for another platform.

## The author's calls, for the human partner to check

- Reminders before import in the build order.
- Either parent's entry resets both phones' reminders; quiet hours exist.
- Import shows a summary first, cannot duplicate, can be undone, and skips kinds the app does not
  track.
- The Entry screen shows the last change only, which needs `updated_by`.
- A memory can be opened, edited and deleted on its own screen.
- Re-importing never overwrites edits or revives single deleted rows; undoing an import hides its
  rows rather than deleting them.
- Leaving (remove a parent, delete an account) is built last.
- Either parent can save a copy; photos travel in the same file; the file uses nestbaby's own column
  names, and the importer reads both its own file and the other app's.

## Left to the builder and to later designs

- The reminders design: exact defaults, how the phone is woken to reschedule, notification wording.
- The import design: the row mapping for the first supported export format, time zones in the file,
  how a failed import is reported.
- The photo design: the family key, file sizes and formats, storage limits.
- Screen-level details not shown in the screen drafts: empty states, error messages, loading.

## Open questions

- What the parent sees when the server rejects a change (the sync design says they are told; no
  screen shows it yet).
- Settled 2026-12-22: when the owner deletes their account, the other parent becomes the owner
  (`2026-12-22-delete-account-design.md`).

## Change log

- 2026-12-18: created.
- 2026-12-18: approved, with Android for both parents, email and password first, and the dark
  theme later.
- 2026-12-18: undo no longer uses a family-wide import round, which would have duplicated rows of
  other imports; an undone import's rows are hidden instead (review finding on the pull request).
- 2026-12-19: "Save a copy" export added as step 6b (moved out of step 8) with journey J12; an
  automatic cloud copy is left for a later design.
- 2026-12-19: status column added to the build order; free-plan backups decided; open question on
  the shared feed timer added.
- 2026-12-19: the shared feed timer built (design `2026-12-19-memories-and-shared-timer-design.md`);
  its open question closed.
- 2026-12-21: import built; importing a file again after undo brings the old import back instead of
  moving its rows, and there is no separate `source` column (import design).
- 2026-12-22: "Save a copy" built (design `2026-12-22-save-a-copy-design.md`); its open item closed.
- 2026-12-22: step 8 built and the owner question settled (design `2026-12-22-delete-account-design.md`).
- 2026-12-23: the folder of saved photos is chosen after the import, not during it, on the same screen.
- 2026-12-23: photos designed; the server keeps the family's key (human partner, 2026-12-22).
- 2026-12-23: photos only pass through the server (human partner).
- 2026-12-25: the dark theme built, following the phone until a parent picks otherwise.
