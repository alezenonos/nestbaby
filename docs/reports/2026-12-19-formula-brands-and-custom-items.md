# Report: Formula brands, variations and remembered items

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, awaiting review |
| Related | branch `claude/project-thread-4u8sn9`; design `docs/superpowers/specs/2026-12-19-formula-brands-and-custom-items-design.md` |

## Task

The owner asked which milk brands and foods the pick-lists hold, and said adding custom items must be
easy. He then asked for brand variations (his examples: a brand's "Gold" and "Goat" lines) and for a
wider search of brands and kinds sold in Cyprus, Greece and the UK, organic included.

Goal as understood: put formula brands and their variations on the bottle form, and make anything a
parent types come back next time without a separate list to manage.

## Context

The catalogue (`feeding/FoodCatalogue.kt`, PR 8) already held 13 brands and the formula kinds, but no
screen showed them: the bottle form offered only formula or expressed milk. The solids form offered
built-in foods; a typed food was saved on its entry but not offered again.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How custom items are kept | Read from past entries; a managed list in settings (new synced table) | Read from past entries | No new table or live database change; entries already sync to both phones | Owner (decision card, "Yeah we should add them") |
| Variations | Brand only; brand plus variation | Brand, then that brand's variation | Owner asked for variations | Owner |
| Which brands | First 13; a wider survey | 25 brands, 21 with variations, from Greek and Cypriot pharmacy and supermarket listings and a February 2026 UK survey of formula on sale | Owner asked for a wider search and approved the result ("Yes") | Owner |
| Soya formula | Keep as a variation; leave out | Left out of variations (the kind stays in the type list) | None found on sale in the UK or Greece | Agent, stated in the design |
| Stage numbers | Ask; leave out | Left out | The amount is what is logged | Agent, in the approved design |
| Formula kinds | On the entry; in the catalogue | In the catalogue, per variation | Derivable from the variation; nothing extra stored | Agent |
| Order of remembered names | Most used first; newest first | Newest first | Matches how medicine and vaccine names already work. The one-page visual said "most used first": this differs from it | Agent; flagged to the owner |
| Starting point of a new bottle | Empty; last formula | Last formula bottle that named a brand | In the approved design | Owner |
| Typing in the brand field | Clears the variation; keeps it | Only tapping another brand's chip clears it | Review finding: a typo fix wiped a saved variation | Agent, after code review |

## What was done

- `feeding/FoodCatalogue.kt`: `FormulaBrand` (brand plus variations, built on each read); `FoodOption.kinds`; 25 brands; four
  new formula types (organic, hungry baby, constipation relief, premature); `variationsOf(brand)`.
  Released brand ids are unchanged.
- `feeding/Remembered.kt`: `foodsUsed`, `brandsUsed`, `variationsUsed`, `lastFormula` over the
  logbook, and `suggest`, which merges remembered names with the built-in list.
- `logbook/Entry.kt`, `EntryDetails.kt`: a bottle carries optional `brand` and `variation`, shown as
  "Formula · Brand Variation" and stored as optional `details` keys.
- `ui/Forms.kt`, `ui/FeedForms.kt`, `ui/NestBabyApp.kt`: bottle form gains the brand and variation
  picker for formula; solids form offers remembered foods first. The bottle's amount row now uses the
  existing `Stepper` (same look) to keep the screen under detekt's length limit.
- Screenshot tests: bottle with a remembered formula, solids with a remembered food; the empty bottle
  reference changed (brand field now shows).
- Docs: design note, README, the stored-data table in the logging database design.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Tests were written before the code | Ran the new tests with the production changes stashed | Compile failures | 14 compile errors | ISOLATED | PASS |
| Catalogue holds the surveyed brands, variations and kinds | `FoodCatalogueTest` | Values from the approved survey | Pass | ISOLATED | PASS |
| Brand and variation are stored, read back, and old bottles still read | `EntryRowsTest`, `EntryTest` | Design's details table | Pass | ISOLATED | PASS |
| Remembered names and suggestions | `RememberedTest` | Approved design | Pass | ISOLATED | PASS |
| Style, smells, lint, unit tests, coverage, screenshots, debug build | `scripts/local-ci.sh --no-post` | All green | See PR comment table | ISOLATED | PASS (see PR) |
| Mutation testing at 90% | `./gradlew :app:pitestDebug --rerun` | ≥ 90% | See PR | ISOLATED | PASS (see PR) |
| Forms behave on a phone | Emulator tests | Pass | Not run here (no KVM) | INTEGRATED | NOT_ASSESSED |
| Both phones see the same remembered items | Two-phone sync test | Pass | Not run (live services; runs on main) | DEPLOYED | NOT_ASSESSED |
| Brand list matches real shelves | Owner's check in shops | Complete | Cyprus coverage thin (titles only) | EXTERNAL | PARTIAL |

After merging main, mutation testing first scored 89%. Survivors in the new catalogue code sat in its
one-time initialisation, which PIT's mutants never re-run. The brand list is now built on each read, so
those mutants run and are killed; one more assertion (a nappy without a rash reads back as such) kills a
survivor that was already on main. The two survivors left in the new files are on lines past the end of
the file, in inlined standard-library code.

## Outstanding / next steps

- Seven brands are brand only: their variations are typed until added.
- Removing or renaming a remembered item means editing the entries that used it.
- Formula kinds are not yet used in summaries.
- Still open from PR 8: search does not fold the Greek final sigma (fixed later, see `2026-12-19-greek-final-sigma-search.md`).

## References

- Survey sources: Greek pharmacy listings (tofarmakeiomou.gr, touriki.gr, pharmacy2go.gr), Cypriot
  listings (Alphamega, a Nicosia pharmacy on Wolt), First Steps Nutrition Trust UK formula costs
  (February 2026), Which? formula guide.

## Change log

- 2026-12-19: created.
