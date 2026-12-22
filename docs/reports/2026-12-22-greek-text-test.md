# Report: A test that Greek text typed into the app shows as typed

| | |
|---|---|
| Date created | 2026-12-22 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Branch `test/greek-text`; QA runs of 20 to 22 Dec |

## Task

Greek was left NOT_ASSESSED in both emulator QA runs. The app's own words are English only (there is no Greek translation), so what can be checked is Greek that a parent types. The emulator tools used for manual QA can type only Latin letters, so this is an automated test instead.

## Context

Parents in Cyprus will type medicine names, foods, memory titles and notes in Greek. Nothing checked that such text survives the forms and shows whole.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to check | by hand on the emulator; an instrumentation test | instrumentation test | `adb input text` cannot send Greek; a test repeats on every run | Agent (go-ahead from the project coordinator) |
| What to type | lower case only; accents, capitals, punctuation | accented lower case, capitals, guillemets and a digit | The cases most likely to be mangled | Agent |
| Which fields | every text field; a name and a note | a medicine name (shown on Today and Timeline) and a memory's title and note | One short single-line name and one free-text note cover both kinds of field | Agent |

## What was done

- `app/src/androidTest/.../ui/GreekTextTest.kt`: two tests over the whole app with its sample store.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A Greek medicine name shows as typed on Today and Timeline | `GreekTextTest` on the managed device | the exact string typed | 2 tests, 0 failures | INTEGRATED | PASS |
| A Greek memory title and note show as typed | same | the exact strings typed | same run | INTEGRATED | PASS |
| Greek survives the synced database and the server | | | not checked: these tests use the in-memory store | INTEGRATED | NOT_ASSESSED |
| Greek at 200% font, or long Greek words in tiles | | | not checked | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- A Greek round trip through `DatabaseEntryStore` and the two-phone sync would close the remaining gap.
- The app is not translated into Greek; that is a product decision, not covered here.
