# nestbaby food and formula pick-lists design

| | |
|---|---|
| Created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Status | Approved by the human partner on 2026-12-18 |
| Builds on | `2026-12-18-product-scope.md` (Feeding, fast entry, records not advice) |

## Purpose

Give the bottle and solids forms ready-made choices, so logging a feed is a tap rather than typing.
The lists cover what parents commonly use in the EU and the UK, with Cypriot and Greek baby foods
well covered.

## Goals

- Bottle: what the bottle held (expressed breast milk, formula, cow's milk); for formula, its type
  and, optionally, its brand.
- Solids: foods grouped so the list is short to scroll, including Cypriot and Greek weaning foods
  and dishes.
- Search that finds an option by its English name or by its Greek name, in Greek or Latin letters,
  ignoring case and accents.
- Works offline: the lists ship with the app.

## Non-goals

- Age, allergy or nutrition advice of any kind, including "not before" flags. Honey is simply left
  out of the list.
- Amounts and units (the feeding form records those).
- Translating the app: Greek names are search aliases only; labels stay English.

## Approaches

| Approach | Trade-off | Chosen |
|---|---|---|
| Lists built into the app as code | Offline, versioned with the app, testable; a new food needs an app update | Yes |
| Lists stored on the server and synced | Editable without a release, but adds a table, sync rules and an empty state before first sync | No |
| Free text only | Nothing to maintain, but slow entry and inconsistent names | No; free text stays as the fallback |

Formula brands: the human partner chose types plus a short list of common brands sold in Cyprus,
Greece and the UK, over types only with the brand typed as free text.

## Design

- Each option has a stable `id` (lower snake case), an English `name` and search `aliases`. Entries
  store the `id`; an `id` is never renamed once released.
- Lists: milks (3), formula types (9), formula brands (13), solids in five groups in display order:
  first foods, vegetables, fruit, soups and dishes, protein and dairy.
- Search is a pure function over a list: trim, lowercase, strip accents, then match the query as a
  substring of the name or any alias, keeping list order. A blank query returns the whole list.
- Anything not listed is typed in by the parent. Remembering typed foods needs the on-device store,
  so it is built with the feeding form.

## Left to the builder

- Exact food entries beyond those agreed; keep each group short enough to scan.
