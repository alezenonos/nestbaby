# Logging, part 1: the remaining forms and the Entry screen

| | |
|---|---|
| Created | 2026-12-18 |
| Status | Approved by the human partner on 2026-12-18 |
| Builds on | `2026-12-18-app-blueprint.md` (step 3), `2026-12-18-product-scope.md`, `2026-12-18-sync-design.md` |

## Intent

Finish the parent-facing half of blueprint step 3 so every kind in the "What happened?" sheet can be
logged, and every logged entry can be opened, corrected or deleted (journeys J4 and J6). Saving to
the phone's database is part 2, after the sync proof's on-device database is merged.

## Goals

- Forms for breastfeed (by hand), solids, medicine, temperature and vaccine; none marked "soon".
- An Entry screen: what, when, who logged it, who last changed it; Edit (the same form, filled in)
  and Delete (asks first).
- All logging goes through one store seam (add, update, delete, observe) so part 2 swaps the
  in-memory store for the database without touching screens.
- Medicine shows exactly the name, amount, unit and time entered (assurance critical C3).

## Non-goals

- The database, sync status, offline marker (part 2). Medicine reminders (later in scope).
- Advice of any kind: no dose limits, no vaccine schedule, no fever thresholds.

## Anti-goals

- A medicine entry whose time or amount is shown differently from what was typed (double-dose risk).
- A delete that happens on one tap with no way to stop it.

## Approaches

| Approach | Trade-off | Chosen |
|---|---|---|
| Forms and Entry screen now on the in-memory store, database in part 2 | Moves in parallel with steps 1 and 2; small rework of the store seam later | Yes, picked by the human partner |
| Wait for the sync PR, build on the database directly | No seam rework; nothing moves for now | |
| Medicine/temperature/vaccine only first | Smallest PR, critical path first; Entry screen and feed forms later | |

## Design (author's proposals, approved by the human partner)

- **Medicine:** name (typed; previously used names offered first), amount (number, decimals allowed),
  unit from ml, mg, drops, sachet, tablet; time given (defaults to now, editable). Row: "Medicine ·
  <name>", detail "<amount> <unit>". Amount must be above 0.
- **Temperature:** °C, one decimal, stepper from 37.0; accepted range 34.0 to 43.0 (outside is
  refused as a typing mistake, not as advice). Row detail "37.8 °C".
- **Vaccine:** name typed (previous names offered), date given (defaults to today). No pick-list of
  a national schedule (would be advice and country-specific).
- **Breastfeed by hand:** side, minutes, start time. **Solids:** food from the existing pick-list,
  an optional rough size, and grams under "More detail" (since 2026-12-21).
- **Entry screen:** opened by tapping any row on Today or Timeline. Shows kind, details, time in the
  parent's time zone, "Logged by Alex", "Last changed by Sam" when different. Edit opens the form
  filled in; Delete asks "Delete this entry? This removes it for both of you."
- **Data:** `updated_by` added in a new migration (set from the signed-in user by the existing times
  trigger) and in the app's synced-tables list; applied to the live project only with Alexandros's
  OK. Entry details map to the `details` JSON of the `entry` table.

## Tests

- Expected values from this design, written first: medicine row shows the typed amount, unit and
  time unchanged; edit keeps id and author and changes `updated_by`; delete removes only that entry;
  temperature bounds; screenshot test per new screen; device test logs a medicine dose end to end.

## Left to the builder

Layout details within the existing visual style; empty and error text.
