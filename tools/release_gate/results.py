"""Summarises one release job's test results for the release gate.

Writes a small JUnit-style file holding only each test's name, class name and outcome, so no
password, log or stack trace leaves the job. A job step's own outcome (a lint failure, a setup
error) can be added as one more test, so the gate sees it.

Usage:
    python3 tools/release_gate/results.py --from app/build/test-results \\
        --step-name "./gradlew ci" --step-outcome "${{ steps.ci.outcome }}" \\
        --out results/unit/results.xml

Exit codes: 0 written, 2 bad input.
"""

import argparse
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

import gate

# GitHub Actions step outcomes, as the gate's test outcomes.
STEP_OUTCOMES = {
    "success": "passed",
    "failure": "failed",
    "cancelled": "failed",
    "skipped": "skipped",
}


def summarise(source, out_file, step):
    """Writes the cases under source (a folder, or None) plus step (name, outcome) if given."""
    cases = []
    if source:
        cases = gate.read_suite("results", "STATIC", source).cases
        # A wrong path, a test filter that matched nothing, or tests that were all skipped must
        # not look like a suite that ran once the step's own result is added.
        if all(case.outcome == "skipped" for case in cases):
            cases.append(gate.Case("no test ran", "job step", "failed"))
    if step:
        name, outcome = step
        if outcome not in STEP_OUTCOMES:
            raise gate.GateInputError(f"step {name}: unknown outcome {outcome}")
        cases.append(gate.Case(name, "job step", STEP_OUTCOMES[outcome]))
    suite = ET.Element("testsuite", name="summary")
    for case in cases:
        element = ET.SubElement(suite, "testcase", name=case.name, classname=case.classname)
        if case.outcome == "failed":
            ET.SubElement(element, "failure")
        elif case.outcome == "skipped":
            ET.SubElement(element, "skipped")
    out_file = Path(out_file)
    out_file.parent.mkdir(parents=True, exist_ok=True)
    ET.ElementTree(suite).write(out_file, encoding="utf-8", xml_declaration=True)


def main(argv):
    """Runs the summariser; returns the exit code."""
    parser = argparse.ArgumentParser(description="Summarise a job's test results for the gate.")
    parser.add_argument("--from", dest="source", type=Path)
    parser.add_argument("--step-name")
    parser.add_argument("--step-outcome")
    parser.add_argument("--out", required=True, type=Path)
    args = parser.parse_args(argv)
    step = (args.step_name, args.step_outcome) if args.step_name else None
    try:
        summarise(args.source, args.out, step)
    except gate.GateInputError as error:
        print(f"results: input error: {error}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
