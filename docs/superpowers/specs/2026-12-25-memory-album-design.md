# Design: memories as an album, with festive touches

| | |
|---|---|
| Date | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | The album look and the festive touches: chosen 2026-12-25 from drawings. The details marked * are the author's calls |
| Builds on | `2026-12-18-app-blueprint.md`, `2026-12-23-photos-on-memories-design.md` |

## Why

Memories looked like log entries: one long list of cards with little to feel. They are what a family comes back to.

## The album (Memories tab)

- Month by month, newest first. Each heading says the month and how old the baby got in it, "Mia was born" or
  "Mia turned 1".*
- Two columns on a phone, more on a wide screen. Each photo is whole, with the title and the baby's age under it.
- A memory without a photo is a coloured tile with its words.
- "+ Memory" sits beside the tab's name. The album keeps its place when a memory is closed, and goes to one just added.

## A memory's page

The photo across the page, then title, age, full date, note and who wrote it. Edit and Delete are in the bar above,
never over the photo.* "The one before" at the bottom opens the memory before it.

## Festive touches

A drawn strip above the photo, never on it, with a soft colour behind the words. A parent picks it; "None" is chosen
first,* and any touch may go on any memory.* The form suggests the first of these that fits the date:*

| Touch | Suggested |
|---|---|
| Birthday | 3 days either side of each birthday from the first on |
| Christmas | 1 December to 6 January |
| Easter | a week either side of Easter Sunday, Orthodox and Western until the family picks one |
| Summer | June to August; December to February where the phone is set to a southern country |

On the Family tab a parent turns off suggestions one by one and picks which Easter the family keeps. Both parents
share the answers. A touch that is off can still be picked.

## What is stored

- `memory.festive`: birthday, christmas, easter, summer or nothing.
- `child.festive_off`: the touches not to suggest. `child.easter`: orthodox, western, or nothing for both.

The access rules do not change: only parents read or write memories and change the baby's row. A saved copy carries
the touch. **The migration must be live before a build with this change reaches a phone**, or the server refuses the
changes that name the new columns.
