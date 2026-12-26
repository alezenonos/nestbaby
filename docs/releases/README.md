# Release records

The release gate (`tools/release_gate/gate.py`, design in
`docs/superpowers/specs/2026-12-18-release-gate-design.md`) reads two files per version from this
folder. Both are committed before the version is tagged, so they are part of the released commit.

## `<version>-qa.md`: the QA record (required)

Every release goes through exploratory QA on a release candidate. The gate blocks the release when
this file is missing, names no candidate, or holds a blocking finding. When the missing file is the
only thing left, a run started by hand says "Waiting for your check" instead of failing; it still
builds nothing for Google Play. A tag without the file fails.

```markdown
# QA v0.1.0

Candidate: 1a2b3c4

- BLOCKING: the bottle form loses the amount after rotating the phone
- NOTE: the timeline scrolls slowly with many entries
```

- `Candidate:` names the commit that was tested.
- `- BLOCKING:` is a finding that must be fixed first. Once fixed, change it to `- NOTE:` and say
  what fixed it.
- QA findings are not evidence for the critical instances; a real finding becomes a scripted test.

## `<version>-signoff.md`: accepted gaps (only when needed)

A critical instance in `docs/assurance/assessment-plan.md` that is NOT_ASSESSED or PARTIAL blocks the release
unless the owner accepts the gap for this version, one line per instance with a reason:

```markdown
# Sign-off v0.1.0

- C6: restore not rehearsed yet; the family keeps the paper record for the first month
```

A sign-off covers only the version in its file name and never clears FAIL or BLOCKED. Only the
owner writes this file.
