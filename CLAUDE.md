# CLAUDE.md

Project memory for Claude Code and other coding agents working in this repo.

## What this repo is

nestbaby is an Android app (Kotlin, Jetpack Compose) for mothers and fathers to keep track of a
baby's food, nappies and medicine. It is a clickable draft: the designed tabs, a form for every kind
of entry and an Entry screen (edit, delete) over in-memory sample data behind `EntryStore`
(`logbook/` holds the logic, `ui/` the screens). `DatabaseEntryStore` keeps entries in the synced
database (`sync/`); the app uses it for a signed-in parent in a family. With backend settings the app
opens on the account screens (`account/` holds their logic, `ui/account/` the screens,
`sync/backend/` the adapters over the backend libraries), then the baby profile, invite and join
screens (`family/`, `ui/family/`).

Layout: `app/` (the application module; `src/main` sources, `src/test` unit tests,
`src/screenshotTest` screenshot tests, `src/androidTest` integration tests),
`gradle/libs.versions.toml` (all versions), `build.gradle.kts` (root build, the `ci` task),
`settings.gradle.kts` (modules, repositories), `config/detekt/` (detekt overrides),
`.github/` (CI workflow, PR and issue templates, CODEOWNERS, Dependabot),
`docs/reports/` (one report per task), `docs/superpowers/` (designs and plans).

## How to work here

- **Follow the `disciplined-delivery` skill** (<https://github.com/alezenonos/disciplined-delivery>):
  small focused changes; plan and drive tests through the `superpowers` skills; **stop and ask
  before any git write** (branch, commit, push, PR).
- **Test first.** No production code without a failing test first. Configuration files and the
  generated wrapper are the exception.
- **Before opening a PR, run `code-review-skill` over the diff** and resolve blocking and important
  findings.
- **Every PR follows** [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md). No
  bundled or unrelated changes in one PR.
- **Every task leaves a report** under [`docs/reports/`](docs/reports/) (from `_TEMPLATE.md`):
  decisions, what was done, evidence, outstanding items.
- **A change is done only when CI is green**, not just locally. Reproduce CI before claiming done:
  ```bash
  ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew ci
  ```
- **Docs stay in sync.** Public declarations that are not self-evident carry KDoc; update the README
  in the same change that changes behaviour.

## Assurance

Every change follows the [Assurance Framework](https://github.com/alezenonos/assurance-framework-public)
(its `PRINCIPLES.md` and `AGENTS.md`). The product's risk tier is **R2** until a public release,
then **R3**; the reason, the planned controls and their status are in
[`docs/assurance/assessment-plan.md`](docs/assurance/assessment-plan.md). In practice:

- **Missing evidence is not a pass.** Every claim in a report or PR gets a status (PASS, FAIL,
  PARTIAL, BLOCKED, NOT_ASSESSED, NOT_APPLICABLE, EXPIRED) and the class of evidence behind it
  (STATIC, ISOLATED, INTEGRATED, DEPLOYED, EXTERNAL). Say what was not checked.
- **Independent expected values.** A test's expected result comes from the spec or the domain,
  never from running the code under test.
- **Critical failures block.** A failed check on a critical instance listed in the assessment
  plan blocks the release; nothing averages it away.
- **No self-approval.** An agent never approves or merges its own PR; the human partner decides.
- **No paid or destructive tests** without the human partner's approval.
- **Ambiguity goes to the owner.** Name plausible readings and ask; do not invent thresholds or
  domain rules.
- Releases are labelled "not yet assessed under the framework" until the adoption assessment in
  the plan is complete.

## Conventions

- Kotlin official style, enforced by ktlint; detekt checks code smells and Android Lint fails on
  any warning. The Compose exceptions live in `.editorconfig` and `config/detekt/detekt.yml`; do
  not silence rules to get green.
- Every version is pinned in `gradle/libs.versions.toml`. No dynamic versions.
- Backups and device transfers are off: `android:allowBackup="false"` and the two rule files in
  `app/src/main/res/xml/`. Turning them on is a deliberate decision, not a default.
- No `org.jetbrains.kotlin.android` plugin: AGP 9's built-in Kotlin compiles Kotlin.
- Unit tests use JUnit 5. The configuration cache is off (see the report of 2026-12-16).
- Kover fails CI below 80% line coverage of non-UI code; composables are covered by screenshot
  tests instead. A new screen gets a `@PreviewTest` in `app/src/screenshotTest/`; record its
  reference and commit the PNG. References are drawn on Linux, as CI draws them: on a Mac record with
  `scripts/linux-screenshots.sh record` (Docker), not `./gradlew :app:updateDebugScreenshotTestDefaultTestSuite`,
  whose macOS text differs slightly and fails CI.
- PIT mutation testing (`:app:pitestDebug`, part of `ci` but not `ciQuick`) fails below 90% test strength: of the
  small code changes it makes on lines the tests run, at least 90% must make a test fail. A survivor
  in the report is usually logic no test checks: add an assertion rather than lower the bar. Some
  survivors sit in Kotlin's inlined standard-library code (line numbers past the end of the file)
  and change nothing a test could see.
- A bug fix starts with a regression test that reproduces the bug.
- Integration tests (`app/src/androidTest`, JUnit 4 because the Android runner needs it) run on
  an emulator in a separate CI job: `./gradlew :app:pixel6Api36DebugAndroidTest`.
- To keep pull-request checks fast, pull requests on GitHub run only `ciQuick` and the schema
  tests; mutation, emulator and two-phone sync tests run on pushes to `main`. Before every push,
  run `scripts/local-ci.sh`: it runs each suite, including `ci`'s, and posts a table on the
  branch's pull request (🟢 passed, 🔴 failed, 🟠 skipped, with why), updating one comment each
  run. Before the PR exists it only prints; run it again once the PR is open. When a change
  touches the app's screens or behaviour on a device, start the CI workflow by hand on the branch
  so the emulator tests run before the owner merges.

## Working principles (after Andrej Karpathy)

Adapted from Andrej Karpathy's observations on LLM coding pitfalls (distilled by Forrest
Chang — `multica-ai/andrej-karpathy-skills`). They bias toward caution over speed; use
judgment on trivial tasks.

### 1. Think before coding
Don't assume, don't hide confusion, surface tradeoffs. State assumptions explicitly and ask
when uncertain. If multiple interpretations exist, present them — don't pick silently. If a
simpler approach exists, say so. If something is unclear, stop and name what's confusing.

### 2. Simplicity first
Minimum code that solves the problem — nothing speculative. No features beyond what was
asked; no abstractions for single-use code; no unrequested "flexibility" or "configurability";
no error handling for impossible scenarios. If you write 200 lines and it could be 50,
rewrite it. Ask: "would a senior engineer call this overcomplicated?"

### 3. Surgical changes
Touch only what you must; clean up only your own mess. Don't "improve" adjacent code,
comments, or formatting; don't refactor what isn't broken; match the existing style even if
you'd do it differently. Remove imports/variables/functions that *your* change orphaned, but
leave pre-existing dead code (mention it instead). Every changed line should trace directly
to the request.

### 4. Goal-driven execution
Define success criteria, then loop until verified. "Add validation" → "write tests for
invalid inputs, then make them pass." "Fix the bug" → "write a failing test that reproduces
it, then make it pass." "Refactor X" → "ensure tests pass before and after." For multi-step
work, state a brief plan with a verification check per step.

---

Source: <https://github.com/multica-ai/andrej-karpathy-skills> — Karpathy's commentary on LLM
coding pitfalls, distilled into these guidelines.
