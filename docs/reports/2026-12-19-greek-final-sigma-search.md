# Report: Greek final sigma in food search

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | branch `claude/project-thread-4u8sn9` |

## Task

Fix the open item from the food pick-list work: search missed Greek words where a sigma was written
the other way (final `ς` against `σ`). The owner first asked why the app keeps Greek at all, since
the app is English only.

## Context

Every food and brand is shown in English. Some carry hidden search words, in Latin letters and in
Greek, so a parent typing on a Greek keyboard still finds the food. Greek writes sigma as `ς` at the
end of a word and `σ` elsewhere. Lowercasing a half-typed capital word such as "ΚΟΤΟΣ" (the start of
"chicken soup" in Greek) ends it in `ς`, which never matched the `σ` inside the full word. Typing
`σ` where the word ends in `ς` failed the same way.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Keep the Greek search words? | Keep and fix the sigma; drop the Greek words; leave as is | Keep and fix | Screens stay English either way; parents in Cyprus often type on a Greek keyboard | Alexandros (decision card) |
| Where to fix | In the search fold; in each alias | In the fold (`ς` to `σ`) | One place covers foods, brands, variations and remembered names | Agent |

## What was done

- `feeding/FoodCatalogue.kt`: `foldForSearch` maps `ς` to `σ` after removing accents, with KDoc.
- `FoodCatalogueTest`: two tests, a half-typed capital word ending in sigma, and a word typed with a
  middle sigma where Greek writes a final one.

Test names stay in ASCII: a Greek letter in a test name broke Gradle's HTML report on a machine
without a UTF-8 locale.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| New tests fail without the fix | `:app:testDebugUnitTest --tests '*FoodCatalogueTest*'` before the change | 2 failures, empty results | 2 failed: expected `[chicken_soup]` and `[fakes]`, got `[]` | ISOLATED | PASS |
| "ΚΟΤΟΣ" finds chicken soup, "φακεσ" finds lentils | Same tests after the change | Both pass (Greek spelling: κοτόσουπα, φακές) | Pass | ISOLATED | PASS |
| Nothing else broke | `scripts/local-ci.sh --no-post` | ktlint, detekt, lint, unit, Kover, PIT (90%), screenshots, build green | All green, PIT 91%; schema, emulator and two-phone suites skipped here | ISOLATED | PASS |
| On a device | Emulator tests | Search works on a phone | Not run (no emulator here; runs in CI) | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Hand-started CI on the branch runs the emulator suite before merging.

## References

- Open item noted in `docs/reports/2026-12-19-formula-brands-and-custom-items.md`.

## Change log

- 2026-12-19: created.
