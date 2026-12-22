# Growth: weight, length and head size

| | |
|---|---|
| Created | 2026-12-21 |
| Status | The three steps were proposed to the human partner on 2026-12-21, who asked for them to be built the same day; the calls below are the author's, for them to check |
| Builds on | `2026-12-18-product-scope.md` (growth moves up from "Later"), `2026-12-18-logging-database-design.md` |

## Intent

Parents get the baby weighed and measured at check-ups and want to see how the baby is growing. Typing
the numbers must take seconds, and the app must not push anyone to measure more often.

## Steps

1. **Log and line.** Weight, length and head size, with a simple line by age.
2. **Percentile curves** behind the line, from the published international growth standard, with the
   source shown.
3. **Growth rows from an imported file**, once the import saves entries.

Each step is its own pull request.

## Step 1: log and line

- **Form:** three optional number fields (kg, cm, cm) and the date. One filled field is enough. Point or
  comma. Weight to the gram, lengths to the millimetre.
- **Typing slips:** a field accepts 0.3 to 40 kg, 20 to 130 cm, and 15 to 60 cm for the head. The limits
  only catch slips such as grams typed as kilograms; they say nothing about what is usual.
- **Where:** a Growth tile in the + sheet. Once something was measured, a Growth card on Today shows the
  newest value of each measure and opens the Growth screen.
- **Growth screen:** one measure at a time as a line by age in months, the newest value named, and the
  list of all measurements, each opening its entry to edit or delete.
- **Timeline:** a growth entry is a health entry. Guests see it as they see all health entries.
- **Saved as** an entry of type `growth` with details `{"grams": 5240, "length_mm": 580, "head_mm": 385}`,
  leaving out what was not measured. An older app version skips a kind it does not know.
- **Server:** one migration lets the server accept the new kind. It must be applied before a build with
  the form reaches a phone: until then the server refuses growth entries.

## Step 2: percentile curves

- The curves differ for girls and boys, so the app has to know which to draw. The Growth screen offers
  Off, Girl and Boy under the chart; it starts on Off. The answer is optional, can be taken back, and is
  kept on the baby, so both parents see the same. A guest sees the curves but cannot pick them.
- Five curves, the 3rd, 15th, 50th, 85th and 97th percentiles, as the publisher's own charts draw them,
  from birth to five years. Length is measured lying to two years and standing from then on, so the
  length curves step down slightly there, as published.
- The source and its date are shown under the chart, with a plain line on how to read a curve. No alerts,
  no colours for "good" or "bad", no advice.
- **Reuse terms** (checked 2026-12-21, the author's reading and not legal advice): the publisher's data
  terms let anyone use, copy and include the tables in other products for public health purposes, free of
  charge, with the source named. They rule out use that promotes a commercial product and any hint of
  endorsement. A free app for the owner's family fits; **a paid or promoted release needs the publisher's
  written permission first.**
- The app ships an extract: every seventh day and the last, five percentiles, values unchanged.

## Not included

- Reminders to measure, targets, or any judgement of whether a baby is on track.
- Imperial units, body mass index, weight-for-length, corrected age for babies born early.

## Approaches considered

| Approach | Trade-off | |
|---|---|---|
| One entry holding any of the three | Matches one visit to the clinic and one form | Chosen |
| A separate entry per measure | Simpler data, but three rows and three saves for one visit | |
| A separate table | Needs its own sync, access rules and screens for the same behaviour | |

## Change log

- 2026-12-21: created.
- 2026-12-21: step 2 made exact: the three-way pick, the five curves and the reuse terms.
- 2026-12-22: step 3 built; its row mapping is in `2026-12-21-import-design.md`.
