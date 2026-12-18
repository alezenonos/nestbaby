# Report: add mutation testing (PIT) to CI

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete |
| Related | PR #17, branch `claude/project-thread-a3y895` |

## Task

Alexandros asked: "do we have test coverage in the repo? how would we know if something go wrong?
does ci capture logical flaws or just uni tests? do we have sufficient unit tests?" The answer was
that Kover shows which lines the tests run but not whether the tests would notice those lines
being wrong. Of the follow-ups offered, he said yes to protecting `main` and to mutation testing.

Restated: make CI fail when unit tests run logic without checking it.

## Context

CI already enforced 80% line coverage of non-UI code with Kover (recorded at 100%). Line coverage
counts a line as covered once it runs, even if no assertion depends on it. There was no check of
assertion quality.

Protecting `main` (requiring the three CI checks before merging) was the other follow-up. GitHub
settings writes are refused from the agent's environment. GitHub Free does not enforce branch
protection or rulesets on private repositories either, so Alexandros chose to skip it for now.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Do mutation testing at all | Leave CI as is; add mutation testing | Add it | Approved follow-up from the coverage question | Human |
| Tool | PIT via `info.solidsoft.pitest` (JVM-only, does not support Android modules); PIT via `pl.droidsonroids.pitest`; Arcmutate (paid) | `pl.droidsonroids.pitest` 0.3.0, PIT 1.22.1, `pitest-junit5-plugin` 1.2.3 | 0.3.0 (Oct 2026) supports AGP 9, its new DSL and built-in Kotlin; free | Agent |
| Scope | Everything; same as Kover | Same UI exclusions as Kover (`MainActivity*`, `ComposableSingletons*`, `ui.theme`) | Screenshot tests cover UI; mutating it would only add unkillable mutants | Agent |
| Kotlin null-check noise | Keep; `avoidCallsTo kotlin.jvm.internal` | Avoid | Removing an `Intrinsics.checkNotNull…` call changes nothing a test could see | Agent |
| Gate | `mutationThreshold` (counts lines no test runs); `testStrengthThreshold` (only lines tests run) | `testStrengthThreshold` = 90 | Kover already gates untested lines; data-class getters that tests only check through `equals` would otherwise count as misses. Today's score is 96%, so 90 leaves room for the inlined-stdlib noise below | Agent |
| Where it runs | Separate CI job; inside `./gradlew ci` | Inside `ci` | Takes about 45 s; one command stays the exact CI reproduction | Agent |
| Fix the gap it found | Report only; add the test | Add one test | It is a real rule (blank lines are ignored) that no test held; one small test, same PR as the tool that found it | Agent |

## What was done

- `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`: the PIT plugin and its
  configuration; `ci` now depends on `:app:pitestDebug`.
- `app/src/test/.../NaraExportTest.kt`: `ignores a blank line rather than report it as skipped`.
- `README.md`, `CLAUDE.md`: the command and the convention.

## Verification / evidence

All run locally in a cloud container (no emulator there; CI runs the integration job).

| Check | Result |
|-------|--------|
| First `:app:pitestDebug`, before any scoping | 289 mutations; 139 without coverage, almost all in UI classes and Kotlin null checks |
| After scoping | 165 mutations, 131 killed, 28 without coverage (data-class getters), test strength 94% |
| Survivor at `NaraExport.kt:30` (`if (values.all { it.isEmpty() }) continue`) | Deleting the line: unit tests still passed. So no test held the rule |
| New test with that line deleted | Fails: `ignores a blank line rather than report it as skipped() FAILED`. Line restored: passes |
| `:app:pitestDebug` after the test | Test strength 96% (131 of 137 covered mutations killed) |
| Threshold temporarily set to 99 | Fails: `Test strength score of 96 is below threshold of 99` (reverted to 90) |
| `./gradlew ci` | `BUILD SUCCESSFUL` (after retries for Maven Central HTTP 429) |
| CI on PR #17 (commit 4aa9d0a) | All three jobs green: lint/test/build (with PIT), emulator, schema |

## Outstanding / next steps

- Six survivors remain. Five report line numbers past the end of their files
  (`NaraEntryDetails.kt:98,105`, `NaraExport.kt:118`, `FoodCatalogue.kt:164`) or sit on inlined
  `filter`/`filterValues` calls (`NaraExport.kt:37,82`). These are mutations inside Kotlin's inlined
  standard-library code and look equivalent. They were not each proven equivalent.
- PIT reports "the Arcmutate kotlin plugin is not present". That paid plugin filters this noise;
  not adopted.
- Protecting `main` is on hold until the repo is public or on a paid plan (human decision).
- Crash reporting before the first beta is still a proposal, not started.

## References

- <https://github.com/koral--/gradle-pitest-plugin> (0.3.0 changelog: AGP 9 support)
- <https://pitest.org/quickstart/basic_concepts/>

## Change log

- 2026-12-18: created.
