# Feed and nappy reminders

| | |
|---|---|
| Created | 2026-12-18 |
| Status | Approved by the human partner on 2026-12-19 |
| Builds on | `2026-12-18-app-blueprint.md` (step 5, journey J8), `2026-12-18-product-scope.md`, `2026-12-18-sync-design.md` |

## Intent

A tired parent loses track of time. The human partner asked for two things: a reminder that it is
time to feed the baby, and a question when nothing has been logged for a long time ("did you forget
to log it?"), with six hours as the example. Each parent decides for their own phone.

## Goals

- Three reminders, each switched on and timed on this phone only:
  - **Feed**: a set number of hours after the latest feed started.
  - **Nappy**: a set number of hours after the latest nappy.
  - **Forgot to log?**: a set number of hours after the latest feed, and separately after the latest
    nappy, asking whether one was missed.
- Quiet hours that hold reminders back at night.
- An entry by either parent restarts the clock on both phones, once it has reached them.
- When the phone may not have the other parent's latest entries, the notification says so.
- Tapping a reminder opens the matching form.

## Non-goals

- Medicine-dose reminders (still "Later" in the scope).
- Reminders sent by the server, or any data on the server about reminders.
- Repeating or snoozing a reminder.

## Anti-goals

- Advice. No reminder says what a baby should be doing; every interval is the parent's choice.
- One setting that rings both phones. Decided by the human partner: each parent chooses for their
  own phone.
- A reminder that keeps ringing for the same gap.

## Constraints

- Local first: the phone works out every reminder from its own copy of the data.
- Settings stay on the phone, are not synced and are not backed up (principle 7).
- European formats: 24-hour times.
- No permission to ring at an exact time is asked for; a reminder may arrive a few minutes late.

## Approaches

| Approach | Trade-off | Chosen |
|---|---|---|
| Each phone schedules its own notifications from its own data | Works offline and needs no server; a phone that has not synced can ring although the baby was fed | Yes (blueprint) |
| The server sends reminders | Always up to date, but needs a server push the sync design rules out, and fails offline | No |
| One family-wide setting ringing both phones | Simple, but wakes both parents at night | No, the human partner chose per phone |

## How it works

### Settings (this phone only)

| Setting | Off by default | Starting value when switched on |
|---|---|---|
| Feed reminder | yes | 3 h |
| Nappy reminder | yes | 3 h |
| Forgot to log? | yes | 6 h |
| Quiet hours | yes | 22:00 to 07:00 |

Intervals go from 1 h to 12 h in half hours. The starting values are only where the picker starts
(the human partner's six hours, and the clickable draft's three); the parent changes them. Author's
call. Signing out clears them, because another parent may sign in next. Author's call.

### When a reminder is due

- **Feed**: the time the latest feed of any kind (bottle, breastfeed, solids) started, plus the
  interval. A breastfeed still being timed counts from its start, so a timer nobody stopped still
  gets its reminder.
- **Nappy**: the time of the latest nappy plus the interval.
- **Forgot to log?**: worked out for feeds and for nappies separately, from the latest entry of that
  kind plus the interval; a breastfeed still being timed counts from its start here too.
- No entry of that kind at all: no reminder, since there is nothing to count from.
- Health entries never count.
- **Quiet hours**: a reminder that falls inside them is moved to the moment they end, and only rings
  if nothing newer has been logged by then. Author's call: a parent who set quiet hours wants sleep,
  not a lost reminder.
- **Once per gap**: each reminder belongs to the entry it counts from. Once shown, it is not shown
  again until a newer entry of that kind exists. A reminder whose time passed while the phone was off
  rings as soon as the phone can, if it was never shown.
- Whenever entries change, by a save on this phone or by sync, and when settings change, the phone
  boots or the time zone changes, the phone works out the next reminders again.

### What the notification says

| Reminder | Title | Text |
|---|---|---|
| Feed | Last feed 3 h ago | Started at 09:15. Tap to log a feed. |
| Nappy | Last nappy 3 h ago | Changed at 09:15. Tap to log a nappy. |
| Forgot to log? (feed) | No feed logged since 09:15 | Did you forget to log one? Tap to add it. |
| Forgot to log? (nappy) | No nappy logged since 09:15 | Did you forget to log one? Tap to add it. |

Gaps use the app's existing gap wording (for example "3 h 30 min"); times are 24-hour.

**Offline caveat** (asked for by the human partner): if the phone has not finished a sync in the
30 minutes before the reminder, the text gains a line:

- "Last synced at 14:02, so an entry from the other parent may not be here yet."
- or, if it has never synced: "Not synced yet, so an entry from the other parent may not be here yet."

The 30 minutes is the author's call.

### Tapping

Feed reminders open the "What happened?" sheet on its feed choices; nappy reminders open the nappy
form, with the time set to now.

### Permission

The phone's notification permission is asked for the first time any reminder is switched on. If the
parent says no, the switch goes back off and the screen says why.

## Build order

1. **The rules** (this change): plain logic that takes the entries, whether a feed timer is running,
   the settings, what was already shown, the last sync time and the time now, and returns the
   reminders due and their wording. Fully unit tested; no screens.
2. **Settings, scheduling and notifications**: the Reminders screen reached from Family, storing
   settings on the phone, scheduling and showing notifications. Built once logging saves to the
   phone's database (logging part 2), so it reads real entries and a real last-sync time.

## Left to the builder

- How the phone is woken to recompute (scheduled background work or alarms) and how "already shown"
  is stored.
- The notification channel's name and importance.
- The Reminders screen's layout, following the existing Family screen style.

## Change log

- 2026-12-18: created.
- 2026-12-20: a breastfeed being timed counts as a feed from its start, instead of holding feed
  reminders back, now that the timer is shared and survives closing the app. Decided by the human
  partner.
