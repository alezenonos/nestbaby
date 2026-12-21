# Report: Quicker solids and nappy logging

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Branch `claude/project-thread-muxi84` |

## Task

Two comments from Alexandros on the screen map. Solids: "Solids are difficult to quantify. This adds
pressure to the parent to measure ... A principle we should have is that parents have very very
limited time." Nappies: "Nappies get details of being wet and dirty and how poop look like? Mushy,
solid etc?" After seeing the proposals for both he said "Let's implement the ones you can".

## Context

The Solids form always saved grams, starting at 20, so every entry carried a weight even when nobody
weighed anything. The Nappy form had no texture or colour; the scope listed them under "Later".

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What solids need | Food and grams; food only | Food only, with an optional rough size (a taste, a little, about half, all of it) | Parents have little time and should not have to measure | Owner, on the agent's proposal |
| Where grams go | Remove them; keep them under "More detail" | Under "More detail" | Some parents do weigh | Owner, on the agent's proposal |
| Grams before the first tap | 20 g; "Not weighed" | "Not weighed"; the first + gives 20 g, stepping down to nothing clears it | Opening the section must not save a weight nobody measured | Agent |
| Texture choices | The four proposed; those plus two | Runny, mushy, soft, firm, plus pebbly and slimy | The other app's export has five textures; without the last two some history would be lost or mislabelled | Agent, told to the owner |
| Colours | | Yellow, brown, green, black, red, grey | The same six the other app uses, so history maps one to one | Agent |
| Dirty changed to wet | Keep the look; drop it | Drop it on save | A wet nappy has no texture or colour | Agent |
| Advice on colours | Explain what a colour may mean; none | None | The scope excludes health advice | Agent, from the scope |

## What was done

- `logbook/Entry.kt`: `Portion`, `Texture`, `Colour`; solids' grams optional, a `size`; a nappy's
  `texture` and `colour`; the one-line details show what was given.
- `logbook/EntryDetails.kt`: the new fields are written only when given. The field readers moved
  unchanged to `logbook/JsonFields.kt`, to stay inside the size limits detekt sets.
- `logbook/Logbook.kt`: `stepGrams` starts from "not weighed".
- `ui/FeedForms.kt`, `ui/Forms.kt`: the two forms.
- Sample data, screenshot references, README, product scope and the saved-data table updated.
- No database change: the fields live in the entry's existing `details`.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Solids save with only a food; size and grams only when given | `EntryRowsTest`, `EntryTest`, written first (did not compile before the change) | The table in the logging database design | As expected | ISOLATED | PASS |
| Solids saved before this change still read, with their grams | `EntryRowsTest` | `{"food":"Banana","grams":20}` reads as 20 g, no size | As expected | ISOLATED | PASS |
| Only a dirty nappy keeps a texture and colour | `EntryTest` | Wet and dry: neither | As expected | ISOLATED | PASS |
| The forms look right | New and changed screenshot references, looked at | Chips under "optional" labels; Save on with the food or kind alone | As expected | ISOLATED | PASS |
| Local suites | `scripts/local-ci.sh` | All green | ktlint, detekt, Lint, unit tests, Kover, PIT, screenshot tests, debug build and schema tests green. The backup script tests failed because this machine has an older `age` than they need; this change does not touch them, and CI runs them | ISOLATED | PARTIAL |
| Tapping through both forms | `QuickLoggingTest` on an emulator, in the hand-started CI run | Extras can be skipped, picked and taken back | Pending at time of writing; no emulator in this environment | INTEGRATED | NOT_ASSESSED |
| The new fields reach the other phone | Two-phone test | Same entry on both | Not covered: that test does not use the new fields | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- **Update both phones together.** A phone on an older build cannot read solids without grams and
  leaves them out of its list until it is updated (nothing is lost); editing a nappy there drops its
  texture and colour.
- Solids already logged keep the grams they were saved with, including untouched 20 g defaults:
  nothing in the data tells those apart from a real 20 g.
- The import has to map the other app's words to these; that is a separate change.

## Change log

- 2026-12-21: created.
