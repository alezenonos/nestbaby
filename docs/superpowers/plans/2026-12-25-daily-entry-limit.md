# Daily entry limit: implementation plan

**Goal:** At most 500 logged and 50,000 imported entries per family per day; what is over waits on the phone.

**Spec:** `docs/superpowers/specs/2026-12-25-daily-entry-limit-design.md`

**Constraints:** the refusal's code is `PT429` (HTTP 429, outside the classes the app drops); no change to a
migration that is already live; made-up names only.

**Review focus:** an entry sent twice counts once; two phones sending at once never pass the limit; the notice goes
when the queue is empty or someone signs out; a refused group of an import is not sent again from its start.

### Task 1: the server's limit
- [x] `supabase/tests/entry_limit.test.sql`: the rules above, each boundary (500/501, 30/31 days, 50,000/50,001),
  another family unaffected, the count hidden from clients. Run `supabase/tests/run.sh`; it fails.
- [x] `supabase/migrations/20261225150000_entry_limit.sql`: table `entry_count (family_id, day, imported, entries)`,
  `take_entry_room(...) returns boolean`, trigger after insert on `entry`. Run again; it passes.

### Task 2: what the app says
- [x] `sync/DailyLimitTest.kt`, `sync/SyncLabelTest.kt`: `heldChanges(limit, waiting): HeldChanges?`, its `title` and
  `text`, and `SyncLabel.WAITING`. Then `sync/DailyLimit.kt` and `sync/SyncLabel.kt`.

### Task 3: waiting instead of dropping
- [x] `sync/backend/ReportingUploaderTest.kt`: an entry over the limit is sent again after a pause and stays queued
  until then; an import carries on with the refused group. Then `ReportingUploader(client, rejected, reached, pause)`.

### Task 4: the notice
- [x] Screenshot test of Today with three waiting changes; `SyncNews(label, held)`, a card on Today, `Backend.syncNews`.

### Task 5: checks, report, README, assessment plan (C4)
