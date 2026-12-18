# Logging part 1: remaining forms and the Entry screen — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every kind in the "What happened?" sheet (except Memory) can be logged, and any entry can be opened, edited or deleted, over the in-memory logbook behind a store seam.

**Architecture:** `logbook/` gains entry identity (`id`, `changedBy`), the medicine amount and temperature rules, a `Vaccine` entry and an `EntryStore` seam with an in-memory implementation. `ui/` gains five forms, a shared date/time picker row, and the Entry screen; forms take an optional existing entry so the same form edits. Part 2 (after the sync PR merges) puts the local database behind `EntryStore` and adds `updated_by` to the schema.

**Tech Stack:** Kotlin, Jetpack Compose Material 3 (already a dependency: `TimePicker`, `DatePicker`), JUnit 5, Compose screenshot tests, JUnit 4 device tests. No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-18-logging-forms-and-entry-design.md`

## Global Constraints

- Records, not advice: no dose limits, no vaccine schedule, no fever thresholds in copy or logic.
- Medicine shows exactly the name, amount, unit and time entered (assurance critical C3).
- Medicine units, in this order: ml, mg, drops, sachet, tablet. Amount must be above 0.
- Temperature: °C, one decimal, stepper starts at 37.0, accepted 34.0 to 43.0 inclusive.
- Delete always asks: "Delete this entry? This removes it for both of you."
- Entry screen lines: "Logged by <name>"; "Last changed by <name>" only when a change was made by someone.
- English, metric, 24-hour time, dates as dd-MM-yyyy (existing `timeText`, `dateText`).
- Test first; expected values come from the spec, not from the code. Kover ≥ 80%, PIT ≥ 90%, ktlint, detekt (120 columns), Lint with no warnings. New screens get a `@PreviewTest` with a recorded reference.
- No git write (commit, push, PR) without the human partner's OK; commits below are staged locally and committed once he agrees.

## Deviation from the design, for the human partner to check

- **`updated_by` moves to part 2.** The synced-tables list it must be added to exists only on the open sync PR (21). Adding the migration here would make this PR depend on 21. Part 1 keeps "last changed by" in memory (`changedBy`); part 2 adds the column, the trigger change and `SyncedTables.kt` in one go.
- **Time zone (C3)** is part 2 as well: in memory, times are the phone's local time; the database stores `time_zone` per entry.

## Review Focus

1. Medicine amount typed with a comma ("2,5") — European keyboards; expect it read as 2.5 and shown as "2.5 ml". Test in Task 2.
2. Medicine amount with trailing zeros or many digits ("2.50", "0.125") — expect shown as typed ("2.50 ml", "0.125 ml"), never rounded. Test in Task 2.
3. Editing an entry must not change who logged it or create a second entry. Test in Task 1.
4. Deleting one of two entries with identical time and contents removes only that one (identity by id, not equality). Test in Task 1.
5. Rotation while a form or the Entry screen is open keeps the entry and the typed values (existing `SurvivesRecreationTest` pattern). Test in Task 1 (serialization of new fields) and Task 6.

---

### Task 1: Entry identity, authorship and the store seam

**Files:**
- Modify: `app/src/main/kotlin/com/alezenonos/nestbaby/logbook/Entry.kt`, `Logbook.kt`, `RunningFeed.kt`, `Sample.kt`
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/logbook/EntryStore.kt`
- Test: `app/src/test/kotlin/com/alezenonos/nestbaby/logbook/LogbookTest.kt`, `EntryStoreTest.kt`, `SurvivesRecreationTest.kt`, update constructors in `EntryTest.kt`

**Interfaces:**
- Produces: on `Entry`: `val id: String` (a random UUID string by default, as a constructor parameter with default `newId()` placed last), `val changedBy: String?` (default null); `fun Entry.changed(by: String): Entry` (copy with `changedBy = by`, same id and `by`).
- Produces: `Logbook.find(id: String): Entry?`, `Logbook.replace(entry: Entry): Logbook` (by id; unknown id leaves the book unchanged), `Logbook.remove(id: String): Logbook`.
- Produces: `interface EntryStore { val book: StateFlow<Logbook>; fun add(entry: Entry); fun update(entry: Entry, by: String); fun delete(id: String) }` and `class InMemoryEntryStore(initial: Logbook) : EntryStore`. `update` stores `entry.changed(by)`.

