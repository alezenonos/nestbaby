# Design: printing memories as keepsakes

| | |
|---|---|
| Date | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | One memory a page: chosen 2026-12-25 from drawings. The details marked * are the author's calls |
| Builds on | `2026-12-25-memory-album-design.md`, `2026-12-23-photos-on-memories-design.md` |

## Why

A family wants its memories on paper, to keep or to give, looking as they do in the app. "Save a copy" is for bringing
data back; this is for looking at.

## Approaches

| Approach | For | Against |
|---|---|---|
| **One memory a page (chosen)** | Large photo, every word | A sheet for each memory |
| Album pages, about four to a sheet | Saves paper | Small photos, no notes under them |
| Both, asked each time | Every family gets its way | One more question before printing |

## The page

- The festive touch, the photo whole, the title, the age, the date, the note and who wrote it, by name: what the
  memory's own page shows, without its buttons or who last changed it.
- On white paper, so no ink goes into the app's cream background.*
- More photos stand whole in a row under the first.*
- A memory without a photo is its words on a coloured panel.
- Photos give way a little, down to 60% of their size, when that keeps the memory on one page.*
- A note too long even then carries on to the next.*
- The page fits the paper chosen on the phone's print screen: A4, 10 × 15 photo paper or any other. The type gets
  smaller with the paper, but never under 8 points.*

## Printing

- One memory: Print in its menu, over Delete.
- Several: a print button on the Memories tab opens a list with All, Last 12 months and Choose. Nothing is ticked at
  first,* so nobody prints a whole album by accident.
- The phone's own print screen then opens. It also saves a PDF.
- Pages run from the earliest memory to the latest.*
- When a photo is not on this phone and cannot be fetched, the app says how many before it prints, and prints the
  rest.
- While photos are fetched the app says so, with a way to stop. A photo whose large copy cannot be had prints from its
  small one.
- Parents only, as memories are. A phone that cannot print shows no print buttons.*

## How

The phone draws each page as a picture at 300 dots an inch (A4 at most; larger paper gets the A4 picture, larger) and
writes it into a PDF as a JPEG, one page at a time. The words are a finer picture of their own over it, since
`2026-12-25-print-studio-design.md`.

Android's own PDF class was the other way. It keeps every page's full photo in memory until the last page is done:
about 12 MB for each, so some 700 MB for 57 memories. A picture a page needs one page's memory, and prints Greek and
emoji exactly as the phone shows them. The cost: words in a saved PDF cannot be selected.

Nothing changes on the server, and no page is sent to it. A saved PDF is not encrypted.
