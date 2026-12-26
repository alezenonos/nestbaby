# Report: one forgiving search over milks and foods

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review; to merge after the full test build) |
| Related | branch `claude/project-thread-1b97e4`, earlier pick-lists in PR 39 |

## Task

"We should have a bigger list of food, and milk. Whilst typing a new milk, if we have it in the list we should
recommend it so a duplicate entry won't happen. Also, if a parent adds a new milk brand or type, it must be saved
somehow as they will likely use it again."

## Context

Remembering a typed milk already existed. It didn't help, because brand and variation were two fields and the
search wanted every letter right: a milk's whole name, or one wrong letter, found nothing, and the misspelled name
was saved as a new milk. This cause was found by reading the code, not by repeating it on a phone.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to pick a milk | longer lists only; a managed list; one search over whole names | one search | one tap, no new table | Alexandros, from a clickable sketch |
| Where the food search sits | under the foods; fixed at the top | fixed | it moved as the foods changed | Alexandros |
| A food typed close to a listed one | save it; ask; correct it | ask on Save | no duplicate by accident, nothing changed unasked | Alexandros |
| Other milks | formula and expressed only; cow's, goat's and oat too | all five | babies move on to them | Alexandros, in the sketch |
| How forgiving | a wrong letter from 4 letters, two from 6 | as the sketch | tried on real misspellings | agent |
| Near names once a listed one is spelled as typed | show; leave out | leave out | "carrot" also brought up carob syrup | agent, differs from the sketch |
| Matching milks shown | 6 as in the sketch; all | all | six would hide some variations and invite a duplicate | agent, differs from the sketch |
| A family's first bottle | start on "Formula, no brand"; ask the milk first | ask first | as before this change: nobody saves the wrong milk unseen | agent, from the review |
| A new milk that starts with a listed brand | whole name as brand; split | split | stored like the listed ones | agent |

## What was done

- `feeding/NameSearch.kt`: the search, shared by milks and foods.
- `feeding/FoodCatalogue.kt`: 33 brands (from 25), 123 foods (from 43); the group "First foods" became "Cereals,
  bread and pasta" and strained yoghurt moved to dairy. No id changed.
- `feeding/BottleMilk.kt`, `ui/MilkPicker.kt`, `ui/BottleForm.kt`: one list of whole names on its own screen.
- `logbook/Entry.kt`: `Milk` gained cow's milk, goat's milk and oat drink. An import still asks only "Formula or
  expressed?" about bottles that don't say.
- `feeding/Foods.kt`, `ui/FeedForms.kt`, `ui/Forms.kt`: the fixed search, "Add … as a new food", the question.
- `ui/FoodPicker.kt` holds the foods, their search and the question, so the solids form stays short.
- Removed what only the old brand and variation fields used.

New names come from pharmacy, supermarket and shop listings and the NHS weaning pages, read on 2026-12-26. Some
shops list only part of their range, and Blemil rests on one shop's search summary. The Greek and Cypriot dishes
and some everyday foods are the agent's additions, shown to the owner in the sketch.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Search, lists, new names and the close match rule behave as designed | `:app:testDebugUnitTest` | the design's examples | all pass | ISOLATED | PASS |
| The screens look as the sketch | screenshot tests, looked at by the agent | the approved sketch | 4 new and 9 changed pictures, no others | ISOLATED | PASS |
| Style, code smells, Android Lint, 80% coverage | `scripts/local-ci.sh`; Lint again after a refused download | all pass | pass | STATIC | PASS |
| Tests notice small code changes | `:app:pitestDebug` | at least 90% | 90% | ISOLATED | PASS |
| Backup script | `supabase/backup/test.sh` | pass | stopped: the container's `age` tool is too old; nothing here touches it | ISOLATED | BLOCKED |
| Typing, adding and the question work in the running app | `QuickLoggingTest` on GitHub's emulator, commit 13565cd | the design | pass | INTEGRATED | PASS |
| It works on a real phone with its keyboard open | by hand | the design | not run | DEPLOYED | NOT_ASSESSED |

A review of the diff before the pull request found six faults, all fixed with tests: "breast milk", "S26" and
"zucchini" could be added as new names, hyphens hid matches ("lactose-free"), a first bottle could be saved as formula
unseen, and the style check failed.

The automated review of the pull request found two more, both fixed with tests: a brand's other name with a listed
variation ("NouNou Comfort") could be added as new, and a name typed without its spaces was not found.

Merged with the features that land before it (food marks, dark screen, nappy photos, night plan and others). The
solids form now holds both the search and how each food went down; "Add … as a new food" replaces that form's own
"Add" button, and a typed food has to be added or tapped before it can be marked. The four solids pictures were
drawn again and looked at. The emulator result above is from before this merge; the pull request has the new run.

## Outstanding / next steps

- **An older version of the app can't read a bottle of cow's milk, goat's milk or oat drink** that a newer one
  logged: it leaves that bottle out until it is updated. Both parents should update before using them.
- A milk that is added is always kept as a formula, so "soya milk" reads "Formula · soya milk".
- A misspelled milk or food in old entries stays among "Your milks" or "Your foods" until those are corrected.
- `FoodCatalogue.milks` and `formulaTypes` are still used by no screen, as before; left as they were.
- PR 161 changes the solids form as well (how each food went down). Whichever merges second brings in the other;
  the "Add … as a new food" button can take the place of its "Add".
- An unmerged fix that moves the old brand suggestions above their field is no longer needed for the bottle form.

## References

- Design: `docs/superpowers/specs/2026-12-26-milk-and-food-search-design.md`
- Plan: `docs/superpowers/plans/2026-12-26-milk-and-food-search.md`

## Change log

- 2026-12-26: created.
