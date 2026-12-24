# Private Reports Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Optional crash reports and a weekly usage summary, sent only after a parent's yes.

**Architecture:** A `reports` package holds plain logic: this week's count, the two reports as JSON, a file
queue and a sender. `Reports` ties them to the parent's choice. Screens reach it through a composition local,
so existing screens gain no parameters.

**Tech Stack:** Kotlin, kotlinx.serialization JSON (already present), `HttpURLConnection`. No new dependency.

**Spec:** `docs/superpowers/specs/2026-12-23-private-reports-design.md`

## Global Constraints

- The lists under "What is sent" are complete; health forms are never named in a summary.
- Nothing counted, kept or sent before a yes.
- A build without a reports key shows and does nothing.

## Review Focus

1. An error whose wording quotes a note or a dose, also in its cause: no report carries it.
2. The phone is off for a month: one summary, for the last week it was open.
3. Switched off while a report waits to go: it is never sent.
4. An error that causes itself in a loop: the report still ends.
5. The app crashes while writing the report: the phone's own crash handling still runs.

### Task 1: Count a week (`reports/WeekCount.kt`)

Produces `Part`, `partOf(Entry): Part?`, `WeekCount` with `opened`, `saved`, `used`, `left`, `problem`,
`text()`, `WeekCount.read(text)`.

- [x] Tests: bands at each edge (2/3, 5/6 days; 0/1, 10/11, 50/51 entries; 0/1, 3/4 problems); a medicine
  counts as an entry and names no part; growth is a part; a count survives `text()` and `read`.

### Task 2: The two reports (`reports/ReportJson.kt`)

Produces `ReportWriter(key, phone).summary(number, count)`, `.crash(number, error, closed, at)` and
`readable(json): List<String>`.

- [x] Tests: exact set of keys of each; no wording from an error or its cause; loop of causes ends; 50 frames
  at most, those nearest the failure.

### Task 3: Queue and sender (`reports/ReportQueue.kt`, `reports/ReportSender.kt`, `reports/Post.kt`)

- [x] Tests: kept without signal, on 429 and 5xx; dropped after 2xx and other 4xx; at most 20 wait; cleared
  reports are not sent; the request on the wire.

### Task 4: The parent's choice (`reports/Reports.kt`)

- [x] Tests: nothing before a yes; card after 7 days, once; new week sends last week; guest and sign-out wipe;
  offline errors ignored; same failure once a day.

### Task 5: Screens and wiring

- [x] `ui/reports/`: card, details screen, Family row, with screenshot tests. Counting in the stores, the
  forms, the openers and the places that swallow an exception. Build key and release setting.

### Task 6: Runbook, README, report

- [x] `docs/runbooks/turn-on-reports.md`: account, data agreement, key, policy text, store form.
