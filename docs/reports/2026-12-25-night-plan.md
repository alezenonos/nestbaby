# Report: A night plan for settling the baby

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Built on PR 158 (Today cards) |

## Task

"Night plan is a good idea to build in. [...] Keep in mind a parent waking up 2:00-5:00 is probably not functioning
100%, need one clear action or direction." The owner then saw clickable sketches and chose "Yes, as drawn".

Goal: the parents agree by day who gets up and what to do first; at night the phone shows one thing to do.

## Context

Reminders already stayed quiet in hours a parent set on each phone. Nothing in the app knew whose turn it was, or was
meant to be read half asleep. The design is in `docs/superpowers/specs/2026-12-25-night-plan-design.md`.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What the night screen shows | A list of steps; one step at a time | One picture, one instruction, one large button | Nobody chooses well at 3 am | Human |
| Where the plan is kept | On each phone; one shared plan; columns on the baby's row | One shared plan in its own table | The phones must not disagree, and a guest's phone gets the baby's row whole | Human (sketch), agent (table) |
| When it is night | A setting; fixed | 22:00 to 07:00, and the question until 12:00 | One less thing to set up; can become a setting | Agent |
| After "We swapped" | Back to the plan; the other parent for the rest of the night | The rest of the night | The one who gave up should sleep | Agent |
| Reminders in the other's turn | Drop; ring when this parent's turn begins; wait for the morning | Wait until 07:00 | Waking a parent for something long over helps nobody | Agent |
| Moving on by itself | A timer; only a tap | Only a tap | The app does not say how long to wait, or which step is best | Human (sketch) |
| Entry point | The + sheet; Today; the Family tab | A row on the Family tab | It is set once and rarely changed | Agent |
| Ready-made plans | Parents' own steps only; ready-made by age, to edit | Ready-made, following named guidance | The owner asked for them | Human |
| Asking the age | Pick a range; work it out | Worked out from the birth date | The app knows it | Human |
| A baby born early | From birth; from the due date, for as long as the growth curves count so | From the due date | The same rule in both places, already compared with published guidance (report of the due date) | Agent, shown to the owner |
| A health professional's review | Before other families; a note instead | A note on the screen and in the terms | Owner's choice | Human |
| Where the baby sleeps | One wording; ask once | Ask once: by the bed, or another room | The owner's family sleeps next to the cot | Human (need), agent (question) |
| Outgrown or ready to move back | Change by itself; ask on Today | Ask, by day | Nothing should change in the night | Agent, shown to the owner |
| Saving a copy | With the plan; without | Without | It is quick to make again | Agent |

## What was done

- Server: `night_plan` and `night_rating`, for parents only, in the access rules, the sync publication and
  `powersync/sync-config.yaml`; tests in `supabase/tests/night_plan.test.sql`.
- Ready-made plans for the baby's age (`night/ReadyPlans.kt`): which fit, moving back, outgrown, changed by parents.
- Logic in `night/`: whose turn it is, the steps, the week, and the store over the phone's tables.
- Reminders know when this phone's parent is off (`ReminderSettings.off`).
- Screens in `ui/night/`: the night screen, the questions of the set-up, and the card on Today. Twelve drawings `night_*.xml`.
- README, product scope, privacy policy draft and assessment plan.

## Verification / evidence

| Claim | Check | Status | Evidence class |
|-------|-------|--------|----------------|
| Turns, steps, ages, moving back, outgrown plans and answers follow the design | 1,535 unit tests, 0 failed; expected values from the design and the guidance's ages. The first ready-made tests were written before their code | PASS | ISOLATED |
| Tests notice wrong logic | Mutation testing: test strength 90% (bar 90%) at 807dd4e; run again after joining the PRs before this one, see the PR | PASS | ISOLATED |
| Line coverage of non-UI code is at least 80% | Kover: 82.4% | PASS | ISOLATED |
| Only a family's active parents get or change the plan and the answers (C2); the server refuses unknown steps, plans and places | Schema tests and sync filter parity, on a throwaway database | PASS | INTEGRATED |
| The screens look as approved, large text and dark look included | 20 night screenshots, and 15 of the Family tab with its new row, looked at | PASS | ISOLATED |
| Style, code smells, Android Lint | ktlint, detekt, lint: no warnings | PASS | STATIC |
| Reminders do not ring in the other parent's turn as the app starts | Regression test that failed before the fix | PASS | ISOLATED |
| A reminder from before an early swap still waits for the morning; moving back never repeats a step (both found in review) | Regression tests that failed before the fixes | PASS | ISOLATED |
| The taps lead on, and the set-up saves, on a device | `NightHostTest` on GitHub's emulator, run by hand on the branch at a405c97; run again after the review fixes, see the PR | PASS | INTEGRATED |
| Two phones agree on the plan through the real services | Both are live; needs this version on two phones | NOT_ASSESSED | DEPLOYED |
| The ready-made plans are sound advice for a baby | Compared with the published guidance by the agent, through a page-reading tool; no health professional | NOT_ASSESSED | EXTERNAL |

## Outstanding / next steps

- **Order of release:** the migration, then the sync settings, then the app. The first two went live on 2026-12-26, each
  with the owner's yes; the app follows with the next version.
- `POLICY_VERSION` and the policy's date are set on the day a version ships.
- An older version of the app ignores the plan: its parent sees no night screen and their reminders ring.
- The phones agree once both have synced. A swap made offline reaches the other phone later.
- Not in this change: a line on the lock screen, and ringing the other parent's phone.

## References

The design and the plan of 2026-12-25 in `docs/superpowers/`.

## Change log

- 2026-12-25: created.
