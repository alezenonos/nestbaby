# Design: ideas for a memory's title

| | |
|---|---|
| Date | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | Chosen by the owner on 2026-12-26 from clickable sketches. The details marked * are the author's calls |
| Builds on | `2026-12-25-memory-album-design.md` |

## Why

The owner asked for suggestions of moments to keep, such as a change of nappy size. An empty title box asks a tired
parent to think; a few ideas under it take one tap.

## What it does

- A new memory with an empty title shows "Need an idea?" and four ideas. A tap fills in the title, which the parent can
  still change. "More ideas" shows the next four, then starts again.
- "New nappy size" asks "Which size?", 1 to 8, and fills in "Nappy size 5". "Other ideas" goes back.*
- After that the idea is the next size, "Nappy size 6", read from the newest memory titled "Nappy size" and a number.*
  After size 8 it asks again.*
- The ideas go as soon as there is a title, and never show when an old memory is edited.

## What it never does

No notifications, no list to complete, and no idea that names an age, a "first" or something a baby should do by now.
Guests see none of it, as they have no memories.

## Approaches

| Approach | Verdict |
|---|---|
| Ideas in the memory form | Chosen: shows only to a parent who is already writing a memory |
| Also offer to keep a food logged for the first time | Sketched; the owner did not choose it |
| Ask for the size in the nappy form | No: a question several times a day about something that changes a few times a year |

## How it is built

- `logbook/MemoryIdeas.kt`: the sets of ideas, and the next nappy size. Plain functions, unit tested first.
- `ui/MemoryIdeaViews.kt`: the buttons. `MemoryHelp` carries the ideas to the form.
- Nothing new is stored: the size is read from the memory's title, so the database and the sync settings do not change.

## Limits

A nappy size saved under other words ("Size 5 at last") is not recognised, so the idea asks for the size again. Sizes
such as "5+" are typed by hand.
