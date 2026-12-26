"""Release gate: decides from test results whether a version may be released.

Reads the JUnit-style result files of every suite in the release run, gives each critical
instance of the assessment plan a status, applies the R2 gate rule with the owner's sign-off and
the QA record for the version, writes an evidence report and exits:

    0  release allowed
    1  release blocked
    2  bad input (unknown claim label, unreadable file, bad arguments)
    3  waiting for the owner's check: the version has no QA record yet, and nothing else blocks.
       The release is NOT allowed; only 0 means that

Design: docs/superpowers/specs/2026-12-18-release-gate-design.md

Usage:
    python3 tools/release_gate/gate.py --plan docs/assurance/assessment-plan.md \\
        --version v0.1.0 --commit "$GITHUB_SHA" --releases-dir docs/releases \\
        --report build/release-gate.md \\
        --suite unit:ISOLATED=app/build/test-results \\
        --suite schema:INTEGRATED=build/schema-results
"""

import argparse
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path

EVIDENCE_CLASSES = ("STATIC", "ISOLATED", "INTEGRATED", "DEPLOYED", "EXTERNAL")
BLOCKING_ALWAYS = ("FAIL", "BLOCKED")
NEEDS_SIGNOFF = ("PARTIAL", "NOT_ASSESSED")
# The classname of the case that carries a CI job step's own outcome (see results.py).
JOB_STEP = "job step"

_CLAIM_ROW = re.compile(r"^\|\s*(C\d+)\s*\|\s*(.+?)\s*\|")
_LABEL_PREFIX = re.compile(r"^(?:C\d+(?:[ _]+|$))+")
_SIGNOFF_LINE = re.compile(r"^\s*-\s*(C\d+)\s*:(.*)$")
_VERSION = re.compile(r"^v\d+\.\d+\.\d+(?:-[0-9A-Za-z.]+)?$")


class GateInputError(Exception):
    """The gate's inputs cannot be trusted; nothing is decided (exit 2)."""


@dataclass
class Case:
    name: str
    classname: str
    outcome: str  # passed, failed or skipped


@dataclass
class Suite:
    name: str
    evidence_class: str
    cases: list


@dataclass
class ClaimResult:
    status: str
    tests: list  # "suite: classname.name (outcome)"
    evidence_classes: list


@dataclass
class QaResult:
    ok: bool
    reason: str
    candidate: str | None
    missing: bool = False  # no record at all, unlike one that does not let the version through


@dataclass
class Decision:
    allowed: bool
    reasons: list
    waiting: bool  # not allowed, and the missing QA record is the only reason


def read_claims(plan_text):
    """The critical instances (ID to claim wording) from the assessment plan's table."""
    claims = {}
    for line in plan_text.splitlines():
        match = _CLAIM_ROW.match(line)
        if match:
            claims[match.group(1)] = match.group(2)
    if not claims:
        raise GateInputError("the assessment plan lists no critical instances (| C<n> | ... rows)")
    return claims


def partial_in_plan(plan_text):
    """The claims whose status in the assessment plan's table starts with PARTIAL.

    Passing tests prove only the part of such a claim they cover, so the gate cannot call it PASS.
    """
    partial = set()
    for line in plan_text.splitlines():
        if _CLAIM_ROW.match(line):
            cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
            if len(cells) >= 4 and cells[3].startswith("PARTIAL"):
                partial.add(cells[0])
    return partial


def cap_by_plan(results, partial):
    """Turns PASS into PARTIAL for the claims the plan marks partial; never raises a status."""
    for claim_id in partial:
        if claim_id in results and results[claim_id].status == "PASS":
            results[claim_id].status = "PARTIAL"


def labels(test_name):
    """The claim IDs leading a test name: 'C1 C5 import ...' or 'C1_C5_import' give C1, C5."""
    match = _LABEL_PREFIX.match(test_name)
    return re.findall(r"C\d+", match.group(0)) if match else []


