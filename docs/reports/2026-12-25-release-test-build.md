# Report: test build for release QA

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude Opus 5.5 (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | branch `claude/project-thread-ht173e` |

## Task

Every release goes through QA, and the gate needs the version's QA record. The owner chose (decision
card, 2026-12-25) that the Release run keeps a test build he can install, so QA covers the build that
goes to Google Play.

## Context

The signed bundle is built only after the gate passes, and the gate blocks without a QA record. A
bundle cannot be installed on a phone directly either. So there was no installable build of the
candidate to run QA on.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the QA build reaches the phone | Release run keeps a test build; the owner's usual install of `main` | Release run keeps a test build | QA covers the exact candidate; same path every release | Owner |
| When the test build is made | hand runs only; every run | hand runs only | A tag run follows QA; it never goes to Play | Agent |
| Signing key | upload key; debug key | upload key | Installs like the release build. Either way a later install from Play needs the test build removed first, since Play re-signs with its own key | Agent |
| Kept for | 30 days; 90 days | 30 days | Only needed while QA runs | Agent |

## What was done

- `.github/workflows/release.yml`: new job `candidate` (hand runs only, independent of the gate) builds
  `:app:assembleRelease` with the upload key, verifies the signature with `apksigner`, and keeps
  `app-test-build`.
- `README.md`: the Releasing section names the test build.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The workflow file parses | `yaml.safe_load` | parses | parses | STATIC | PASS |
| A release APK signed with an upload key builds and verifies | `assembleRelease` with a throwaway key, then `apksigner verify` | signed APK at `app/build/outputs/apk/release/app-release.apk` | as expected | ISOLATED | PASS |
| An unsigned build is not kept | reasoning: Gradle names it `app-release-unsigned.apk`, so verify finds no file and fails | job fails | not run | STATIC | PARTIAL |
| The job runs on GitHub with the real secrets | hand-started Release run | `app-test-build` on the run page | not run yet | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Start a Release run by hand on `main` after merge, then the owner installs `app-test-build`, tries it,
  and the QA record `docs/releases/v0.1.0-qa.md` is written from what he finds.