- [ ] **Step 1: Write failing tests** in `LogbookTest` and new `EntryStoreTest`:
  - `replace keeps the id, the author and one entry`: add a Nappy by "Sam", replace with `copy(kind = DRY)`; assert one entry, kind DRY, `by == "Sam"`, same id.
  - `remove takes out only the entry with that id`: two Nappy entries with equal time and fields but different ids; remove the first; assert the remaining id is the second.
  - `replace with an unknown id changes nothing`.
  - `update records who changed it`: `InMemoryEntryStore` with one entry by "Sam"; `update(e.copy(...), by = "You")`; assert `book.value.find(id)!!.changedBy == "You"` and `by == "Sam"`.
  - `delete empties the book`; `add then find returns it`.
  - In `SurvivesRecreationTest`: an entry with `changedBy = "You"` survives serialization with id and changedBy equal.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*Logbook*' --tests '*EntryStore*' --tests '*SurvivesRecreation*'` — expect compile failure.
- [ ] **Step 3: Implement** the interfaces above. Keep `Logbook.add` sorting; `RunningFeed.segment` and `Sample.kt` get default ids.
- [ ] **Step 4: Run** the same command — expect PASS; then `./gradlew :app:testDebugUnitTest` — all pass.
- [ ] **Step 5: Commit** `feat(logbook): give entries an id and record who last changed them`.

### Task 2: Medicine as name, amount and unit (C3)

**Files:**
- Modify: `logbook/Entry.kt`, `logbook/Sample.kt`
- Create: `logbook/Health.kt`
- Test: `logbook/HealthTest.kt`, `EntryTest.kt`

**Interfaces:**
- Produces: `enum class DoseUnit(val label: String) { ML("ml"), MG("mg"), DROPS("drops"), SACHET("sachet"), TABLET("tablet") }`.
- Produces: `fun parseAmount(typed: String): String?` — returns the amount as it will be shown (comma turned into a point, surrounding spaces trimmed), or null when not a number above 0. Accepts digits with at most one decimal separator (`.` or `,`); rejects empty, "0", "0.0", "-1", "1e3", "1.2.3", "abc".
- Produces: `Entry.Medicine(at, by, name: String, amount: String, unit: DoseUnit, id, changedBy)`; `title == "Medicine · <name>"`, `detail == "<amount> <unit.label>"`. The `amount` is stored as the text `parseAmount` returned, so what is shown is what was typed.

- [ ] **Step 1: Write failing tests** (`HealthTest`, expected values from the spec):
  - `parseAmount("2.5") == "2.5"`, `parseAmount("2,5") == "2.5"`, `parseAmount(" 2.50 ") == "2.50"`, `parseAmount("0.125") == "0.125"`, `parseAmount("10") == "10"`.
  - null for `""`, `"0"`, `"0.0"`, `"-1"`, `"1e3"`, `"1.2.3"`, `"abc"`, `"2,5,0"`.
  - `EntryTest`: `Medicine(at, "You", "Paracetamol", "2.5", DoseUnit.ML)` has title `"Medicine · Paracetamol"` and detail `"2.5 ml"`; `DoseUnit.entries.map { it.label } == listOf("ml", "mg", "drops", "sachet", "tablet")`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*HealthTest*' --tests '*EntryTest*'` — expect FAIL.
- [ ] **Step 3: Implement** in `Health.kt`; match with a regex `^\d+([.,]\d+)?$`, then reject when the numeric value is 0.
- [ ] **Step 4: Run** — PASS.
- [ ] **Step 5: Commit** `feat(logbook): record medicine as name, amount and unit`.

### Task 3: Temperature rules and the Vaccine entry

**Files:**
- Modify: `logbook/Entry.kt`, `logbook/Health.kt`, `ui/Components.kt` (icon for Vaccine: `R.drawable.ic_vaccine`)
- Test: `logbook/HealthTest.kt`, `EntryTest.kt`

