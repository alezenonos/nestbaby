# Formula brands and remembered items: design

Approved by the owner on 2026-12-19 from a one-page visual. Brand names live in the app's catalogue
only (`feeding/FoodCatalogue.kt`), not in documents.

## What changes

- **Bottle form.** When the milk is formula, the form asks for a brand and then that brand's
  variation (a product line, such as its goat's milk or comfort version). Both are a text field with
  chips under it: pick a chip or type anything. Stage numbers are not asked; the amount is what is
  logged.
- **Built-in list.** Brands and variations commonly sold in Cyprus, Greece and the UK, from a survey of
  pharmacy and supermarket listings and a UK survey of formula on sale (December 2026). A brand
  without known variations is offered on its own. Each variation records the formula kinds it is
  (organic, goat's milk, comfort, anti-reflux, lactose-free, hypoallergenic, hungry baby,
  constipation relief, premature) so later statistics can group them. Soya formula is left out: none
  was found on sale.
- **Remembered items.** Whatever a parent typed (a food, a brand, a variation of a brand) is offered
  first next time. It is read from the family's own logged entries, newest first, each name once,
  ignoring case and accents. Entries already sync to both phones, so there is no separate list, no
  new table and no database change. A name stops being offered once no entry uses it.
- **Starting point.** A new bottle starts on the brand and variation of the last formula bottle that
  named one. Tapping another brand clears the variation; typing a correction keeps it.
- **Chips.** Up to eight: remembered names first, then the built-in list, both narrowed by what is
  typed. Once the field holds one of the names, the matching names stay first and the others follow, so the pick can be changed.

## Stored data

The bottle's `details` gain two optional text keys, `brand` and `variation`, written only when not
blank. Bottles saved before this read back with neither. A bottle of expressed milk keeps neither.

## Not in this change

- Managing remembered items in settings (renaming, hiding one); the owner chose reading them from
  entries.
- Formula kinds in statistics or summaries.
