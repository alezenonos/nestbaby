# Night plan: design

Status: the owner saw clickable sketches on 2026-12-25 and approved them as drawn. To be merged after the full
test build, the dark screen and the new Today cards, which this is built on.

## Why
A baby who wakes at night takes both parents a lot of effort to settle, and between 02:00 and 05:00 nobody decides
well. The parents decide together in daylight; at night the phone shows one thing to do.

## What it does
- **At night (22:00 to 07:00), on duty.** The app opens on a dark screen: one picture, one short instruction, one
  large button and one quiet one. "Not working" gives the next single step. The last step is always a swap.
- **At night, off duty.** "You're off. Go back to sleep.", and this phone's reminders stay quiet.
- **In daylight.** Three questions, on the Family tab under Night plan: who is on, what to do first when the baby
  wakes, what to do if that does not work. It stays until a parent changes it, and both phones show it.
- **In the morning (07:00 to 12:00).** Today asks "How was the night?": Easy, Some effort or Hard, over the last 7
  nights as bars, lower for easier.

## Rules
- One plan for the baby, not one a phone. One answer a night for the family; a later tap changes it.
- The steps are things parents already do. The app never says which is best, how long to wait, or moves on by itself.
- The two steps are never the same. Milk is offered only as the second.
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

## How it is kept
- `night_plan`: one row a baby, with the baby's id as its own, so two parents who set it up at the same moment end
  up with one plan. Who is on first, when they change over, the two steps, and the last swap (who took over, when).
- `night_rating`: one row a baby and night. Its id is worked out from both, so two answers meet on one row.
- Parents only, in the access rules and in the sync filter.

## Left out
A line on the lock screen during a turn; ringing the other parent's phone (needs messages from the server); the plan
and the answers in "Save a copy"; timing or counting wakings.

## Approaches considered
1. **A plan on each phone.** No server change, but the phones could disagree at 3 am.
2. **One shared plan** (chosen).
3. **Columns on the baby's row.** Less to build, but a guest's phone gets that row whole.
