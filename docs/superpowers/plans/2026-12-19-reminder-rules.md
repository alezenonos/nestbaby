# Reminder rules Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build part 1 of the reminders design: plain logic that says which reminders are due, when they ring and what they say. No screens, no notifications.

**Architecture:** A new `reminders` package beside `logbook`. Pure functions over the `Logbook`, the phone's `ReminderSettings`, the reminders already shown and the clock, so part 2 (scheduling and the Reminders screen) only calls them.

**Tech Stack:** Kotlin, `java.time`, JUnit 5.

**Spec:** `docs/superpowers/specs/2026-12-18-reminders-design.md`

## Global Constraints

- Records, not advice: no interval is built in as a recommendation; the settings carry the parent's choice.
- 24-hour times (`timeText`), gaps in the app's wording (`gapText`).
- Health entries never count.
- No new dependencies.
- Kover 80% line coverage and PIT 90% test strength hold; expected values in tests come from the spec, not from running the code.

## Review Focus

1. Quiet hours that cross midnight (22:00 to 07:00): a reminder at 00:30 moves to 07:00 the same date; one at 23:00 moves to 07:00 the next date.
2. Quiet hours that do not cross midnight (13:00 to 15:00) and a reminder exactly at the end time (rings at that time, not moved).
3. Quiet hours with the same start and end: treated as no quiet hours.
4. A reminder whose time is already past (phone was off): still returned, so it rings at once, unless already shown.
5. A newer entry than the one a shown reminder counted from: a new reminder is due again.

---

### Task 1: When reminders are due

**Files:**
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/reminders/Reminders.kt`
- Test: `app/src/test/kotlin/com/alezenonos/nestbaby/reminders/RemindersTest.kt`

**Interfaces:**
- Consumes: `Logbook.entries` (newest first), `Category.FEED`, `Entry.Nappy`.
- Produces:
  - `enum class ReminderKind { FEED, NAPPY, FORGOT_FEED, FORGOT_NAPPY }`
  - `data class QuietHours(val from: LocalTime, val to: LocalTime)` with `fun ringTime(at: LocalDateTime): LocalDateTime`
  - `data class ReminderSettings(val feedAfter: Duration? = null, val nappyAfter: Duration? = null, val forgotAfter: Duration? = null, val quiet: QuietHours? = null)`; null means switched off.
  - `data class Reminder(val kind: ReminderKind, val since: LocalDateTime, val at: LocalDateTime)`: `since` is the entry it counts from and, with `kind`, identifies the gap; `at` is when it rings after quiet hours.
  - `fun dueReminders(book: Logbook, feedRunning: Boolean, settings: ReminderSettings, shown: Set<Pair<ReminderKind, LocalDateTime>>): List<Reminder>`, sorted by `at`.

- [ ] **Step 1: Write the failing tests** in `RemindersTest`, with a fixed day and entries built directly:
  - feed at 09:15 and `feedAfter = 3 h` gives `Reminder(FEED, 09:15, 12:15)`; bottle, breastfeed and solids all count; the latest feed wins.
  - nappy at 08:30, `nappyAfter = 3 h` gives `Reminder(NAPPY, 08:30, 11:30)`.
  - `forgotAfter = 6 h` with feed 09:15 and nappy 08:30 gives `FORGOT_FEED` at 15:15 and `FORGOT_NAPPY` at 14:30.
  - a temperature or medicine newer than every feed changes nothing.
  - all settings null gives an empty list; a setting on with no entry of that kind gives nothing for it.
  - `feedRunning = true` gives no `FEED` or `FORGOT_FEED`, but nappy reminders still come.
  - `shown` containing `FEED to 09:15` removes that reminder; after a newer feed at 11:00 a `FEED` at 14:00 is due again.
  - a reminder already in the past is still returned.
  - with `quiet = 22:00–07:00`: feed at 21:30 plus 3 h rings 07:00 next day; feed at 19:30 plus 3 h rings 07:00 next day; feed 03:00 plus 1 h rings 07:00 same day; feed 04:00 plus 3 h rings 07:00 (exactly the end, unchanged).
  - with `quiet = 13:00–15:00`: 14:00 rings 15:00; 12:59 and 15:00 unchanged.
  - with `quiet = 22:00–22:00`: nothing moves.
  - the result is sorted by `at`.

- [ ] **Step 2: Run to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*RemindersTest*'`
Expected: FAIL, compilation errors for the missing types.

- [ ] **Step 3: Implement the types and `dueReminders` in `Reminders.kt`.** `ringTime`: if `from == to` return `at`; inside means `from <= t < to` when `from < to`, else `t >= from || t < to`; when inside, return `to` on `at`'s date if `t < to`, otherwise on the next date. KDoc on each public declaration.

- [ ] **Step 4: Run to verify they pass** (same command, expected PASS).

- [ ] **Step 5: Commit** `feat(reminders): work out which feed and nappy reminders are due`.

### Task 2: What a reminder says

**Files:**
- Create: `app/src/main/kotlin/com/alezenonos/nestbaby/reminders/ReminderText.kt`
- Test: `app/src/test/kotlin/com/alezenonos/nestbaby/reminders/ReminderTextTest.kt`

**Interfaces:**
- Consumes: `Reminder`, `ReminderKind` (Task 1), `gapText`, `timeText`.
- Produces: `data class ReminderText(val title: String, val text: String)` and `fun reminderText(reminder: Reminder, now: LocalDateTime, lastSynced: LocalDateTime?): ReminderText`.

- [ ] **Step 1: Write the failing tests**, expected strings copied from the spec:
  - FEED since 09:15, now 12:15, synced 12:00: title `Last feed 3 h ago`, text `Started at 09:15. Tap to log a feed.`
  - NAPPY since 09:15, now 12:45: `Last nappy 3 h 30 min ago`, `Changed at 09:15. Tap to log a nappy.`
  - FORGOT_FEED since 09:15: `No feed logged since 09:15`, `Did you forget to log one? Tap to add it.`; FORGOT_NAPPY the same with `nappy`.
  - synced 30 minutes before now: no extra line. Synced 14:02, now 14:33: text gains a new line `Last synced at 14:02, so an entry from the other parent may not be here yet.`
  - `lastSynced = null`: text gains `Not synced yet, so an entry from the other parent may not be here yet.`
  - a reminder from yesterday 23:50 shown today at 07:00: the gap is `7 h 10 min` and the time `23:50`.

- [ ] **Step 2: Run to verify they fail** (`--tests '*ReminderTextTest*'`, expected compilation failure).

- [ ] **Step 3: Implement `reminderText`.** The caveat goes on its own line after the text, separated by `\n`. "Synced within 30 minutes" means `lastSynced >= now - 30 min`.

- [ ] **Step 4: Run to verify they pass.**

- [ ] **Step 5: Commit** `feat(reminders): word feed and nappy reminders, with the offline line`.

### Task 3: Report, checks and pull request

- [ ] Write `docs/reports/2026-12-19-reminder-rules.md` from `_TEMPLATE.md`, with evidence statuses.
- [ ] Run `scripts/local-ci.sh` (or `./gradlew ci` if it cannot run here); fix any ktlint, detekt, Kover or PIT finding.
- [ ] Run the code review over the diff and resolve blocking and important findings.
- [ ] Commit the design, plan and report; push; open the PR from the template; run `scripts/local-ci.sh` again to post the table.