def read_suite(name, evidence_class, folder):
    """Every test case in the result files (*.xml) under folder; none if it does not exist."""
    if evidence_class not in EVIDENCE_CLASSES:
        raise GateInputError(f"suite {name}: unknown evidence class {evidence_class}")
    cases = []
    folder = Path(folder)
    files = sorted(folder.rglob("*.xml")) if folder.is_dir() else []
    for path in files:
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError as error:
            raise GateInputError(f"suite {name}: cannot read {path}: {error}") from error
        for case in root.iter("testcase"):
            if case.find("failure") is not None or case.find("error") is not None:
                outcome = "failed"
            elif case.find("skipped") is not None:
                outcome = "skipped"
            else:
                outcome = "passed"
            cases.append(Case(case.get("name", ""), case.get("classname", ""), outcome))
    return Suite(name, evidence_class, cases)


def statuses(claims, suites):
    """A status for every claim, from the labelled tests in the suites."""
    found = {claim_id: [] for claim_id in claims}
    for suite in suites:
        for case in suite.cases:
            for claim_id in labels(case.name):
                if claim_id not in claims:
                    raise GateInputError(
                        f"test '{case.name}' in suite {suite.name} names {claim_id}, "
                        "which is not a critical instance in the assessment plan")
                found[claim_id].append((suite, case))

    # A suite that ran no test (none at all, or every one skipped) gives no evidence, and one
    # whose job step failed may have stopped before its later tests ran (the database checks
    # stop at the first failure), so the claims those tests would prove are not known.
    missing_suite = any(
        all(case.outcome == "skipped" for case in suite.cases)
        or any(c.classname == JOB_STEP and c.outcome == "failed" for c in suite.cases)
        for suite in suites)
    results = {}
    for claim_id, pairs in found.items():
        outcomes = {case.outcome for _, case in pairs}
        if "failed" in outcomes:
            status = "FAIL"
        elif missing_suite or "skipped" in outcomes:
            status = "BLOCKED"
        elif pairs:
            status = "PASS"
        else:
            status = "NOT_ASSESSED"
        classes = []
        for suite, _ in pairs:
            if suite.evidence_class not in classes:
                classes.append(suite.evidence_class)
        tests = [f"{s.name}: {c.classname}.{c.name} ({c.outcome})" for s, c in pairs]
        results[claim_id] = ClaimResult(status, tests, classes)
    return results


def read_signoff(text, claims):
    """The owner's accepted gaps for one version: claim ID to reason. Empty reasons don't count."""
    signoff = {}
    for line in (text or "").splitlines():
        match = _SIGNOFF_LINE.match(line)
        if not match:
            continue
        claim_id, reason = match.group(1), match.group(2).strip()
        if claim_id not in claims:
            raise GateInputError(f"sign-off names {claim_id}, which is not a critical instance")
        if reason:
            signoff[claim_id] = reason
    return signoff


def read_qa(text):
    """Whether the version's QA record lets it through."""
    if text is None:
        return QaResult(False, "no QA record for this version", None, missing=True)
    candidate = None
    blocking = []
    for line in text.splitlines():
        stripped = line.strip()
        if stripped.startswith("Candidate:"):
            candidate = stripped.removeprefix("Candidate:").strip() or None
        elif re.match(r"^-\s*BLOCKING:", stripped):
            blocking.append(stripped.split(":", 1)[1].strip())
    if candidate is None:
        return QaResult(False, "the QA record names no candidate commit", None)
    if blocking:
        return QaResult(False, "open blocking QA findings: " + "; ".join(blocking), candidate)
    return QaResult(True, f"QA done on {candidate}, no blocking findings", candidate)


def decide(results, signoff, qa, failed_tests, missing_suites=()):
    """The R2 gate rule: what blocks the release, if anything.

    failed_tests and missing_suites name every failed test and every suite that ran no test, so
    the report says what to look at; any of either blocks.
    """
    reasons = [f"suite {name} ran no tests" for name in missing_suites]
    for claim_id, result in results.items():
        if result.status in BLOCKING_ALWAYS:
            reasons.append(f"{claim_id} is {result.status}")
        elif result.status in NEEDS_SIGNOFF and claim_id not in signoff:
            reasons.append(f"{claim_id} is {result.status} and has no sign-off for this version")
    reasons += [f"test failed: {test}" for test in failed_tests]
    waiting = qa.missing and not reasons
    if not qa.ok:
        reasons.append(f"QA: {qa.reason}")
    return Decision(not reasons, reasons, waiting)


