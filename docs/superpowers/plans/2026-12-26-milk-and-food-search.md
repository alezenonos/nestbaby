# Milk and Food Search Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One forgiving search over whole milk and food names, with bigger lists and a clear way to add a new one.

**Architecture:** `feeding/` holds the search (`NameSearch.kt`), the lists and the bottle's milk choices
(`BottleMilk.kt`), all plain Kotlin. `ui/` gets a "Which milk?" screen, and `FormScreen` a part that stays on top.

**Tech Stack:** Kotlin, Jetpack Compose, JUnit 5, screenshot tests.

**Spec:** `docs/superpowers/specs/2026-12-26-milk-and-food-search-design.md`

## Global Constraints
- Ids in `FoodCatalogue` are never renamed; the stored shape of a bottle doesn't change.
- Names only, no age or allergy advice; honey is not offered.
- The app suggests, it never corrects a name by itself.

## Review Focus
- An imported bottle whose whole name sits in `brand` is the same milk as brand + variation: listed once.
- A misspelled milk logged before must not hide the right one.
- "cows milk", "S26" and "Cow and Gate" find the listed names, and don't offer to add them.
- A comma in the food field still means several foods; "Add" shows for a single one only.
- An import still asks only "Formula or expressed milk?" about bottles that don't say.

### Task 1: Forgiving search
**Files:** create `feeding/NameSearch.kt`, test `feeding/NameSearchTest.kt`; modify `FoodCatalogue.kt`.
**Produces:** `sameName(a, b)`, `findNames(query, used, listed, names)`, `List<FoodOption>.search(query)`.
- [ ] Failing tests: the sketch's cases ("kendalim organic", "brocoli", "halumi", "goat"), order, no false hits.
- [ ] Implement; all `feeding` tests pass; commit.

### Task 2: Bigger lists
**Files:** `FoodCatalogue.kt`, `FoodCatalogueTest.kt`.
- [ ] Failing tests: the 33 brands, new variations, 123 foods by name, unique names over all groups.
- [ ] Add them; commit.

### Task 3: One milk list
**Files:** create `feeding/BottleMilk.kt`, `ui/MilkPicker.kt` and tests; modify `Entry.kt` (`Milk`), `BottleForm.kt`,
`ImportScreens.kt`; remove what the old picker alone used.
**Produces:** `BottleMilk(milk, brand, variation)` with `name`; `listedMilks()`, `Logbook.milksUsed()`, `newMilk(typed)`.
- [ ] Failing tests for each, then the code, then the screen with screenshots; commit.

### Task 4: Solids form
**Files:** `Foods.kt`, `Forms.kt` (`FormScreen(top = ...)`), `FeedForms.kt`, tests.
**Produces:** `newFood(typed, used, listed)`, `closeFood(typed, used, listed)`.
- [ ] Failing tests, then the code, then screenshots and the on-device test; commit.

### Task 5: Docs and checks
- [ ] README, report, review of the diff, `scripts/local-ci.sh`, pull request.
