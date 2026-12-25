# Report: type the amount of a bottle

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, waiting for the owner's review |
| Related | Branch `claude/project-thread-8bgaxq` |

## Task

"It would be nice to be able to manually type the ml in the bottle. For example today she had 300ml and
had to go through the arrows to get to 300." So: the amount can be typed, and the − and + buttons stay.

## Context

The bottle form started at the last amount and offered three usual amounts. Anything else took a tap on −
or + for every 10 ml.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where to type | A separate field; the big number itself | The big number, in a box so it looks like a field | Nothing is added to the form | Agent |
| What a tap does | Put the cursor after the old number; empty the field | Empty it, with the old amount in grey | "300" can be typed at once; typing nothing keeps the old amount | Agent |
| Largest amount | No limit; the stepper's 400 ml | 400 ml, with a message | The limit the form already had; it catches a slip such as 450 for 45 | Agent |
| Other steppers | Change them too; bottle only | Bottle only | The request is about the bottle | Owner's request, scope kept |

## What was done

- `ui/BottleAmount.kt`: the amount is a number field between the buttons. Tapping a button or a usual
  amount ends the typing.
- `ui/Forms.kt`: `Stepper` also takes any content between its buttons.
- The usual amounts wrap to a second line at the largest font: the new drawing showed the third one breaking
  inside its number.
- A bottle that already had no amount, or more than 400 ml, can still be saved unchanged.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Only digits are kept, and 1 to 400 ml can be saved | `BottleAmountTest`, seen failing first | 300 is kept; 401 is refused | As expected | ISOLATED | PASS |
| The form looks right, also at the largest font and without an amount | Screenshot tests, looked at | Whole number and "ml" between the buttons | As expected | ISOLATED | PASS |
| Typing 300 over 200 saves 300, and + then gives 310 | `QuickLoggingTest` on an emulator | 300, then 310 | See the pull request | INTEGRATED | See the pull request |
| The keyboard on a real phone | Not tried | Number keyboard, Save above it | | | NOT_ASSESSED |

## Outstanding / next steps

Breastfeed minutes, solids grams and temperature can still only be stepped.

## References

- `docs/reports/2026-12-25-quick-buttons.md`

## Change log

- 2026-12-25: created.
