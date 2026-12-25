# Quick buttons on the log sheet: design

Status: the owner chose quick buttons over the two other approaches on 2026-12-25, asked for hiding
kinds the same day, and asked for it to be built. To be merged after the first store version is on the
owner's phone.

## Why
What a family logs changes as the baby grows, and parents have very little time. The usual bottle or
nappy should take two taps. Today a 200 ml bottle takes 12.

## What it does
- The "What happened?" sheet opens with three cards: the kinds the family logged most.
- Bottle card: three amounts. A tap saves a bottle at the current time with the last milk, brand and
  variation. "Other" opens the form.
- Nappy card: Wet, Dirty, Both. A tap saves it at the current time. "Other" opens the form, for a dry
  one or a rash.
- Breastfeed card: Left, Right. A tap starts the timer; the side not used last stands out. "Other"
  opens the form for a feed logged afterwards. While a feed runs, the card opens its timer instead.
- Solids and every other kind: the card opens its form.
- Below, "Everything else" lists the remaining kinds in one fixed order, with the feed timer
  as a tile when breastfeeding has no card of its own.
- Each card says what was last logged and when, so the other parent doesn't log it twice.
- After a one-tap save, a bar shows what was saved, with "Undo" and "Change time or details".
- "Choose" at the top of the sheet opens a list with a switch for each kind. Everything is on at first.
  Switching a kind off hides its button; it can be switched back on at any time.
- Bottle form: starts at the last amount, offers the family's own amounts, amount at the top, milk and
  brand folded into one line with "Change".
- Solids form: tap several foods. Today a tapped food replaces the one before. The foods stay one text
  separated by commas, as imported meals already are, so the stored data doesn't change. The list of
  foods used before splits that text into single foods.

## Rules (proposed by the agent, not confirmed one by one by the owner)
- The top three count the 14 days before the start of the current week, so they change at most once a
  week and need no stored setting. Entries brought in from another app count.
- With no entries in those days: Breastfeed, Bottle, Nappy.
- The amounts are the three most logged in those 14 days for the last milk used, smallest first, filled
  up from 60, 90 and 120 ml when there are fewer.
- Medicine, temperature, vaccine and growth never save in one tap.
- Choices apply per phone, not to the whole family. Each person logs different things, it works offline,
  and it needs no server change. Signing out clears them, like reminders.
- Hiding affects only the sheet. Past entries, the timeline, Today's counts, reminders and what the other
  parent logs stay as they are. A running feed keeps its card on Today.
- Breastfeed and the feed timer share one switch. The last kind left on can't be switched off.
- The top three are chosen from the kinds that are on.
- A guest sees the same sheet, without memories.

## Left out
Repeating the last solids in one tap (meals vary), arranging the cards by hand, lock screen buttons
(a separate idea in the tired parents design).

## Approaches considered
1. Most used first: same tiles, sorted. Nothing to learn, but tiles move under a habit.
2. Quick buttons (chosen): fewest taps; a wrong tap saves something, hence Undo.
3. You arrange it: nothing moves unasked, but it is one more thing to set up.

## Undo
Undo deletes the entry just saved. Changes are written one at a time in the order they were made, so the
delete always follows its save, whether or not the entry has been uploaded in between.
