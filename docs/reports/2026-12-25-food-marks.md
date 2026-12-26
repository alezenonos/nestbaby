# Report: How each food went down

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | PR 161, built on the dark screen, PR 155 |

## Task

The second of three improvements Alexandros approved ("Yes, all three as drawn"), one pull request each:
a parent can say how each food of a meal went down, and a reaction can lead to the baby's allergies.

## Context

A meal held its foods as one line of text, with a rough size. The allergies are kept in the health
profile, which only parents change.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What can be marked | | Loved it, OK or Not keen, and "Had a reaction" with what was seen; all optional | The approved plan | Owner |
| First time a food is logged | Tick it; work it out | Worked out from the log, and only shown | Nothing to tap, nothing to get wrong | Owner, in the plan |
| After a reaction | Add the allergy; ask; nothing | Ask a parent once, then open the usual allergy form with the food filled in | The app never decides that something is an allergy and gives no advice | Owner, in the plan |
| Guests | | See a reaction in the log, and are not asked about allergies | Only parents keep the allergies | Owner, in the plan |
| Where marks are kept | New columns; the entry's free details | The entry's details | No database change | Agent |
| When to ask | From each form; where entries are saved | Where entries are saved (`ReactionWatch`) | One place covers new and edited meals, and it asks only after the save | Agent |
| Length of the note | | 300 characters | Room for a sentence or two; a limit picked by the agent | Agent |

## What was done

- `logbook/FoodMark.kt`: a mark and how it is kept; `Entry.Solids` carries the marks, and its row in the
  log says which food had a reaction.
- `feeding/FoodMarks.kt`, `feeding/ReactionWatch.kt`: which foods are new, which marks a meal keeps, and
  which reactions are new.
- `ui/FoodMarkCard.kt`: a card for each picked food on the solids form. A typed food has an "Add" button,
  so it gets a card too.
- `ui/EntryScreen.kt`: "How it went down" on a meal.
- `ui/family/ReactionHost.kt`: the question, and the allergy form behind it.
- The saved copy keeps the marks, and its readable table names them.
- README, product scope, logging design and privacy policy updated. No database change.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Marks are kept, read back, and dropped with their food; the first time is worked out | `FoodMarksTest`, `EntryRowsTest`, `EntryTest` | The approved plan | As expected | ISOLATED | PASS |
| Marks survive a rotation and a saved copy | `SurvivesRecreationTest`, `FamilyCopyTest` | Nothing lost | As expected | ISOLATED | PASS |
| Only a new reaction, to a food not on the allergies, is asked about, after the save | `ReactionWatchTest` | The approved plan | As expected | ISOLATED | PASS |
| The cards fit, also at the largest text and in the dark | Screenshots, looked at | Nothing cut off or unreadable | As expected | ISOLATED | PASS |
| Style, Lint, unit tests, coverage, mutation testing, screenshots, debug build, schema, backup and photo tests | `scripts/local-ci.sh` | Green | All green | ISOLATED | PASS |
| Code smells | `./gradlew :app:detektMain :app:detektTest` | Green | Failed once on a long line in a phone test; green after the fix | ISOLATED | PASS |
| Marking foods by hand on the form | `QuickLoggingTest` on an emulator | As the plan says | As expected, at commit `d5549f9` | INTEGRATED | PASS |
| The question, the form, "Not now", and that a guest is not asked | `FoodReactionTest` on an emulator | As the plan says | As expected, at commit `d5549f9` | INTEGRATED | PASS |
| Two phones on this version share the marks | By hand | Both show them | Not tried | DEPLOYED | NOT_ASSESSED |

The unit tests were run before the code they cover was written, and failed for the missing feature.

## Outstanding / next steps

- **Every phone in a family must update together, guests' too.** An older version that edits a meal
  writes its details without the marks, and so removes them.
- On the day this ships, set the privacy policy's "Last updated" and `POLICY_VERSION` to that day, and
  tell people first: the policy now names food reactions.
- Merge only after the full test build is out (owner's order), and after the dark screen.
- Next from the same plan: this time yesterday on Today.

## Change log

- 2026-12-25: created.
- 2026-12-26: emulator results added; main merged.
