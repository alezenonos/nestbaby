# Report: Pick the birth date on a calendar

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Branch `claude/project-thread-2sz8wi` |

## Task

Alexandros, on the "wrong or future date" screen: "Date should have an easy standard way of allowing the user to pick the birth date as per best design patterns and practices". Then, on the list of open items: "Let's implement the ones you can".

## Context

The baby's profile asked the parent to type the birth date as day-month-year and showed an error for a mistake. Every other date in the app is picked on the platform's standard calendar.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the date is entered | typed text; calendar; three wheels | the app's existing calendar dialog | The platform's standard, already used for memories and entries; its pencil button still lets a parent type a date | Proposed by the agent, accepted by the human ("implement the ones you can") |
| Day the calendar opens on | today; no selection | today | Most parents set this up soon after the birth | Agent, stated in the proposal |
| Before a date is picked | today filled in; empty | empty ("Pick a date") | A wrong birth date saved unnoticed is worse than one more tap | Agent |
| Date after today | not offered; not offered and also refused on save | both | The rule stays unit-tested where the profile is saved | Agent |

This replaces the 2026-12-19 decision to use a text field (report 2026-12-19 family screens).

## What was done

- `BabyProfileScreen`: a "Birth date" button that opens `DateDialog`; the picked date reads as day-month-year.
- `DateDialog` (shared with memories and entries): its confirm button is off while the dialog holds no valid date, for example half a typed one. Before, tapping it did nothing.
- `FamilyFlow.saveProfile` takes a date instead of text; `parseBirthDate` and its tests are gone with the text field.
- Screenshots: the profile, no date picked, and the open calendar.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| No date, or one after today, is said without asking the server; today is accepted | `FamilyFlowTest`, failing to compile before the change | accounts design: "birth date (day-month-year; not in the future)" | passes | ISOLATED | PASS |
| Days after today are greyed out | `BabyProfilePickDateScreenshot`, today set to 20-10-2026 | 21 to 31 greyed | greyed | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
| Tapping through the picker on a phone, typing a date, large font, screen reader | | | not checked | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Try the picker on a phone in the next emulator QA run.

## Change log

- 2026-12-21: created.
