# Report: Android emulator smoke test

| | |
|---|---|
| Date created | 2026-12-16 |
| Last edited | 2026-12-16 |
| Author | GitHub Copilot (Auto mode) |
| Human partner | alezenonos |
| Status | Complete |
| Related | `d67215f` (`chore(repo): initialise the Android project, docs and CI`) |

## Task

The human asked whether the app could be tested on an Android simulator on macOS.

Restated: boot an available Android Virtual Device, install and launch the debug APK, and verify
that the app displays its current placeholder screen.

## Context

The repository is an Android app at the skeleton stage. An AVD named
`Medium_Phone_API_37.0` and the Android SDK emulator/adb tools were available. No emulator or
physical Android device was connected before the test.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Test target | Physical device; available AVD | `Medium_Phone_API_37.0` | The request specified a simulator, and no devices were connected | Agent |
| Test scope | Launch smoke test; broader feature tests | Launch smoke test | The app currently contains only a placeholder screen and no tracking features | Agent |

## What was done

- Booted `Medium_Phone_API_37.0` (Android 37.0, arm64).
- Installed `app/build/outputs/apk/debug/app-debug.apk` on emulator `emulator-5554`.
- Launched `com.alezenonos.nestbaby/.MainActivity`.
- Confirmed `MainActivity` was the resumed foreground activity and visually checked a 1080x2400
  screenshot showing “Hello, nestbaby!”.
- Shut down the emulator after the test. No physical device was used and no repository app code
  was changed.

## Verification / evidence

| Command or observation | Result |
|---|---|
| `emulator -list-avds` | Listed `Medium_Phone_API_37.0` |
| `adb devices -l` before launch | No connected devices |
| `adb wait-for-device` and `getprop sys.boot_completed` | Emulator booted successfully |
| `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk` | `Success` |
| `adb -s emulator-5554 shell monkey -p com.alezenonos.nestbaby 1` | One launch event injected |
| `adb -s emulator-5554 shell dumpsys activity activities` | `com.alezenonos.nestbaby/.MainActivity` was `topResumedActivity` |
| `adb -s emulator-5554 shell pidof com.alezenonos.nestbaby` | Process ID `3151` while running |
| Emulator screenshot | Displayed “Hello, nestbaby!” at 1080x2400 |
| Selected `AndroidRuntime` / activity logcat output | No matching crash output |
| `adb devices -l` after shutdown | No connected devices |

## Outstanding / next steps

- This verifies installation, launch and rendering of the placeholder only; no tracking features
  exist to exercise yet.
- The emulator was shut down after the check. It can be started again with
  `emulator -avd Medium_Phone_API_37.0`.

## References

- AVD: `Medium_Phone_API_37.0`
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

## Change log

- 2026-12-16: created.
