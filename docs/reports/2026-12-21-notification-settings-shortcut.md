# Report: A way to the notification settings after a refusal

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Issue #75, branch `feat/notification-settings-shortcut` |

## Task

From the second emulator QA run (https://claude.ai/artifact/94NRRKAfPX21hd6YH3rSyT). Alexandros asked to raise issues for what QA found and to fix each one following best practice, one PR each.

## Context

When a parent refuses notifications, the Reminders screen says to allow them in the phone's settings, but gives no way there. After two refusals Android stops showing its own prompt, so the settings page is the only way back.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where to send the parent | app details page; the app's notification page | `ACTION_APP_NOTIFICATION_SETTINGS` (API 26+, our minimum) | One tap from the switch that matters | Agent |
| When to show it | always while notifications are off; only after a refusal | after a refusal (with the refusal note) | That is when the screen asks the parent to act; elsewhere it would be noise | Agent |
| Coming back | do nothing; clear the note if now allowed | clear the note | The note would otherwise say something no longer true | Agent |

## What was done

- `ui/reminders/RemindersScreen.kt`: `Notes.onOpenNotificationSettings`; an "Open notification settings" button under the refusal note; the host opens the page and clears the note on return if notifications are now allowed.
- `RemindersRefusedTest` (androidTest): the button shows after a refusal and calls its action; it does not show otherwise.
- `RemindersRefusedScreenshot` reference re-recorded with the button.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Test fails first | compile androidTest before the code | fails | "No parameter with name 'onOpenNotificationSettings'" | STATIC | PASS |
| Button after a refusal, not otherwise | `RemindersRefusedTest` on the managed device | 2 pass | 2 tests, 0 failures | INTEGRATED | PASS |
| The button opens the phone's page | manual check on the emulator | the NestBaby notification page opens | not yet run (next QA run) | INTEGRATED | NOT_ASSESSED |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
