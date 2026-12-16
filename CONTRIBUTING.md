# Contributing

Anyone contributing to this repo — human or agent — follows the same rules.

## The rules (single source of truth)

These live in one place each; read them, don't expect this file to restate them:

- **The loop and review-gate discipline:** the
  [`disciplined-delivery`](https://github.com/alezenonos/disciplined-delivery) skill — think first
  (plan and brainstorm via `superpowers`; grill load-bearing decisions with `grill-with-docs`), TDD
  red-first, verify, then stop and ask before any git write.
- **Project conventions and working principles:** [`CLAUDE.md`](CLAUDE.md).
- **The PR template (mandatory, every section honest):**
  [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md).

## Before you open a PR

1. **One branch = one focused change.** No bundling unrelated changes. Name it `feat/…`, `fix/…`,
   `chore/…`, `docs/…` or `test/…`.
2. **Green locally** (reproduce CI):
   ```bash
   ANDROID_HOME="$HOME/Library/Android/sdk" ./gradlew ci
   ```
3. **Run `code-review-skill` over the diff** and resolve blocking and important findings.
4. **Leave a task report** under [`docs/reports/`](docs/reports/) (from `_TEMPLATE.md`): decisions,
   what changed, evidence, outstanding items.
5. **Fill the PR template** honestly. Blank sections, placeholder text, bundled changes, or no
   evidence of human review get the PR closed without review.
6. **CI must be green** on the branch — local-only green is not "done".
