# Report: Count two imported bottles at one time as two feeds

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #191 (NB06) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Fix the audit's sixth finding: two separate bottles brought in from another app, at the same time, count as one feed.

## Context

A bottle of both milks in the other app's file becomes two entries here, and the app counted them as one feed by their time. Two separate bottles at the same minute, one of each milk, look the same.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the two halves of a bottle are known | By time; by which record of the file they came from | By the record | The file says it; the time only suggests it | Agent |
| Bottles brought in before this | Count as two; leave as they are | Leave as they are | Nothing on the phone says which they were, and most were one bottle | Agent |

## What was done

- An import keeps with each bottle which record of the file it was (`importing/ImportedRows.kt`), where edits and saved copies keep it.
- The log joins two halves only when the record is the same too (`logbook/WholeBottle.kt`).

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C3: two records at one time are two feeds, and one of both milks is one | `ImportedRowsTest`; it failed with the old rule put back | 2 feeds of 180 ml; 1 feed | 2 feeds of 180 ml; 1 feed | ISOLATED | PASS |
| A bottle brought in before counts as before | Same | 1 feed | 1 feed | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Two separate bottles brought in before this version still count as one.
- Not tried with a real export file.

## Change log

- 2026-12-26: created.
