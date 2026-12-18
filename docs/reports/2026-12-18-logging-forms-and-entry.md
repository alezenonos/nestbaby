# Report: Logging part 1, the remaining forms and the Entry screen

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (branch pushed; PR not opened yet; device test not yet run) |
| Related | branch `claude/project-thread-ttnsgw`, commits `31b0064..900df29`; design `docs/superpowers/specs/2026-12-18-logging-forms-and-entry-design.md`; plan `docs/superpowers/plans/2026-12-18-logging-forms-and-entry.md` |

## Task

"Can we also work on the features as per the plan? What is next?" The next build step in the app
blueprint is step 3, logging. Steps 1 and 2 (sync proof, accounts) are in other threads, so this
task builds the parent-facing half of step 3: every kind of entry can be logged, and any entry
can be opened, edited or deleted. Saving to the phone's database is part 2.

## Context

The clickable draft had Bottle, Nappy and the feed timer over in-memory sample data. Entries had
no identity, so they could not be edited or deleted. Medicine was one free-text string. The sync
proof's on-device database is on the open sync PR (21), so it could not be built on yet.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What to build first | Forms and Entry screen now; wait for the sync PR; medicine only | Forms and Entry screen now, on the in-memory store behind an `EntryStore` seam | Moves in parallel with steps 1 and 2 without clashing | Alexandros (decision card) |
| The design (four calls) | — | Medicine: typed name, amount, unit (ml, mg, drops, sachet, tablet), time; temperature °C, 34.0–43.0; vaccine: typed name and date, no schedule; delete asks first | Records, not advice; catches typos without judging values | Agent proposed, Alexandros approved |
| Execution | Agent per task; inline | Inline, one independent review at the end | Tasks share interfaces closely | Alexandros (decision card) |
| Git writes | Commit and push per task; local only; at the end | Commit and push per task, no PR until he says | Keeps work safe and reviewable | Alexandros (decision card) |
| `updated_by` column and time zone | Now; part 2 | Part 2 | The synced-tables list exists only on PR 21 | Agent (in the plan he approved) |
| How an amount is stored | Number; text as typed | Text as typed (comma read as a point) | The dose shown is the dose entered (C3) | Agent |
| Temperature storage | Double; tenths as an integer | Tenths | Always one decimal, no float noise | Agent |
| Today's health card | Detail only; name and dose | `Entry.brief`: "Paracetamol 2.5 ml" | The new row detail would have dropped the name | Agent |
| A time picked after midnight | Leave; date picker on every form; rule | More than an hour after now means the day before | Review finding: 23:50 picked at 00:10 was saved nearly a day ahead | Agent |
| Correcting a time taken as last night | Keep last picked day; keep the form's starting day | Times are read against the day the form opened on | Codex review on PR 22: 23:50 then 00:05 at 00:10 stayed on the day before | Agent |
| "Last changed by" | Always; only when someone else changed it | Only when someone else | The design says "when different" | Agent (review finding) |

Every ruling made during the build is in the execution ledger and summarised in the PR.

## What was done

- `logbook/`: entry `id` and `changedBy`; `Logbook.find/replace/remove`; `EntryStore` and
  `InMemoryEntryStore`; `Entry.Medicine(name, amount, unit)`, `DoseUnit`, `parseAmount`;
  `Entry.Temperature(tenths)` with its stepper; `Entry.Vaccine`; names used before;
  `authorLines`; `whenText` and `timeOnDay`; minutes and grams steppers.
- `ui/`: `WhenRow` with time and date pickers; Breastfeed (by hand), Solids, Medicine, Temperature
  and Vaccine forms; Bottle and Nappy also edit; the Entry screen with Edit and Delete (asks first);
  the app logs through the store and keeps it across rotation.
- Tests: unit tests for every rule above (expected values from the design), 9 new screenshot
  references, and a device test that logs "2,5" of a medicine, opens it and deletes it.
- README and CLAUDE.md describe the new forms.

## Verification / evidence

| Claim | Status | Evidence class | Evidence |
|---|---|---|---|
| `./gradlew ci` passes (ktlint, detekt, Lint, unit tests, Kover ≥ 80%, PIT, screenshots, build) | PASS | ISOLATED | Local run on `900df29` in the cloud container: BUILD SUCCESSFUL, PIT test strength 94% |
| C3: a medicine shows the name, dose, unit and time entered | PARTIAL | ISOLATED | Unit tests on `parseAmount` ("2,5" → "2.5", "2.50" stays, "0.125" stays) and on the row text; screenshots inspected. The time-zone half is part 2 |
| Logging, opening and deleting work on a device | NOT_ASSESSED | — | `aLoggedMedicineShowsWhatWasTypedAndCanBeDeleted` compiles; it runs in the CI integration job once a PR is open (no emulator here) |
| Independent review of the whole branch | PASS | STATIC | Fresh reviewer: no critical findings, one important (fixed, test first), five minor |

## Outstanding / next steps

- Open the PR when Alexandros says so; the device test and CI run there.
- Part 2, after PR 21 merges: a database-backed `EntryStore`, the `updated_by` migration and
  `SyncedTables.kt` entry (applying it to the live project needs his OK), time zones per entry,
  offline and sync status. Drop the rotation `Saver` then.
- Deferred minors from review: no device test that rotation keeps an open form; the amount error
  text could say "like 2.5"; `\d` may accept non-ASCII digits on Android (use `[0-9]` before part
  2 maps amounts).
- Open question: a new entry's time defaults to when the form opened, not when Save is pressed.

## References

- App blueprint step 3: `docs/superpowers/specs/2026-12-18-app-blueprint.md`
- Assessment plan critical instance C3 (medicine dose and time), on the assurance PR.

## Change log

- 2026-12-18: created.
