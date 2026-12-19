# Report: Reminder notifications (part 2 of reminders)

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (PR open, waiting on CI and review) |
| Related | Branch `claude/project-thread-io01xg`; design `docs/superpowers/specs/2026-12-18-reminders-design.md`; plan `docs/superpowers/plans/2026-12-19-reminder-notifications.md`; part 1 was PR 31 |

## Task

Alexandros: "we could also have a reminder option for nappies and meal that sends a notification to
the user to feed the baby", plus a question when nothing has been logged for a long time ("e.g. more
than 6 hours"). He chose that each parent sets reminders for their own phone, asked that an offline
phone say its reminder may be out of date, approved the design ("Looks good") and the part 2 plan
("Ok"). Goal of part 2: the settings screen, the alarm, the notification and tap-to-form, on top of
part 1's rules.

## Context

Part 1 (PR 31) added the pure rules: which reminders are due (`dueReminders`) and their wording
(`reminderText`), with no Android code. Settings had nowhere to live, nothing rang and the Family
tab's Reminders row was a static preview line.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where settings live | Synced table; phone preferences | Phone preferences, not synced, not backed up | Each parent chooses for their own phone | Alexandros (decision card) |
| A feed reminder and its "forgot" question at the same moment | Two notifications; one | One, the "forgot" one, which stands for both | Two buzzes for one gap is noise | Author's call, shown with the plan, approved |
| Alarm precision | Exact alarms (needs a special permission); inexact | Inexact, allowed while the phone dozes | No extra permission; a few minutes late is fine for this | Design, approved |
| What drives recomputing | The open screen; the app's process | The process: the scheduler follows the entries store, the settings and a running feed | Code review: with the screen in the background a synced entry from the other parent did not move the alarm | Author, after review |
| Tapping a reminder while the app is open | Recreate the screen; deliver to the open one | Deliver to the open one (single top, `onNewIntent`) | Code review: recreating lost a feed being timed | Author, after review |
| Notifications refused when the alarm rings | Mark shown anyway; keep pending | Keep pending; it rings once allowed and the app opens | Code review: the reminder was lost for good | Author, after review |
| An unknown sync time (engine starting offline) | Overwrite; keep the last | Keep the last one recorded | Code review: the offline line said "not synced yet" after a real sync | Author, after review |
| Sign-out | Keep settings; clear | Clear settings, shown record and alarm | Another parent may sign in next on this phone | Design, approved |
| Summary in the Family row with only quiet hours on | "Off · quiet …"; "Off" | "Off" | Quiet hours alone ring nothing | Author's call |
| Interval and time pickers | Dialog pickers; − / + steppers | Steppers, half an hour a step | Matches the 1 h to 12 h half-hour range in the design and the bottle form's stepper | Author's call |

## What was done

- `reminders/ReminderPrefs.kt`: settings, the gaps already reminded about, pending reminders and the
  last sync time, over the phone's private preferences.
- `reminders/Reminders.kt`: `nextNotification`, which merges a reminder with its "forgot" question.
- `reminders/ReminderScheduler.kt`: one alarm in step with entries, settings and a running feed
  (`update`, `follow`, `feedRunning`), `fired` when it rings, `arm` after a restart, `clear` on
  sign-out.
- `reminders/ReminderChoices.kt`: the intervals, starting values, switches, steppers and the Family
  row's summary.
- `reminders/AndroidReminders.kt` and the manifest: the alarm, the notification channel and
  notification, the alarm receiver, and re-arming after a restart, an app update, or a clock or time
  zone change.
- `reminders/PhoneTime.kt` and `sync/backend/Backend.kt`: `lastSyncedAt`, the last finished sync on the
  phone's clock.
- `ui/reminders/RemindersScreen.kt`: the screen, with the notification permission asked when a reminder
  is switched on; screenshot tests for off, on and refused.
- `ui/FamilyTab.kt`, `ui/FamilyScreen.kt`, `ui/AppRoot.kt`, `ui/NestBabyApp.kt`, `MainActivity.kt`,
  `NestBabyApplication.kt`: the Reminders row opens the screen; a tapped reminder opens the nappy form or
  the + sheet's feed choices; the scheduler is built and followed in the application.
- README: reminders listed among the features.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Settings, shown record, pending list and sync time survive a restart; sign-out clears them | `ReminderPrefsTest` (8) | Design, "Settings (this phone only)" | Pass | ISOLATED | PASS |
| One notification when a reminder and its "forgot" question coincide | `NextNotificationTest` (6) | Plan, Review Focus 1 | Pass | ISOLATED | PASS |
| One alarm, moved by entries, settings and a running feed; shown once; early alarms show nothing; works from saved state with the app closed; offline line uses the last sync | `ReminderSchedulerTest` (14) | Plan, Review Focus 2 to 5; design | Pass | ISOLATED | PASS |
| 1 h to 12 h in half hours; starting values 3 h, 3 h, 6 h, 22:00 to 07:00 | `ReminderChoicesTest` (9) | Design table | Pass | ISOLATED | PASS |
| Sync instant read on the phone's clock (12:02 UTC is 14:02 in Nicosia in winter) | `PhoneTimeTest` | Time zone rules | Pass | ISOLATED | PASS |
| Tap names map to the right form | `ReminderTapTest` (3) | Design | Pass | ISOLATED | PASS |
| All unit tests | `./gradlew :app:testDebugUnitTest` | No failures | 328 tests, 0 failures | ISOLATED | PASS |
| Style, smells, Android Lint | `ktlintCheck detekt :app:lintDebug` | No findings | No findings | STATIC | PASS |
| Reminders screen looks as intended | Screenshot references recorded and inspected | Design layout | Recorded; Family tab references updated for the new row text | ISOLATED | PASS |
| Full local CI | `scripts/local-ci.sh` | All suites pass | See the PR's results comment | ISOLATED | See PR |
| An alarm rings and the notification shows on a real phone; tap opens the form; re-arm after boot or update | Manual on a device or emulator | Design | Not run: no KVM in this container | DEPLOYED | NOT_ASSESSED |
| Permission prompt and refusal on Android 13 and later | Manual | Design | Not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Device checks above are NOT_ASSESSED: the owner, or the emulator job started by hand, should switch a
  reminder on with a short interval, wait for it, tap it, and reboot with one pending.
- If notifications are turned off in the phone's settings after a reminder was switched on, the
  switch still shows on; reminders wait until they are allowed again. The screen could say so.
- With the app's process gone, a reminder can still ring for a gap the other parent filled, with the
  "last synced" line. Accepted in the design.
- Commit `99b5507` does not compile on its own (it refers to the application's scheduler, added in the
  next commit); squash on merge.
