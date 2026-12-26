# Report: a baby born early, growth curves from the due date

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-3f02dr`; migration `20261225200000_child_due_date.sql`; the rest of the health profile: [report](2026-12-25-health-profile.md) |

## Task

A "preterm" option in the baby's profile, so that the growth curves use the age from the due date (2026-12-21). It was
waiting for a health professional to check the rules. On 2026-12-25 Alexandros decided that none will: "Born early wont
be assess by a doctor. Better add an asterisk or caveat it in our terms". So it is built with a note on the screens and
a line in the terms, after comparing the rules with published guidance.

## Context

The published curves are for babies born at term. A baby born five weeks early looks small next to them, because
they had five weeks more to grow. Growth charts correct for that by counting age from the due date, for a time.

## What the guidance says

Read on 2026-12-25. "Weeks" is the length of the pregnancy at birth.

| Question | British growth assessment standards, March 2026 | Others |
|---|---|---|
| Who | Born before 37 weeks; 37 weeks or later is plotted from birth | The UK's digital charts now correct every baby, also at term |
| From when on these curves | Two weeks after the due date | Alberta and Minnesota switch at the due date, on other charts |
| Until when | 1 year if born at 32 to 36 weeks, 2 years if born before 32, when plotted by hand | 2 years for all (Alberta, Minnesota, Nationwide Children's), some 3; the UK's digital charts: throughout childhood |

The first column matches the paper behind the UK charts (2011) and New Zealand's 2010 factsheet, which the design
started from. The paper counts the year or two from the due date, and so does the app. UK pages point to a special
chart for very early babies, which the app does not have.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| A health professional's check | Wait for one; build with a note | Build with a note on the screens and in the terms | None is planned | Human |
| Which rules | British 2026 standards; two years for all; throughout childhood | The British standards | Newest full set for charts that use these curves, and the design's rules already matched | Agent, unconfirmed |
| How the chart shows it | Age axis from the due date; axis from birth with the curves moved | From birth, curves moved | Measurements from before the due date stay on the chart | Agent, unconfirmed (the design drew the other) |
| When the counting ends | Smooth it over; let the curves step | A small step, and the note gives the date | It is what the guidance does | Agent |
| The age on Today | Real age; corrected age | Real age, and the form says so | One meaning of age | Agent, in the design |
| Who sees the date | Parents; the whole family | The whole family | A guest's growth chart needs it | Agent, in the design |
| Checking the two dates | On the server too; app only | App only | A refused change would hold up everything else the phone has to send | Agent |

## What was done

- `logbook/BornEarly.kt`: the rules, their words and the note; `DueDate` saves the date.
- `ui/family/BornEarlyScreen.kt`, opened from the health profile by parents. A date that is not after the birth, or
  more than 20 weeks after it, cannot be saved.
- The Growth screen moves the curves and says what it did, with the note, to guests too.
- Server: an optional `due_date` on the baby. The access rules and the sync settings stay as they are.
- The note in a saved copy names the due date. Like the sex, it does not come back with the copy.
- Terms (item 2) and privacy policy (what we keep, what guests see).

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Who is counted from the due date, from when and until when | `BornEarlyTest`, at each limit and one day past it | The British standards above | As expected | ISOLATED | PASS |
| A parent changes the due date, a guest cannot | `supabase/tests/run.sh` | The baby's profile rules | All passed | INTEGRATED | PASS |
| The rules are right for a particular baby | | A health professional's view | None asked, by decision | EXTERNAL | NOT_ASSESSED |
| Lint, unit tests, coverage, mutation, screenshots, build, schema tests | `scripts/local-ci.sh` | Green | All passed | ISOLATED | PASS |
| Emulator and two-phone tests | | Green | Not run: they need GitHub | INTEGRATED | NOT_ASSESSED |
| On a real phone | | | Not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Order on release: the server change first, with Alexandros's go-ahead, then the app. A phone with the app but
  without the column on the server cannot upload anything until the column is there.
- Merge after the full test build that is being prepared.
- The "Last updated" dates of the policy and terms and `POLICY_VERSION` must be the day this ships.

## References

- British Society for Paediatric Endocrinology and Diabetes, Clinical standards for growth assessment and referral,
  March 2026, standard 2.5: <https://www.bsped.org.uk/media/lc2f4gra/bsped-clinical-standards-for-growth-assessment-and-referral_2026.pdf>
- Cole, Wright and Williams, Designing the new UK-WHO growth charts, 2011: <https://pmc.ncbi.nlm.nih.gov/articles/PMC3546314>
- Royal College of Paediatrics and Child Health, digital growth charts, date and age calculations, September 2026:
  <https://growth.rcpch.ac.uk/clinician/date-age-calculations/>
- New Zealand Ministry of Health, factsheet 5, plotting preterm infants, 2010:
  <https://www.tewhatuora.govt.nz/assets/For-the-health-sector/Specific-life-stage/child-health/Growth-Charts-v2/factsheet-5-growth-charts-well-child.pdf>
- UK-WHO boys' chart, 0 to 4 years: <https://www.sign.ac.uk/media/1435/boys_0-4_years_growth_chart.pdf>
- Alberta Health Services, growth chart protocol, 2023: <https://www.albertahealthservices.ca/assets/info/nutrition/if-nfs-cgm-gc-protocol.pdf>
- Minnesota Department of Health, risk code 142, April 2026: <https://www.health.state.mn.us/people/wic/localagency/riskcodes/142.html>
- Nationwide Children's Hospital, growth charts for premature babies, 2020:
  <https://www.nationwidechildrens.org/family-resources-education/700childrens/2020/01/growth-charts-for-premature-babies>

## Change log

- 2026-12-25: created.