**Interfaces:**
- Produces: `Entry.Temperature` stores `tenths: Int` (37.8 °C is 378) instead of `celsius: Double`, so it shows exactly one decimal; `detail == "37.8 °C"`.
- Produces: `const val START_TENTHS = 370`, `MIN_TENTHS = 340`, `MAX_TENTHS = 430`; `fun stepTemperature(tenths: Int, up: Boolean): Int` (±1, kept within min..max); `fun temperatureText(tenths: Int): String` ("37.0").
- Produces: `Entry.Vaccine(at, by, name: String, id, changedBy)`; category HEALTH, `title == "Vaccine"`, `detail == name`. The form stores the chosen date with the chosen time (the time defaults to now), so it sorts within its day like any entry. (Author's call.)
- Produces: `fun Logbook.usedNames(kind: KClass<out Entry>): List<String>` — distinct names of medicines or vaccines already logged, newest first (the "previously used names offered first" rule, with no extra storage).

- [ ] **Step 1: Write failing tests:** `Temperature(at, "You", 378).detail == "37.8 °C"`; `Temperature(at,"You",370).detail == "37.0 °C"`; `stepTemperature(430, up = true) == 430`; `stepTemperature(340, up = false) == 340`; `stepTemperature(370, up = true) == 371`; `Vaccine(at, "You", "MMR").title == "Vaccine"` and `.detail == "MMR"` and category HEALTH; `usedNames` over medicines "Paracetamol" (10:00), "Ibuprofen" (11:00), "Paracetamol" (12:00) returns `["Paracetamol", "Ibuprofen"]`.
- [ ] **Step 2: Run** `./gradlew :app:testDebugUnitTest --tests '*HealthTest*' --tests '*EntryTest*'` — FAIL.
- [ ] **Step 3: Implement**; update `Sample.kt` (`Temperature(..., 379)`) and `LogbookTest` constructor uses.
- [ ] **Step 4: Run** — PASS; whole unit suite passes.
- [ ] **Step 5: Commit** `feat(logbook): add vaccines and keep temperatures to one decimal`.

### Task 4: Shared form pieces — editable time and date

**Files:**
- Modify: `ui/Forms.kt` (replace the read-only `WhenRow` with `WhenRow(at, onChange, pickDate: Boolean = false)`)
- Test: covered by screenshot tests in Tasks 5–6; `MainActivityTest` in Task 7 sets a time.

**Interfaces:**
- Produces: `@Composable internal fun WhenRow(at: LocalDateTime, onChange: (LocalDateTime) -> Unit, pickDate: Boolean = false)` — shows "Today, 14:05" / "dd-MM-yyyy, 14:05"; tapping opens Material 3 `TimePicker` (24-hour) in a dialog, and when `pickDate` a `DatePicker` first. Times in the future are not offered as a limit (records, not rules), but the date picker's selectable dates end today.
- Bottle and Nappy forms pass `onChange` so their time becomes editable too (needed for editing an old entry in Task 6).

- [ ] **Step 1:** Update `BottleScreenshot`/`NappyScreenshot` call sites to the new signatures; run `./gradlew :app:validateDebugScreenshotTest` — expect FAIL (compile).
- [ ] **Step 2: Implement** `WhenRow`; forms keep `at` in `rememberSaveable`.
- [ ] **Step 3: Run** `./gradlew :app:updateDebugScreenshotTestDefaultTestSuite`, inspect the Bottle and Nappy PNGs by eye (only the time row may differ), then `validateDebugScreenshotTest` — PASS.
- [ ] **Step 4: Commit** `feat(ui): let a form's time be changed`.

### Task 5: The five new forms and the sheet

**Files:**
- Modify: `ui/Forms.kt` (or split health forms into `ui/HealthForms.kt` to keep files focused), `ui/Destinations.kt`, `ui/LogSheet.kt`, `ui/NestBabyApp.kt`, `ui/Components.kt`
- Test: `app/src/screenshotTest/.../DraftScreenshotTest.kt`

**Interfaces:**
- Consumes: Tasks 2–4.
- Produces: `LogChoice` gains `BREASTFEED, SOLIDS, MEDICINE, TEMPERATURE, VACCINE`. Sheet: Breastfeed → `BREASTFEED` (by-hand form; the big "Start feed timer" button stays the timer), Solids, Medicine, Temperature, Vaccine enabled; only Memory stays "soon".
- Produces screens, each `(initial: Entry.X?, now, names?, onBack, onSave: (Entry.X) -> Unit)`:
  - `MedicineScreen`: name field with used names as chips above it; amount field (decimal keyboard) with error "Enter an amount above 0" when `parseAmount` is null; unit chips; `WhenRow`. Save disabled until name is not blank and amount parses.
  - `TemperatureScreen`: big "37.0 °C" with − / + using `stepTemperature`; `WhenRow`.
  - `VaccineScreen`: name with used-name chips; `WhenRow(pickDate = true)`.
  - `BreastfeedScreen`: side chips, minutes stepper (1..180, step 1, start 10), `WhenRow` for start.
  - `SolidsScreen`: food search over `FoodCatalogue.solids` (existing `search`), grams stepper (0..500, step 5, start 20), `WhenRow`.

- [ ] **Step 1: Write failing screenshot tests:** `MedicineScreenshot` (empty), `MedicineFilledScreenshot` (name "Paracetamol", amount "2.5", ml), `TemperatureScreenshot`, `VaccineScreenshot`, `BreastfeedScreenshot`, `SolidsScreenshot`, `LogSheetScreenshot` (updated). Run `validateDebugScreenshotTest` — FAIL.
- [ ] **Step 2: Implement** screens and wiring; saving calls `store.add(...)` with `by = "You"` and returns to Today.
- [ ] **Step 3: Record** references, inspect each PNG by eye against the existing visual style, validate — PASS. Run `./gradlew ci` — PASS.
- [ ] **Step 4: Commit** `feat(ui): log breastfeeds by hand, solids, medicine, temperature and vaccines`.

### Task 6: Entry screen, edit and delete

**Files:**
- Create: `ui/EntryScreen.kt`
- Modify: `ui/Forms.kt` (Bottle and Nappy take `initial: Entry.X?`), `ui/NestBabyApp.kt` (hold `InMemoryEntryStore`; state `opened: String?` entry id, `editing: String?`), `ui/Components.kt` (`EntryRow(entry, onClick)`), `ui/TodayScreen.kt`, `ui/TimelineScreen.kt`
- Test: `DraftScreenshotTest.kt`; `logbook/` unit tests for the line text below.

**Interfaces:**
- Consumes: `EntryStore` (Task 1); the forms' `initial` parameter (Task 5) and Bottle/Nappy gaining one.
- Produces: `fun Entry.authorLines(): List<String>` in `logbook/` — `["Logged by Sam"]`, or `["Logged by Sam", "Last changed by You"]` when `changedBy != null`.
- Produces: `@Composable internal fun EntryScreen(entry: Entry, onBack, onEdit, onDelete)` — icon, title, detail, "Fri 18-12-2026, 14:05", author lines, Edit and Delete buttons; Delete opens an `AlertDialog` with the exact copy from Global Constraints, buttons "Delete" and "Cancel". The running-feed timer entry is not tappable.
- Edit opens the matching form with `initial = entry`; saving calls `store.update(edited, by = "You")` and returns to the Entry screen. Delete calls `store.delete(id)` and returns to the tab.
- The open entry id and edit state are `rememberSaveable`; the store's book is saved with a `Saver` over `Logbook` (as today), so rotation keeps everything.

- [ ] **Step 1: Write failing tests:** unit `authorLines` cases above; screenshots `EntryScreenshot` (medicine by Sam, changed by You), `DeleteDialogScreenshot`.
- [ ] **Step 2: Run** unit + screenshot validation — FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Record**, inspect, validate; `./gradlew ci` — PASS.
- [ ] **Step 5: Commit** `feat(ui): open an entry to see who logged it, edit or delete it`.

### Task 7: Device test, docs and report

**Files:**
- Modify: `app/src/androidTest/.../MainActivityTest.kt`, `README.md`, `CLAUDE.md` (the "clickable draft" line)
- Create: `docs/reports/2026-12-18-logging-forms-and-entry.md` (from `_TEMPLATE.md`, with status + evidence class per claim)
- Copy in: the approved design to `docs/superpowers/specs/` (done) and this plan.

- [ ] **Step 1: Write device test** `aLoggedMedicineShowsWhatWasTyped`: + → Medicine → name "Paracetamol", amount "2,5", unit ml, Save → Today shows "Medicine · Paracetamol" and "2.5 ml"; tap it → "Logged by You"; Delete → Delete → the row is gone.
- [ ] **Step 2:** It cannot run locally (no KVM): mark it NOT_ASSESSED in the report until the CI `integration` job passes.
- [ ] **Step 3:** README: what can now be logged and edited; that nothing persists yet.
- [ ] **Step 4:** Run `./gradlew ci` (retry on Maven 429) — PASS; record output in the report (C3 → PARTIAL, ISOLATED: unit + screenshot; INTEGRATED once the device test is green in CI; time-zone half deferred to part 2).
- [ ] **Step 5:** Run `code-review-skill` over the diff, fix blocking/important findings.
- [ ] **Step 6:** Ask the human partner before commit/push/PR; PR follows `.github/PULL_REQUEST_TEMPLATE.md`.
