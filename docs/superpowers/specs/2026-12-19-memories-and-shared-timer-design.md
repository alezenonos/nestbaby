# Memories and the shared feed timer

| | |
|---|---|
| Created | 2026-12-19 |
| Status | Approved by the human partner on 2026-12-19 |
| Builds on | `2026-12-18-app-blueprint.md` (step 4, journeys J3 and J7), `2026-12-18-sync-design.md` (live feed timer), `2026-12-18-reminders-design.md` |

## Intent

Two gaps remain after logging. The Memories tab still shows the draft's sample memories, so a parent
cannot keep a real one. The breastfeed timer lives in the open screen: the other parent never sees a
feed in progress, and closing the app loses it. This design closes both, without a change to the
server's database.

## Goals

- A parent writes a memory (title, date, optional note), opens it on its own page, edits it or
  deletes it; the other parent's phone shows the same memories.
- A breastfeed timed on one phone shows on both phones, survives closing the app and restarting the
  phone, and either parent can switch its side, stop it or discard it.
- A feed left running asks "Still feeding?" after one hour.

## Non-goals

- Photos on memories (step 7).
- A label or category on memories, such as "first". Decided by the human partner: plain for now.
- A notification showing the running clock (left for later by the sync design).
- Timing anything other than breastfeeds.
- A notice that the other parent stopped a feed.

## Anti-goals

- A checklist of milestones, or any judgement of whether a baby is on track.
- Two phones that disagree about whether a feed is running once both have synced.
- A feed lost because the app closed.

## Constraints

- Local first: every action saves on the phone at once and syncs later.
- No migration. The `memory` table (title of 1 to 200 characters, `occurred_on`, a note of up to
  10,000 characters, `author_id`, `updated_by`) and the `entry` table's `ended_at` already exist on the
  server and in the sync filter.
- The sync design's rules hold: the later change wins field by field, and a delete wins over a late
  edit.

## Memories

- **Add**: "+ Memory" on the Memories tab, and a Memory tile in the + sheet. Title is required; the
  date starts as today; the note is optional.
- **Order**: newest date first; on the same date, the one written last first.
- **Date**: never later than today on the phone's own calendar.
- **Memory page**: title, date, note, who wrote it and who last changed it, with Edit and Delete.
  Delete asks once to confirm.
- **Today**: the count of today's memories and the latest title come from the saved memories.
- **Imported memories** (step 6) show that they were imported and keep their photo file names.
- **Sign out** clears memories from the phone, as it clears entries.
- The sample memories are removed from a signed-in parent's screens; the draft without backend
  settings keeps them.

## Shared feed timer

A running side of a breastfeed is an ordinary breastfeed entry with a start time and no end time
(`ended_at` empty), as the sync design describes. Breastfeeds logged by hand have no end time either,
so the app tells a running side by its details having no minutes yet; a stopped side has both.

| Action | What is saved |
|---|---|
| Start on a side | A breastfeed on that side, starting now, with no end |
| Switch side | The open side gets its end time and minutes; a new open breastfeed starts on the other side |
| Stop | The open side gets its end time and minutes |
| Discard | The open side is deleted; sides already finished in this feed stay |

- Minutes are worked out at the end as now: part minutes round up, at least one.
- Today shows a card for every open breastfeed in the family, with who started it, the side and the
  running clock. Tapping it opens the timer screen for that feed.
- Starting a feed while one is open opens that feed instead of starting another.
- Two feeds opened at once on two phones that were offline both show, each with its own Stop.
  Nothing is merged.
- A feed open for one hour or more shows "Still feeding?" on its card, with "Stop now" and "Set the
  end time". Decided by the human partner: one hour.
- Timeline shows an open breastfeed as in progress in place of minutes.
- Reminders count an open breastfeed as a feed from its start, on every phone that has it, so a timer
  nobody stopped still gets its reminder. Decided by the human partner on 2026-12-20.
- If both phones stop the same feed while apart, the stop that reaches the server last wins (field by
  field), as for any edit.

## Decided by the human partner

- Memories stay plain, with no "first" label for now.
- A running feed asks "Still feeding?" after one hour.
- A forgotten timer still lets feed reminders ring: an open feed counts from its start.

## The author's calls, for the human partner to check

- The shared timer is built before memories.
- A Memory tile in the + sheet as well as the button on the tab.
- A memory's date cannot be later than today; delete asks once.
- Two open feeds both show; nothing is merged.

## Build plan

1. **Shared feed timer**: start, switch, stop and discard write the open entry; Today and the timer
   screen read open feeds from the phone's database; "Still feeding?" after an hour. Unit tests, a
   screenshot test for the card, and a two-phone test that starts a feed on one phone and stops it
   on the other (labelled C4).
2. **Memories**: a memory store like the entry store, the form, the memory page, delete, and the tab
   and Today over saved memories. Unit tests for add, edit, delete, order, the date limit and the
   length limits, screenshot tests for the new screens, and a two-phone test that a memory written on
   one phone shows on the other (labelled C1).

Each is one pull request with its report, and the README and blueprint are updated in the same pull
request that changes behaviour.

## Open questions

None.

## Change log

- 2026-12-19: created; open questions on a "first" label and a forgotten timer answered; approved.
- 2026-12-19: while building the timer: a running side is told by its missing minutes, because
  breastfeeds logged by hand also have no end time; "Set the end time" opens the breastfeed form with
  the minutes run so far.
- 2026-12-20: reminders count an open feed from its start instead of waiting while it runs (decided
  by the human partner).
- 2026-12-20: while building memories: a new memory is stamped on the phone with when it was written
  (the server replaces the stamp), so two memories written offline on one date keep their order; a
  saved memory goes back to where the form was opened; a refused memory change shows the same message
  as a refused entry change.
