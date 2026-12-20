# Report: mobile design best-practice guides

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, project thread) |
| Human partner | Alexandros |
| Status | Complete, awaiting review |
| Related | branch `claude/project-thread-6m5n7d` |

## Task

Alexandros asked: "Google's Material Design and Apple's guideline would be particularly useful.
can we get best practices in md files in our repo?" Goal: short, sourced design guides in the repo
that future screen work follows.

## Context

The app uses Material 3 components with a custom light palette (`ui/theme/Theme.kt`); dark theme
is planned for later; an iPhone version is a possible later step. There were no design guidelines
in the repo.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the guides live | `docs/design/`, `docs/superpowers/specs/`, root | `docs/design/` with a README index | They are standing guidance, not a one-off spec | Agent |
| Naming the two design systems | Name and link them in these guides; keep them neutral | Name and link them (recommended, pending the owner's answer) | The guides are about those references; links keep each rule traceable to its source | Owner asked on a decision card; agent proceeded on the recommendation |
| Scope | Full summaries; nestbaby-relevant rules only | nestbaby-relevant rules, with a checklist per guide | Keeps them short enough to use | Agent |
| Product choices found along the way | Decide; mark open | Marked **open** (dynamic colour, extra-dim night mode, iPhone log button) | Ambiguity goes to the owner | Agent |

## What was done

- `docs/design/README.md`: index and the nine rules both platforms share.
- `docs/design/android-material-design.md`: Material 3 and Android accessibility guidance applied to
  nestbaby, with a per-screen checklist and sources.
- `docs/design/ios-human-interface.md`: Apple HIG guidance for a future iPhone version, with a
  checklist and sources.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Apple numbers (44 pt, 4.5:1, 7:1, 200%, 17/11 pt) match Apple's pages | Read the HIG `.md` pages on 2026-12-20 | Values as published | Match | EXTERNAL | PASS |
| Android numbers (48 dp, 4.5:1, 12 sp) match Android's design pages | Read developer.android.com pages on 2026-12-20 | Values as published | Match | EXTERNAL | PASS |
| Material site rules (3 to 5 nav destinations, snackbar, FAB, Expressive) | m3.material.io | Values as published | Site blocked by the build environment's network | EXTERNAL | NOT_ASSESSED |
| Edge-to-edge enforcement, notification channels and permission, remove-animations | Not checked against a page | | | | NOT_ASSESSED |
| Docs-only change leaves the build green | `scripts/local-ci.sh` | Green | Not run: no code changed and no Android SDK in this container; PR checks run `ciQuick` | INTEGRATED | NOT_ASSESSED |
| Current app meets the guides | Not audited | | | | NOT_ASSESSED |

## Outstanding / next steps

- Owner answers: naming in the guides; dynamic colour; extra-dim night mode; iPhone log button.
- A design review of the current screens against the checklist (font sizes are fixed values
  rather than typography roles; some icon-only controls may lack descriptions).
- Re-check the NOT_ASSESSED Material items at m3.material.io.

## References

Sources are listed at the end of each guide.

## Change log

- 2026-12-20: created.
