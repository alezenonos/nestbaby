# Report: the dose units stay clear of the keyboard

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | found by Alexandros on his phone, 2026-12-25 |

## Task

While a dose is typed, the keyboard covers the units, so he had to close it to pick ml. Fix it, and look for the same in
the other forms. Each fix has its own pull request.

## Context

The units were below the amount. With the number keyboard open, only the top edge of them showed over Save. Main still
had it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Units under the keyboard | put the units over the amount; a menu inside the amount field; scroll the form further | over the amount | Medicine names and foods are already over their fields. A menu costs a tap more, and scrolling depends on the keyboard | Agent |
| The suggested brands and variations of formula | leave; the same fix | the same fix | They had the same fault, in the other form that offers something for what is typed | Agent |

## What was done

- `ui/HealthForms.kt`, `ui/FeedForms.kt`: the units, and the suggested brands and variations, are over the field they go
  with.
- The other forms were read for it and have nothing below a typed field that goes with it. The bottle amount is at the
  top and its unit is fixed.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The unit and the brand can be tapped right after typing, in the room his phone leaves over the keyboard | `TypingRoomTest` (emulator, GitHub only; not seen failing first, as there is no emulator here) | picked without scrolling | see the pull request | INTEGRATED | NOT_ASSESSED |
| The forms look right | screenshot tests, looked at | units and brands over their fields | as expected | ISOLATED | PASS |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- A look on his phone, in the next test build.

## References

- `docs/reports/2026-12-25-type-bottle-amount.md`

## Change log

- 2026-12-25: created.
