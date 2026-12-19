# Reminder notifications Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Part 2 of the reminders design: each phone stores its own reminder settings, schedules its reminders from the entries it holds, shows them as notifications, and lets the parent change them on a Reminders screen.

**Architecture:** The rules from part 1 (`reminders/Reminders.kt`, `reminders/ReminderText.kt`) stay pure. A `ReminderScheduler` watches the app's `EntryStore.book`, the settings and the last sync time; on every change it works out the next reminder, saves it, and sets one inexact alarm. A `ReminderReceiver` shows the saved reminder when the alarm fires, marks it shown and asks for the next one. Boot and time-change broadcasts re-arm the saved alarm. The screen edits settings through a small store over the phone's private preferences.

**Tech Stack:** Kotlin, Jetpack Compose, `AlarmManager` (inexact, no exact-alarm permission), `NotificationManagerCompat` (already in `androidx.core`), `SharedPreferences`. No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-18-reminders-design.md`

## Global Constraints

- Settings and the "already shown" record stay on the phone, are not synced and are not backed up (backups are off app-wide); sign-out clears them.
- No exact-alarm permission. A reminder may arrive a few minutes late.
- Notification permission is asked the first time a reminder is switched on; a refusal turns the switch back off with a one-line reason.
- Intervals 1 h to 12 h in half hours; pickers start at 3 h (feed, nappy), 6 h (forgot) and 22:00 to 07:00 (quiet).
- Wording comes only from `reminderText`; no other copy names intervals or gives advice.
- Every file touched outside `reminders/` and `ui/reminders/` is agreed with its owning thread first (`Backend.kt`, `FamilyScreen.kt`, `NestBabyApp.kt`, `MainActivity.kt`).

## Review Focus

1. Several reminders due at the same moment (after quiet hours): a feed reminder and a "forgot feed" question for the same gap become one notification, the "forgot" one. Author's call, shown to the human partner with the plan.
2. The app is closed when the other parent logs: the phone cannot know until it syncs, so the reminder rings with the "Last synced at …" line. Accepted in the design.
3. A reminder whose time passed while the phone was off: shown once at boot.
4. Settings changed while an alarm is set: the old alarm is replaced, never doubled.
5. Sign-out: alarms cancelled, settings and the shown record cleared.

---

### Task 1: Settings and the shown record on the phone

**Files:** Create `reminders/ReminderPrefs.kt`; test `reminders/ReminderPrefsTest.kt`.

**Interfaces:** Produces `class ReminderPrefs(prefs: KeyValues)` with `settings: StateFlow<ReminderSettings>`, `fun save(settings: ReminderSettings)`, `fun shown(): Set<Pair<ReminderKind, LocalDateTime>>`, `fun markShown(r: Reminder)`, `fun next(): Reminder?`, `fun saveNext(r: Reminder?)`, `fun clear()`. `interface KeyValues` (get/put/remove strings) with an in-memory fake for tests and a `SharedPreferences` adapter.

- [ ] Tests first: round trip of every setting (including off and quiet hours crossing midnight); `markShown` keeps only the latest gap per kind; `clear` empties all.
- [ ] Implement; run `:app:testDebugUnitTest --tests '*ReminderPrefs*'`; commit.

### Task 2: Choosing what to schedule

**Files:** Modify `reminders/Reminders.kt` and its test.

**Interfaces:** Produces `fun nextNotification(due: List<Reminder>): Reminder?`: the first by time; when a `FEED` and a `FORGOT_FEED` (or `NAPPY` and `FORGOT_NAPPY`) share a time, the `FORGOT_*` one. `fun alsoShown(r: Reminder, due: List<Reminder>): List<Reminder>`: the reminders it stands in for, so they are marked shown too.

- [ ] Tests first from Review Focus 1; implement; commit.

### Task 3: Scheduler, alarm and notification

**Files:** Create `reminders/ReminderScheduler.kt`, `reminders/ReminderReceiver.kt`, `reminders/ReminderNotifier.kt`; modify `AndroidManifest.xml` (receiver, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`); unit tests for the scheduler with a fake `Alarms` and a fixed clock; one `androidTest` that a saved reminder posts a notification with the expected title.

**Interfaces:** `interface Alarms { fun set(at: LocalDateTime); fun cancel() }`; `class ReminderScheduler(prefs: ReminderPrefs, alarms: Alarms, clock: () -> LocalDateTime)` with `fun update(book: Logbook, feedRunning: Boolean)` and `fun fired(lastSynced: LocalDateTime?): ReminderText?`; channel id `reminders`, name "Reminders".

- [ ] Tests first: update saves the next reminder and sets one alarm at its time (or now if past); a newer entry replaces it; nothing due cancels; `fired` returns the text, marks it and its stand-ins shown and schedules the next.
- [ ] Implement the receiver (shows `fired`'s text, tap opens `MainActivity` with extra `open_form` = `feed` or `nappy`) and boot/time-change re-arming from `prefs.next()`.
- [ ] Run unit tests, `lintDebug`; commit.

### Task 4: Last sync time

**Files:** Modify `sync/backend/Backend.kt` (owner agreed); a test of the conversion from the engine's instant to the phone's `LocalDateTime`.

**Interfaces:** `val lastSyncedAt: Flow<LocalDateTime?>`; the scheduler keeps the latest value for `fired`.

### Task 5: The Reminders screen and the way in

**Files:** Create `ui/reminders/RemindersScreen.kt` and a screenshot test; modify `ui/FamilyTab.kt` (an `onReminders` callback; the Family screen's row uses the `onClick` that PR 30 adds), `ui/NestBabyApp.kt` (route, and an `openForm` field added to the `Start(tab, feed)` group that PR 30 introduces), `ui/AppRoot.kt` (passes `openForm` through), `MainActivity.kt` (reads `open_form`). Agreed with the accounts thread on 2026-12-19; this task starts after PR 30 merges.

- [ ] Screen: three switches with an hours picker each, quiet hours switch with from/to, the permission request on first switch-on.
- [ ] Record the screenshot reference; commit.

### Task 6: Wiring, checks, report, PR

- [ ] `NestBabyApplication` builds `ReminderPrefs`, `ReminderScheduler`; the app collects `logging.store.book` into `update`; sign-out calls `clear` and cancels alarms.
- [ ] `scripts/local-ci.sh`; code review; report `docs/reports/2026-12-19-reminder-notifications.md`; PR; start the CI workflow by hand so the emulator tests run.
