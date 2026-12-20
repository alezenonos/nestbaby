# Report: a new formula brand blanks the variation

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | Issue #50; branch `fix/new-brand-blanks-variation` |

## Task

Fourth of the one-PR-each fixes from the emulator QA run of 2026-12-20: issue #50.

## Context

On the Bottle form (formula), tapping another brand's chip cleared the variation, but typing a new
brand kept it. In QA, typing "Kendamil" after picking Aptamil Advanced left "Advanced" as Kendamil's
variation.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| When the variation clears | Only on a chip tap (old); whenever the brand changes to a different brand, typed or tapped | Whenever it changes to a different brand | "Match whatever is typed to an existing brand but keep the type blank" | Owner, 2026-12-20 |
| What counts as the same brand | Exact text; same text ignoring case, accents and spaces at the ends | Ignoring case, accents and end spaces (the app's existing search folding) | "aptamil" is still Aptamil | Agent |
| One-tap chips for recent brand and variation pairs | In this PR; separately | Not in this PR | Suggested to the owner; no answer yet, and it is new behaviour | Owner to decide |

## What was done

- `feeding/Remembered.kt`: `variationFor(brand, before, variation)` keeps the variation only while the
  brand is still the same.
- `ui/FeedForms.kt`: picking and typing both go through it. The comment that said typing keeps the
  variation is updated.
- `RememberedTest`: two tests, written first.

## Verification / evidence

| Claim | Command or check | Expected (owner's rule) | Actual | Evidence class | Status |
|-------|------------------|-------------------------|--------|----------------|--------|
| Tests fail first | `RememberedTest` before the code | Fail | Did not compile: `variationFor` missing | ISOLATED | PASS |
| A different brand blanks the variation: another brand, a brand being typed ("Aptami"), an empty brand | `RememberedTest` | "" | "" | ISOLATED | PASS |
| The same brand keeps it, whatever the case or end spaces | `RememberedTest` | "Advanced" | "Advanced" | ISOLATED | PASS |
| Style, Lint, all unit tests | ktlint, detekt, Lint, `testDebugUnitTest` | Pass | Pass | STATIC / ISOLATED | PASS |
| Full local suites, mutation testing | `scripts/local-ci.sh` | Green | See the PR comment | ISOLATED | See PR |
| On a device | Emulator | Typing a new brand blanks the variation | Not run | INTEGRATED | NOT_ASSESSED |
| CI on the branch | GitHub Actions | Green | Pending | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Correcting a typo in the brand (deleting a letter) now also clears the variation, because the
  brand is different for that moment. That follows the rule; say if it should wait until the brand
  matches a known one.
- One-tap recent pairs: waiting for the owner.

## References

- Issue #50 and its comments.

## Change log

- 2026-12-20: created.