def _cell(text):
    return text.replace("|", "\\|").replace("\n", " ")


def render_report(version, commit, claims, results, signoff, qa, decision):
    """The evidence report, in Markdown."""
    if decision.allowed:
        outcome = "**Release allowed.**"
    elif decision.waiting:
        outcome = ("**Waiting for your check.** No automated check failed. Nothing goes to "
                   "Google Play until the QA record for this version is written.")
    else:
        outcome = "**Release blocked.**"
    lines = [
        f"# Release gate: {version}",
        "",
        f"Commit: `{commit}`",
        "",
        outcome,
        "",
    ]
    lines += [f"- {reason}" for reason in decision.reasons]
    if decision.reasons:
        lines.append("")
    lines += [
        "## Critical instances",
        "",
        "| ID | Claim | Status | Evidence class | Tests | Sign-off |",
        "|----|-------|--------|----------------|-------|----------|",
    ]
    for claim_id, claim in claims.items():
        result = results[claim_id]
        lines.append(
            f"| {claim_id} | {_cell(claim)} | {result.status} | "
            f"{', '.join(result.evidence_classes) or '-'} | {len(result.tests)} | "
            f"{_cell(signoff.get(claim_id, '-'))} |")
    lines += ["", "## QA", "", _cell(qa.reason), "", "## Tests behind each claim", ""]
    for claim_id in claims:
        lines.append(f"- {claim_id}: " + ("none" if not results[claim_id].tests else ""))
        lines += [f"  - {_cell(test)}" for test in results[claim_id].tests]
    lines += ["", "Exploratory QA findings are not evidence for the claims above.", ""]
    return "\n".join(lines)


def _parse_suite_arg(value):
    match = re.match(r"^([\w-]+):([A-Z]+)=(.+)$", value)
    if not match:
        raise GateInputError(f"--suite {value}: expected NAME:EVIDENCE_CLASS=FOLDER")
    return match.group(1), match.group(2), Path(match.group(3))


def _read_optional(path):
    return path.read_text() if path.is_file() else None


def main(argv):
    """Runs the gate; returns the exit code."""
    parser = argparse.ArgumentParser(description="Decide whether a version may be released.")
    parser.add_argument("--plan", required=True, type=Path)
    parser.add_argument("--version", required=True)
    parser.add_argument("--commit", required=True)
    parser.add_argument("--releases-dir", required=True, type=Path)
    parser.add_argument("--report", required=True, type=Path)
    parser.add_argument("--suite", action="append", default=[])
    args = parser.parse_args(argv)
    try:
        if not _VERSION.match(args.version):
            raise GateInputError(f"version {args.version} is not like v1.2.3")
        if not args.suite:
            raise GateInputError("no --suite given: there is nothing to decide from")
        plan_text = args.plan.read_text()
        claims = read_claims(plan_text)
        suites = [read_suite(*_parse_suite_arg(value)) for value in args.suite]
        results = statuses(claims, suites)
        cap_by_plan(results, partial_in_plan(plan_text))
        signoff = read_signoff(
            _read_optional(args.releases_dir / f"{args.version}-signoff.md"), claims)
        qa = read_qa(_read_optional(args.releases_dir / f"{args.version}-qa.md"))
    except (GateInputError, OSError) as error:
        print(f"release gate: input error: {error}", file=sys.stderr)
        return 2
    failed_tests = [f"{suite.name}: {case.classname}.{case.name}"
                    for suite in suites for case in suite.cases if case.outcome == "failed"]
    missing_suites = [suite.name for suite in suites
                      if all(case.outcome == "skipped" for case in suite.cases)]
    decision = decide(results, signoff, qa, failed_tests, missing_suites)
    report = render_report(args.version, args.commit, claims, results, signoff, qa, decision)
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(report)
    print(report)
    if decision.allowed:
        return 0
    return 3 if decision.waiting else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
