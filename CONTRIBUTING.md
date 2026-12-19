# Contributing

Anyone contributing to this repo — human or agent — follows the same rules.

## The rules (single source of truth)

These live in one place each; read them, don't expect this file to restate them:

- **The loop and review-gate discipline:** the
  [`disciplined-delivery`](https://github.com/alezenonos/disciplined-delivery) skill — think first
  (plan and brainstorm via `superpowers`; grill load-bearing decisions with `grill-with-docs`), TDD
  red-first, verify, then stop and ask before any git write.
- **Project conventions and working principles:** [`CLAUDE.md`](CLAUDE.md).
- **Assurance (statuses, evidence, what blocks a release):** the
  [Assurance Framework](https://github.com/alezenonos/assurance-framework-public), applied in
  [`docs/assurance/assessment-plan.md`](docs/assurance/assessment-plan.md).
- **The PR template (mandatory, every section honest):**
  [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md).

## Before you open a PR

1. **One branch = one focused change.** No bundling unrelated changes. Name it `feat/…`, `fix/…`,
   `chore/…`, `docs/…` or `test/…`.
2. **Green locally** (reproduce CI and post the results on the pull request):
   ```bash
   ANDROID_HOME="$HOME/Library/Android/sdk" scripts/local-ci.sh
   ```
3. **Run `code-review-skill` over the diff** and resolve blocking and important findings.
4. **Leave a task report** under [`docs/reports/`](docs/reports/) (from `_TEMPLATE.md`): decisions,
   what changed, evidence, outstanding items.
5. **Fill the PR template** honestly. Blank sections, placeholder text, bundled changes, or no
   evidence of human review get the PR closed without review.
6. **CI must be green** on the branch — local-only green is not "done".

## Bugs, ideas and security problems

- Bugs and ideas: open an [issue](https://github.com/alezenonos/nestbaby/issues/new/choose) from
  one of the templates. Never paste real family data.
- Security problems: report them privately, as [SECURITY.md](SECURITY.md) describes.
