# Report: A dark screen for night feeds

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | PR 155 |

## Task

Alexandros asked for a plan for three improvements and approved it ("Yes, all three as drawn"), to be
built one pull request each. This is the first: every screen in dim, warm colours for night feeds,
chosen on each phone, with no white flash when the app opens.

## Context

The app had one light look. Its colours were fixed values used directly by about 30 files, and the
phone drew a white screen while the app started. The design guide already named a bright screen at 3 AM
as the worst case.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| When it is dark | Follow the phone only; a choice | Same as the phone, always light, always dark, or dark at night | The approved plan | Owner |
| First setting and hours | | Same as the phone; the night is 19:00 to 07:00 and can be changed | The approved plan, on the agent's suggestion | Owner |
| Where it is kept | Synced; on the phone | On the phone, and kept at sign-out | Each parent wakes at other times; it says nothing about the family | Agent |
| Colours | The component library's own dark greys; a warm set | A warm set of its own, with filled buttons kept dim | The library's dark look has cold greys and bright filled buttons, which light up a dark room | Agent |
| While the app starts, with "Dark at night" | Light or dark by day | Dark at any hour | The phone draws that moment before the app can look at the clock. A dark moment by day is harmless; a white one at night is the thing to avoid | Agent |
| Before Android 12 | A workaround; the phone's own look | While the app starts it follows the phone's own look, then the choice | Older phones cannot be told before the app runs | Agent |
| Printed pages | | Always the light colours | Paper is white | Owner, in the plan |
| Switching at 19:00 with the app open | Restart the screens; repaint in place | Repaint in place | A half-filled form must not be lost | Agent |

## What was done

- `look/ScreenPrefs.kt`: the choice, the hours, and whether it is dark at a given time.
- `ui/theme/Palette.kt`, `Theme.kt`: a light and a dark palette; every screen reads its colours from
  the one on show. The light colours are unchanged.
- `ui/look/`: the "Screen" row on the Family tab and its screen.
- `MainActivity.kt`, the manifest and the two `themes.xml`: follows the choice and the clock, and sets
  the phone's bars and what it shows while the app starts.
- Screens that used white or a tint directly now use the palette. The outside sign-in button has its
  provider's own dark colours.
- The time window check moved out of the reminders' quiet hours into `LocalTime.within`, used by both.
- README, product scope, blueprint and design guide updated. No database change.
- `SignOutTest`, which this change does not otherwise touch, failed now and then (once in the checks on
  GitHub, once locally): it could sign in before the client had finished starting, which then set it to
  signed out. In a loop, 18 of 3,000 tries failed; with the test waiting for the client, none did.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The choice, the hours and the first setting work and survive a restart | `ScreenPrefsTest` | The approved plan: 19:00 to 07:00, both ends checked to the minute | As expected | ISOLATED | PASS |
| Words are readable in both looks | `PaletteTest` | At least 4.5:1, and 3:1 for a control's outline (accessibility guidelines) | As expected | ISOLATED | PASS |
| Nothing behind the words is bright in the dark | `PaletteTest` | Brightness below 0.1 of white, a limit picked by the agent | It first failed on two strong fills, which were made darker | ISOLATED | PASS |
| The light look did not change | All screenshot references from before this change | No difference | No reference changed | ISOLATED | PASS |
| Every screen is readable in the dark | Every screenshot test drawn once in the dark and looked at | Nothing unreadable; photos keep their colours; printed pages white | Three faults found (switches that are off, the selected tab's name, bright filled buttons) and fixed; ten dark references kept | ISOLATED | PASS |
| Style, code smells, Lint, unit tests, coverage, screenshots, debug build | `./gradlew ciQuick` | Green | All green | ISOLATED | PASS |
| Mutation testing | `./gradlew :app:pitestDebug` | At least 90% | 90% | ISOLATED | PASS |
| Picking a choice turns the screens and the start of the app dark, it survives a restart, and it goes back to the phone's own | `DarkScreenTest` on an emulator, in the hand-started CI run | As the plan says | As expected, at commit `cdd03db` | INTEGRATED | PASS |
| No white flash when opening the app at night on a real phone | By hand | None | Not tried | DEPLOYED | NOT_ASSESSED |

The tests were written before the code, but the code was also written before the tests first ran: that
first run was held up by the download of the build's libraries. So the choice's tests were never seen
failing for the missing feature. The palette's tests did fail, and led to changes.

## Outstanding / next steps

- Merge only after the full test build is out (owner's order).
- Try it on a real phone in a dark room, including opening the app at night.
- That "Same as the phone" hands the start of the app back to the phone rests on `DarkScreenTest`; the
  platform's documentation does not spell it out for a single app.
- Next from the same plan: this time yesterday on Today, then how each food went down.

## References

- `docs/design/android-material-design.md`, section 4.

## Change log

- 2026-12-25: created.
- 2026-12-26: mutation and emulator results added; main merged again.
