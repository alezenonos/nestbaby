# Report: sign the release and upload it to internal testing

| | |
|---|---|
| Date created | 2026-12-22 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | Alexandros |
| Status | Complete (fourth of four PRs in the release gate design); not yet run on GitHub |
| Related | Branch `claude/project-thread-ht173e`; design `docs/superpowers/specs/2026-12-18-release-gate-design.md`; PRs 25, 28, 33 |

## Task

Alexandros wants both phones to install the app through Google Play. That is the last step of the
release gate design: build and sign the release, then upload it to Play's internal testing track,
only when the gate allows it.

## Context

After PR 33 a version tag runs every suite and the gate, and the gate job fails when the release
is blocked, but nothing was built or uploaded. On 2026-12-19 the owner was given the secret names
this change reads; his Play developer account was still waiting for Google's verification.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the key and passwords live | Committed (encrypted); repository secrets | Repository secrets | Only the release job can read them; never in chat or the repository | Agent (names given to the owner 2026-12-19) |
| Signing in Gradle | Always configured; only when the key is given | Only when `nestbaby.uploadKeystore` is set | Local and CI builds keep working without the key; the workflow refuses an unsigned bundle | Agent |
| versionCode | From the tag's numbers; the run number | The workflow's run number | Play needs a larger code for every upload; the run number only grows and needs no new code | Agent |
| Upload tool | Third-party action; Gradle plugin; own API script | `r0adkll/upload-google-play` v1.1.5, pinned to its commit | Widely used, small; a pinned commit cannot change under us; an own script would need a JWT signing library | Agent |
| When to upload | Every allowed run; tags only | Tags only; a hand-started run builds the signed bundle and keeps it on the run page | Play takes the first upload only by hand, so the hand-started run is the way to get that file | Agent |
| Track and status | internal, completed; draft | internal, completed | The owner's design chose the internal track; testers get it without another click | Owner (track), agent (status) |
| Release name | Version only; with the framework label | `<version> (not yet assessed under the framework)` | CLAUDE.md: releases carry that label until the adoption assessment is done | CLAUDE.md |
| Release record (GitHub release) | Create one; keep files on the run page | Run page (90 days) | Creating a release needs write access for the job; the run already keeps bundle and report | Agent |

## What was done

- `app/build.gradle.kts`: versionCode and versionName from `NESTBABY_VERSION_CODE` /
  `NESTBABY_VERSION_NAME` (defaults 1 and 0.1.0); an `upload` signing config, created only when
  the upload key is given, used by the release build.
- `.github/workflows/release.yml`: job `bundle`, only when the gate job succeeded: checks every
  secret by name, decodes the key to the runner's temp folder, builds `bundleRelease`, refuses an
  unsigned bundle, keeps it as `app-release-bundle`, and on a tag uploads it to internal testing.
- Code review fixes: the key and its passwords are given only to the check and build steps (not
  the whole job, so no action sees them), the decoded key is removed even when the build fails,
  and the build runs without a Gradle daemon that would outlive the step.
- README "Releasing", design section 4, assessment plan L6-GATE-01.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Workflow file valid | actionlint 1.7.7 | No findings | No findings | STATIC | PASS |
| The signed-bundle check tells signed from unsigned | `keytool -printcert -jarfile` on an unsigned and a signed jar | Unsigned refused, signed passes | `keytool` exits 0 for both, so the step looks for the `Owner:` line: unsigned refused, signed passes | ISOLATED | PASS |
| Release build is signed only with a key | `./gradlew :app:bundleRelease` without and with a throwaway key | Unsigned without, signed with; version from the settings | Without: `Not a signed jar file`; with: signed by the test key; merged manifest has versionCode 42 and versionName 0.1.0 as set | ISOLATED | PASS |
| Upload reaches Play internal testing | A tag run | Release appears in the internal track | Not run: the owner's Play account and secrets are not set up yet | - | NOT_ASSESSED |
| Gate blocks the bundle job | Gate job fails | Bundle job skipped | Not run on GitHub; follows from `if: needs.gate.result == 'success'` | STATIC | PARTIAL |

## Outstanding / next steps

1. The owner: Play developer account verified, app created with Play App Signing, upload key,
   service account with release rights on the app, and the five secrets plus the three backend
   settings in GitHub.
2. A first hand-started Release run for the first version, once its QA record (and any
   sign-off) is committed; the owner uploads its bundle in Play Console by hand.
3. From then on, a version tag uploads to internal testing.
4. Play also needs the privacy policy link and, before other families, account deletion in the
   app and on the web.

## References

- Design `docs/superpowers/specs/2026-12-18-release-gate-design.md`, section 4.

## Change log

- 2026-12-22: created.
