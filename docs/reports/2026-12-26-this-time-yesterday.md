# Report: Today's counts beside this time yesterday

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (built, for the update after the full test build) |
| Related | Branch `claude/project-thread-2ql7f6`; builds on PR 158 (Today cards) |

## Task

The third of three updates the owner approved as drawn on 2026-12-25: on Today, a quiet line under feeds, bottles and
nappies that says what the count was by the same time yesterday.

## Context

Today shows the day's counts. "3 feeds" at noon says little by itself: a parent has to remember yesterday or scroll the
Timeline to know whether that is usual for the baby.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What to compare with | The whole of yesterday; yesterday up to now | Up to the same time of day | A whole day makes every morning look low | Owner (plan) |
| How it reads | An arrow or colour; both numbers in words | Both numbers, muted, never "too little" | The app gives a fact, not a judgement on a feed | Owner (plan) |
| A kind not logged at all yesterday | 0; no line | No line | A day somebody forgot would look like a change | Owner (plan) |
| A kind logged only later yesterday | No line; 0 | "0 by this time yesterday" | It was logged that day, so nothing by now is true | Agent |
| What a feed is | Count entries; the rule the day's count uses | `Logbook.isFeed` | Switched sides, and an imported bottle of both milks, are one feed in both numbers | Agent |
| Health and memories | Same line; none | None | Not in the plan: "more medicine than yesterday" helps nobody | Owner (plan) |
| Height of the Nappies and Health cards | Each its own; both as the higher | Both as the higher | The new line can take Nappies to three lines, which left the pair uneven | Agent |

## What was done

- `logbook/YesterdaySoFar.kt`: `Logbook.yesterdaySoFar(now)` and `byThisTimeText`.
- `ui/TodayCards.kt`: the lines under the two totals of the feeds card and under the nappies count.
- `YesterdaySoFarTest`, a new `TodayBesideYesterdayScreenshot` (narrow phone, larger letters), and new references for the
  Today screens whose sample log has an entry from the day before.
- README. No change to the database, the sync settings, the privacy policy or what is stored.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Counts stop at the same minute yesterday | `YesterdaySoFarTest`, seen failing first | An entry at that minute counts, one a minute later does not | As expected | ISOLATED | PASS |
| No count for a kind not logged yesterday | Same | None, also with entries the days around it | As expected | ISOLATED | PASS |
| One feed for switched sides and for an imported bottle of both milks | Same (the switched-sides test was added after the code) | 1 feed, all millilitres | As expected | ISOLATED | PASS |
| The lines fit | Screenshots: light, dark, narrow with larger letters, largest letters | Nothing cut off | As expected | ISOLATED | PASS |
| Style, smells, Lint, unit tests, coverage (80%), mutation strength (90%), screenshots | `scripts/local-ci.sh` before main was merged in | Pass | Pass; the database suites were skipped, nothing of theirs changed | ISOLATED | PASS |
| Emulator and two-phone tests on this branch | GitHub | Pass | Not run yet | INTEGRATED, DEPLOYED | NOT_ASSESSED |
| On a real phone | By hand | Reads well at arm's length | Not tried | DEPLOYED | NOT_ASSESSED |

No critical instance (C1 to C7) is touched.

## Outstanding / next steps

- Open the pull request after the full test build, then run the full checks on GitHub.
- After the merge of main, only style, smells, Lint, unit tests and screenshots were run again; coverage and mutation
  testing follow with the pull request.
- When the clocks change, "the same time yesterday" is the same time on the clock, which can be 23 or 25 hours ago.

## Change log

- 2026-12-26: created.
