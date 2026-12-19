# Report: Polish the README and add standard repository files

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | branch `claude/project-thread-q12fer` |

## Task

"The repo should be updated in terms of readme, professional looking repo and best practices."
Goal as understood: a README that says what nestbaby is and where it stands today, plus the
community and hygiene files a well-kept repository has.

## Context

The README described the build and checks well but opened straight into the current draft, with no
overview of what the app is for, no privacy statement and no link to the design or assurance docs.
CI, Dependabot, a PR template and CONTRIBUTING.md already existed. The repository had no security
policy, issue templates, code owners or line-ending rules. The repository became public on
2026-12-18, while this work was in progress, so the work was rebased on the new `main` and the
README's status written against it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| README content | Rewrite from scratch; extend the existing one | Extend: add an overview, status, privacy section and contents; keep the build and checks sections word for word | The build and checks text on `main` was accurate and recent | Agent |
| Naming in docs | Name the backend products; stay neutral | Stay neutral in prose; file paths keep their names | Repo docs avoid naming vendors and other apps | Human (standing rule) |
| Line endings | Force CRLF on `gradlew.bat`; leave it as committed | `*.bat -text` | Forcing CRLF would rewrite the generated wrapper script in the index | Agent |
| Licence | None; MIT; Apache 2.0 | None for now: all rights reserved, said plainly in the README | A family app gains nothing yet from an open licence, and one cannot be taken back from copies | Alexandros (2026-12-18) |
| Security reports | Contact by other means; GitHub private vulnerability reporting | GitHub private reporting | The repository is public; reports stay private and need no address in the repo | Agent, under Alexandros's go-ahead |
| Code of conduct | Add one; leave it out | Left out | A private family project with one maintainer gains nothing from it | Agent |

## What was done

- `README.md`: badges, contents, "What it does", "Status", "Privacy", the checks split into `ci`
  and separate CI jobs, layout and contributing updated, and a clearer licence statement.
- `SECURITY.md`: how to report a problem privately and what counts.
- GitHub settings (not files) could not be changed from the agent's session, which may not write
  repository settings; they are listed under outstanding items.
- `.github/ISSUE_TEMPLATE/`: bug report and feature request forms, blank issues off, and a link to
  private security reporting.
- `.github/CODEOWNERS`: the maintainer reviews every change.
- `.gitattributes`: LF line endings, binary files marked, the Windows wrapper left as committed.
- `CONTRIBUTING.md` and `CLAUDE.md`: point to the new files.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Issue forms are valid YAML | `yaml.safe_load` on each file | Parses | Parses | STATIC | PASS |
| `.gitattributes` rewrites no committed file | `git add --renormalize .` | No changes | No changes | STATIC | PASS |
| README status matches `main` | Read against `app/src/main/kotlin/`, the CI workflow and `docs/reports/2026-12-18-sync-proof-phone.md` | Every claim traceable | Traceable | STATIC | PASS |
| Issue forms and the security link render on GitHub | Open them on GitHub after merge | Forms shown, blank issues off | Not checked before merge | EXTERNAL | NOT_ASSESSED |
| `./gradlew ci` | Not run: no Android SDK in this container, and no file the Gradle build reads changed | Green | Not run; CI on the pull request runs `ciQuick` | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- Owner, in the repository's Settings: turn on private vulnerability reporting (Security >
  Advisories); until then the link in `SECURITY.md` works only for the maintainer.
- Owner, in the repository's About box: a description and topics; turn off the unused wiki
  (Settings > Features).
- A licence, if the owner later wants others to reuse the code.
- Branch protection for `main` (required checks, code-owner review) is a GitHub setting the owner
  may want; not changed here.

## References

- [GitHub docs: issue forms](https://docs.github.com/en/communities/using-templates-to-encourage-useful-issues-and-pull-requests/syntax-for-issue-forms)
- [GitHub docs: CODEOWNERS](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/about-code-owners)

## Change log

- 2026-12-18: created.
