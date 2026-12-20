# Report: Family rows that do nothing stop looking tappable

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | Issue #51; branch `fix/info-rows-not-tappable` |

## Task

Fifth of the one-PR-each fixes from the emulator QA run of 2026-12-20: issue #51.

## Context

On the Family tab every row looked the same, so "Bring in your history", "Usage and crash reports"
and the baby row looked tappable but did nothing. Only "Invite the other parent" and "Reminders" act.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to tell rows apart | Chevron on rows that open something; grey out the others; hide unbuilt rows | Chevron on rows that open something | The usual settings-list cue; information rows (members, EU storage) stay readable | Agent, within the issue |
| "Bring in your history" | Hide it; say it is coming | Say "coming soon" | Keeps the promise visible without a dead tap | Agent; easy to change |

## What was done

- `ui/FamilyScreen.kt`: a row with an action shows a grey chevron; "Bring in your history" now says
  "Import from another baby app: coming soon".
- `res/drawable/ic_chevron.xml`: the chevron (the back arrow, mirrored).
- Five Family screenshot references re-recorded.

## Verification / evidence

| Claim | Command or check | Expected | Actual | Evidence class | Status |
|-------|------------------|----------|--------|----------------|--------|
| The old references catch the change | Screenshot suite before re-recording | Family screenshots fail | 5 failed (0.32 to 0.34%) | ISOLATED | PASS |
| Only Invite and Reminders carry a chevron | New `FamilyTabOwnerScreenshot`, inspected | Chevrons on those two rows only | As expected | ISOLATED | PASS |
| Style, Lint | ktlint, detekt, Lint | Pass | Pass | STATIC | PASS |
| Full local suites | `scripts/local-ci.sh` | Green apart from known Mac-only noise | See the PR comment | ISOLATED | See PR |
| On a device | Emulator | Same as the screenshot | Not run | INTEGRATED | NOT_ASSESSED |
| CI on the branch | GitHub Actions, emulator workflow started by hand | Green | Pending | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- "Usage and crash reports" is still a plain row; it becomes a switch when reporting is built.

## References

- Issue #51.

## Change log

- 2026-12-20: created.
