# Milk and food search: design

Status: the owner approved the interactive sketch on 2026-12-26, with "Yes, and ask about close matches". To be
merged after the full test build.

## Why
A parent typed a milk's whole name, "Kendamil Organic", and the app found nothing: brand and variation were two
fields, and one wrong letter hid a match. The misspelled name was then saved as if it were a new milk, and had to
be typed again. The lists were also short.

## What it does
- **Bottle form:** the milk is one card with its whole name and "Change". Change opens "Which milk?": a search
  field that stays at the top, "Your milks" (the family's own, newest first), then "All milks". One tap picks.
  With no bottle logged yet that screen comes first, so the milk is looked at once.
- **What a bottle can hold** grows by cow's milk, goat's milk and oat drink.
- **Search forgives spelling** and finds the words of a name in any order, across brand and variation.
- **Not in the list:** `Add "X" as a new milk`, or `... as a new food`, shows when no such name exists. What is
  added is the family's own from then on, on both phones.
- **Solids form:** the search field stays at the top while the foods under it change.
- **Close matches:** a food typed but not added, close to one already there, asks "Did you mean Broccoli?" on
  Save. The app never corrects a name by itself.
- **Bigger lists:** 33 brands (from 25) and 123 foods (from 43). Names only, no advice on age or allergies.

## Rules
- Every word typed must match a word of the name or of its other names: as its start, inside it (from 3
  letters), or with 1 wrong letter from 4 letters and 2 from 6. Best match first, then the family's own.
- Misspelled matches are left out once a listed name is spelled as typed, so "carrot" doesn't bring up carob.
- A bottle still stores a brand and a variation. A new milk that starts with a listed brand is stored as that
  brand and the rest; any other as a brand alone.
- Entries already logged don't change. A misspelled milk stays among "Your milks" until its bottles are corrected.

## Approaches considered
1. Longer lists only: a wrong letter or a whole name would still find nothing.
2. A managed list of the family's milks: a new synced table and one more thing to look after.
3. One search over whole names, remembered from past entries (chosen): no new table and one tap.

## Left out
Merging misspelled names in old entries, and stage numbers.
