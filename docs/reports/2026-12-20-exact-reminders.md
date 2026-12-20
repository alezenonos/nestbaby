# Report: reminders ring on time when the phone allows it

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | QA run of 2026-12-20 (reminder timing, PARTIAL); branch `feat/exact-reminders` |

## Task

The QA run found that the Reminders screen said a reminder "may ring a few minutes late", while the
inexact alarm the app used can be held back for much longer while the phone is idle (about an hour).
Alexandros: "We could have both options..if the permission is accepted we go with exact otherwise
approximation would still work as fallback. It should be clear though which one is in effect."

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Exact or approximate | One or the other; both | Exact when allowed, approximate otherwise | Owner's words above | Owner, 2026-12-20 |
| Which permission | `USE_EXACT_ALARM` (granted at install); `SCHEDULE_EXACT_ALARM` (the parent allows it) | `SCHEDULE_EXACT_ALARM` | Android reserves `USE_EXACT_ALARM` for apps whose core is alarms, and app stores audit it; reminders are one feature here. The owner also chose a permission the parent accepts | Agent, from Android's documentation |
| Saying which is in effect | A line on the Reminders screen; a notification; a setting | A line at the foot of the Reminders screen, plus a button to the phone's "Alarms & reminders" page when approximate | Where the old "a few minutes late" line was; one tap to change it | Agent |
| Asking for it | Ask when a reminder is switched on; offer it on the screen | Offer it on the screen | Not a pop-up in the way; the screen always says the timing | Agent; easy to change |

## What was done

- `reminders/AlarmTiming.kt`: the two timings and their lines; `AlarmTimingTest`, written first.
- `reminders/AndroidReminders.kt`: `setExactAndAllowWhileIdle` when exact alarms are allowed, else
  `setAndAllowWhileIdle` as before. The restart receiver also sets the alarm again when the parent
  allows exact alarms, so the next reminder rings on time.
- `AndroidManifest.xml`: `SCHEDULE_EXACT_ALARM`, and the permission broadcast on the restart receiver.
- `ui/reminders/RemindersScreen.kt`: the foot line says "Reminders ring on time." or "While the phone is
  idle, a reminder may ring late. Allow "Alarms & reminders" for NestBaby to ring them on
  time." with an "Allow on-time reminders" button. Back from the phone's page, the screen reads the
  timing again and sets the alarm again. The screen's note and timing travel together (`Notes`) to keep
  the parameter list within detekt's limit.
- Screenshots: new `RemindersApproximateScreenshot`; the other three re-recorded with the new line.

## Verification / evidence

| Claim | Command or check | Expected (owner's rule) | Actual | Evidence class | Status |
|-------|------------------|-------------------------|--------|----------------|--------|
| Tests fail first | `AlarmTimingTest` before the code | Fail | Did not compile | ISOLATED | PASS |
| Timing follows the permission; lines say which | `AlarmTimingTest` | Exact: on time. Otherwise: may ring late (no promised limit), and how to allow it | Pass | ISOLATED | PASS |
| Without the permission | QA emulator (Android 16), this build | Approximate line and button | As expected | INTEGRATED | PASS |
| The button opens the right page | Tap it | Android's "Alarms & reminders" page for NestBaby | "Allow setting alarms and reminders" | INTEGRATED | PASS |
| With the permission | Allow it there, come back | "Reminders ring on time." | As expected; permission then reset to its default | INTEGRATED | PASS |
| An exact alarm is actually set | `dumpsys alarm` with a reminder pending | Exact alarm | Not checked: needs a reminder on and notifications allowed on the real family's phone | INTEGRATED | NOT_ASSESSED |
| A reminder rings on time while the phone dozes | Device | On time | Not run | INTEGRATED | NOT_ASSESSED |
| Style, Lint, unit tests | ktlint, detekt, Lint, `testDebugUnitTest` | Pass | Pass | STATIC / ISOLATED | PASS |
| Full local suites | `scripts/local-ci.sh` | Green | See the PR comment | ISOLATED | See PR |
| CI on the branch | GitHub Actions, emulator workflow started by hand | Green | Pending | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- A store listing will need to say why the app asks for "Alarms & reminders".
- The QA emulator now runs this branch's build.

## References

- QA one-pager of 2026-12-20; Android: AlarmManager, "Schedule exact alarms".

## Change log

- 2026-12-20: created.
- 2026-12-20: the approximate line no longer promises "up to an hour"; Android sets no upper bound while the phone dozes (Codex review).
