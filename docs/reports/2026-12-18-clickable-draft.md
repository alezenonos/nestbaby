# Report: Clickable draft of the designed screens

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (PR open; emulator install pending) |
| Related | branch `claude/project-thread-147s3h` |

## Task

"Can you help me deploy the first draft app? Use the images designed for it. Do we have a logo?"
Goal as understood: a version of the app on the emulator that looks and clicks like the designed
screens, with the nest logo as its icon.

## Context

The app showed one "Hello, nestbaby!" placeholder. The launcher icon (a baby's head in a nest)
was already in the app. Fourteen screens had been designed as mock-ups with sample data (baby Mia,
parents Alex and Sam). Sign-in, sync and storage are planned build steps that do not exist yet.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What the draft shows | Install today's placeholder; build the designed screens first | Build the main designed screens over sample data | The designs only show on a device once built | Alexandros (decision card) |
| Which screens | All 14; the everyday loop | Today, Timeline, Memories, Family, the + sheet, Bottle, Nappy, feed timer | The logging loop is what a parent touches daily; sign-in, invite, import and reminders depend on unbuilt steps | Agent |
| Data | Local database now; in-memory sample data | In memory, seeded with a sample day relative to "now" | Storage and sync have their own designs and build steps; a throwaway database would pre-empt them | Agent |
| Navigation | Navigation library; plain state | Plain Compose state, no new dependency | Four tabs and three forms do not need a library yet | Agent |
| Not-yet-built kinds in the + sheet | Hide; show disabled | Show disabled, marked "soon" | Keeps the designed layout and says honestly what is missing | Agent |
| Fonts | Bundle the designs' fonts; system font | System font with the designs' colours and weights | No new assets or downloads for a draft | Agent |

## What was done

- `logbook/`: entry types with their list-row text, the day summary, grouping by day, category
  filter, bottle amount stepper, running-feed finishing, date/time/age formatting, sample data.
  All unit tested (JUnit 5), written test first.
- `ui/`: theme colours from the designs, Today, Timeline (filters), Memories, Family (read-only),
  the "What happened?" sheet, Bottle, Nappy and feed-timer forms; 15 stroke icons as vector
  drawables. Saving a form adds the entry to the in-memory log and returns to Today.
- The placeholder greeting, its test and its screenshot were removed; nine screenshot tests were
  added; the device test now logs a nappy through the + sheet.
- README and CLAUDE.md describe the draft.

## Verification / evidence

- `./gradlew ci` green locally in the cloud container (unit tests, ktlint, detekt, Lint, Kover
  verify, screenshot validation).
- Screenshot references recorded and inspected by eye.
- The device test (`MainActivityTest`) was not run locally: the container has no emulator. It runs
  in the CI integration job.

## Outstanding / next steps

- Nothing persists: closing the app resets to the sample day. The timer stops if the app closes.
- Solids, medicine, temperature, vaccine and memory forms; entry detail and editing; sign-in,
  family, import and reminders screens are not built.
- Install on Alexandros's emulator (in progress in the thread).

## References

- Designed screens (private design canvas) and the app blueprint in
  `docs/superpowers/specs/2026-12-18-app-blueprint.md`.

## Change log

- 2026-12-18: created.
