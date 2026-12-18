# Report: food and formula pick-lists

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (pick-lists and search; no screens yet) |
| Related | Spec `docs/superpowers/specs/2026-12-18-food-catalogue-design.md` |

## Task

"Need to have options for food, solids and milk powder found in EU/UK commonly. I would focus on
making sure we include Cyprus and Greek foods that babies eat." Goal: built-in pick-lists for the
bottle and solids forms, with Cypriot and Greek weaning foods well covered.

## Context

The app has no feeding screens or on-device store yet. The scope spec lists bottle (formula or
expressed milk), breastfeeding and solids, English only, metric units, and "records, not advice".

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Contents of the lists | Proposed list | Approved as proposed | Covers common EU/UK foods plus Cypriot and Greek dishes | Human |
| Formula brands | Types plus brands; types only | Types plus 13 common brands | Parents think in brands; picking one is fastest | Human |
| Where the lists live | In the app; on the server; free text only | In the app as code | Offline, versioned and testable | Agent |
| Advice | Age or allergy flags; none | None; honey left out | Product principle: records, not advice | Agent |
| Greek names | Labels; search aliases | Search aliases in Greek and Latin letters | App is English only, but Cypriot parents may type Greek | Agent |
| Remembering typed foods | Now; with the feeding form | With the feeding form | Needs the on-device store, which does not exist yet | Agent |

## What was done

- `app/src/main/kotlin/com/alezenonos/nestbaby/feeding/FoodCatalogue.kt`: `FoodOption`, `FoodGroup`,
  `FoodCatalogue` (milks, formula types, formula brands, solids by group) and `search`.
- `app/src/test/kotlin/com/alezenonos/nestbaby/feeding/FoodCatalogueTest.kt`: 14 tests, written
  first and seen failing (compilation) before the code existed.
- The design note and this report.

## Verification / evidence

- `./gradlew ci` (ktlint, Android Lint, unit tests, debug build) green locally in a cloud container:
  15 tests, 0 failures. Maven Central rate-limited the container, so dependencies came from a
  Central mirror through a local Gradle init script that is not part of the repository.
- CI on the branch: pending the pull request.

## Outstanding / next steps

- Feeding form screens that use these lists.
- Remembering typed foods and brands (needs the on-device store).
- Brand list upkeep as products change.

## References

- Greek weaning practice: https://www.mitera.gr/en/health-articles/for-the-child/weaning-gradual-introduction-of-creamy-and-other-solid-food-to-a-babys-diet/
- Cypriot trahanas: https://cyprusalive.com/how-to-make-perfect-trahanas-soup

## Change log

- 2026-12-18: created.
- 2026-12-18: wrapped three lines over the new 120-character limit after the stricter checks landed on main (layout only).
