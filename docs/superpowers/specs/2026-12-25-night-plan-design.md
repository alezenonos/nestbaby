# Night plan: design

Status: the owner saw clickable sketches on 2026-12-25 and approved them as drawn. To be merged after the full
test build, the dark screen and the new Today cards, which this is built on. On 2026-12-26 the owner asked for ready-made
plans "based on best practices but editable", tailored to the baby's age, saw them drawn, and approved them.

## Why
A baby who wakes at night takes both parents a lot of effort to settle, and between 02:00 and 05:00 nobody decides
well. The parents decide together in daylight; at night the phone shows one thing to do.

## What it does
- **At night (22:00 to 07:00), on duty.** The app opens on a dark screen: one picture, one short instruction, one
  large button and one quiet one. "Not working" gives the next single step. The last step is always a swap.
- **At night, off duty.** "You're off. Go back to sleep.", and this phone's reminders stay quiet.
- **In daylight.** Three questions, on the Family tab under Night plan: who is on, where the baby sleeps, and which
  ready-made plan. "Change a step" asks two more: what to do first, and what to do if that does not work. It stays until a parent changes it, and both phones show it.
- **In the morning (07:00 to 12:00).** Today asks "How was the night?": Easy, Some effort or Hard, over the last 7
  nights as bars, lower for easier.

## Rules
- One plan for the baby, not one a phone. One answer a night for the family; a later tap changes it.
- The app never says how long to wait, and never moves on by itself.
- The two steps are never the same. Milk comes first only in the plan for babies under 6 months.
- On the cuddle and milk screens the small print reminds the parent to put the baby back in the cot.
- Turns change between 22:30 and 06:30, in half hours; 03:00 to begin with.
- After "We swapped", the other parent is on until the morning, on both phones once they sync. The one who is off can
  take over. The next night starts from the plan again.
- A reminder that falls while this parent is off waits until 07:00, not until their turn begins: waking them at
  03:00 for a feed that is long over helps nobody.
- Asleep, or the screen left alone for half an hour, and the next time it opens it starts from the first step.
- Close goes to the rest of the app, until the app is left and opened again. Tapping a reminder opens its form.
- A parent alone in the family skips the first question, and the last step is a short break instead of a swap.
- If the parent a plan names has left the family, the one who remains is on all night.
- Guests get neither the plan nor the answers: they are not sent to their phones.
- "See the night screen" shows it in daylight, without changing anything.
- The baby is named rather than "her" or "him": the app does not always know.

## Ready-made plans
The app works the age out from the birth date and never asks for it.

| Plan | Ages | First, then | Guidance |
|------|------|-------------|----------|
| Feed, settle, share the night | under 6 months | feed, cuddle | [Irish health service](https://www2.hse.ie/babies-children/sleep/child-back-to-sleep-0-6-months/); [NHS](https://www.nhs.uk/baby/caring-for-a-newborn/helping-your-baby-to-sleep/) |
| Stay close | 6 to 18 months | rest a hand, cuddle | [Raising Children Network](https://raisingchildren.net.au/babies/sleep/settling-routines/responsive-settling-at-6-18-months-reducing-settling-help) |
| Stay close, with a night feed | 6 to 12 months | rest a hand, milk | the same; night feeds end by themselves at different ages ([NHS](https://www.nhs.uk/baby/caring-for-a-newborn/helping-your-baby-to-sleep/), [Irish health service](https://www2.hse.ie/babies-children/sleep/how-to-help-your-child-sleep-through-the-night)); the end at 12 months is our choice |
| Move back bit by bit | 6 months to 5 years | rest a hand, later no touching, later further away; cuddle | [Raising Children Network](https://raisingchildren.net.au/babies/sleep/solving-sleep-problems/camping-out), [Irish health service](https://www2.hse.ie/babies-children/sleep/child-back-to-sleep-0-6-months/child-back-to-sleep-6-months-plus/#gradual-retreat), [Australian family doctors](https://www.racgp.org.au/clinical-resources/clinical-guidelines/handi/a-z/b/behavioural-intervention-infant-sleep-problems-and) (6 to 12 months) |

- **Under 6 months there is no settling method.** The [Royal Children's Hospital Melbourne](https://www.rch.org.au/kidsinfo/fact_sheets/Night_waking_618_months)
  finds no evidence that they help this young, and Australian family doctors advise against them. Reviews disagree.
- **The evidence is modest.** Moving back was studied with help from a trained person, which the app does not give.
  Nobody has tested "Stay close" as written here. No health professional has checked these plans; the owner decided to
  say so on the screen and in the terms rather than wait for a review.
- **Moving back:** after three nights with the same first step, Today asks in the morning whether to go on. "Not yet"
  asks again after three more. It never happens by itself.
- **Outgrown:** once the baby is too old for the plan in use, Today offers the usual one for the new age, by day.
  "Keep ours" makes the plan the parents' own, and the app does not ask again.
- **Changed:** a plan with another step says that the advice behind it no longer covers it.
- **Where the baby sleeps** changes the words and drawings, not the plan. By the parents' bed, the parent stays in bed
  for the first step. Swapping sides at a swap, and more space instead of a chair moved back, are our own ideas.
- **Born early:** for a baby born before 37 weeks the age counts from the due date, for as long as the growth curves
  do: a year, or two for one born before 32 weeks. The screen with the plans says so, and until when.
- **Left out:** timed crying, patting a baby on their side, comforters, and cutting night milk down.

## How it is kept
- `night_plan`: one row a baby, with the baby's id as its own, so two parents who set it up at the same moment end
  up with one plan. Who is on first, when they change over, the two steps, and the last swap (who took over, when); the
  ready-made plan it began as, where the baby sleeps, and since when it begins this way.
- `night_rating`: one row a baby and night. Its id is worked out from both, so two answers meet on one row.
- Parents only, in the access rules and in the sync filter.

## Left out
A line on the lock screen during a turn; ringing the other parent's phone (needs messages from the server); the plan
and the answers in "Save a copy"; timing or counting wakings.

## Approaches considered
1. **A plan on each phone.** No server change, but the phones could disagree at 3 am.
2. **One shared plan** (chosen).
3. **Columns on the baby's row.** Less to build, but a guest's phone gets that row whole.
