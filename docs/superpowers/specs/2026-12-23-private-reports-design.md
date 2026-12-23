# Design: private crash reports and usage summaries

| | |
|---|---|
| Date | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | Approved 2026-12-23 (19:23 UTC), from a one-page visual |
| Builds on | `2026-12-18-app-blueprint.md`, `docs/legal/privacy-policy.md` |

## Why

Before other families join, the owner needs to know when the app breaks and which parts go unused. The
app holds a baby's private log, so the answer must not carry any of it.

## Goals

- A crash report when the app breaks, and one usage summary a week, each only after a parent's yes.
- Free, and kept in the EU.
- A parent can read exactly what was sent, and stop at any time.

## Non-goals

- Counting everyone: the numbers come only from parents who agree. Totals come from our own database.
- Crashes in native code, and freezes. The app store's console shows those.
- Following a parent across phones, or linking a report to an account.

## What is sent

These lists are complete.

| Crash report | Usage summary, once a week |
|---|---|
| Type of error, never its wording | The week (its Monday) |
| Where in our code | Days opened: 1 to 2, 3 to 5, 6 to 7 |
| Whether the app closed | Entries saved: none, 1 to 10, 11 to 50, more than 50 |
| When it broke | Parts used, yes or no: feeding, nappies, growth, memories, reminders, import, save a copy, invites |
| App and Android version | Forms left unsaved: none, a few, many, for feeding, nappies, growth and memories |
| Phone make and model | Sync problems: none, a few, many |
| The phone's random number | App version, and the phone's random number |

Never sent: names, email, birth date, account or family ids, notes, photos, amounts, doses, when
anything was logged, whether health forms (medicine, temperature, vaccine) are used, breast or bottle,
the wording of an error (it can quote what was typed), network name, time zone, language, screen size.

The summary is weekly because an event sent the moment a feed is saved would, with its time, rebuild
the baby's log somewhere else. The phone counts, and sends rough totals.

## Rules

- Off until a parent says yes. Before that nothing is counted, kept or sent.
- Asked once, by a card on Today, a week after the parent first opened the app on this phone. Three equal
  buttons: "Share both", "Only crash reports", "No thanks".
- Changed at any time from the Family tab, where a screen shows the last reports sent.
- Each parent chooses for their own phone. Guests are not asked and send nothing.
- The random number is made at the first yes. Switching both off, signing out, deleting the account,
  leaving the family or becoming a guest wipes it, the counts and any report still waiting.
- A failure for lack of signal is not a report.
- In a build without a reports key none of this exists: no card, and the Family tab says "Not collected".

## Approaches

| Approach | For | Against |
|---|---|---|
| The vendor's phone library, filtered | Less code; keeps up with the vendor | Adds network name, time zone, screen views and more unless each is switched off; contacts the vendor at start even when opted out; a new version can add more |
| **Our own small sender to the vendor's public address (chosen)** | Sends only what we write; no new dependency | We build the queue and the crash format |
| Reports in our own database | No new company | Grouping and charts to build; reports beside the accounts |

The approved page said "filtered library". Reading the library showed the same promise is simpler to keep,
and to prove, by not including it. What parents see and what is sent are as approved.

## Left to the builder

"A few" is 1 to 3 and "many" is 4 or more. "Used" means opened, for import, copy and invites; saved, for
the forms; and at least one switched on, for reminders.
