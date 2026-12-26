"""Tests for the release gate.

Every expected status here comes from the rules in
docs/superpowers/specs/2026-12-18-release-gate-design.md, not from running the gate.
"""

import tempfile
import unittest
from pathlib import Path

import gate

PLAN = """# Assessment plan

| ID | Claim | Control | Status |
|----|-------|---------|--------|
| C1 | An entry is saved to the right child | L2-ID-01 | NOT_ASSESSED |
| C2 | A parent can never read another family's data | L1-SEC-03 | NOT_ASSESSED |
| C3 | A medicine entry shows the dose that was entered | L2-NUM-03 | NOT_ASSESSED |

| Control | Existing measures | Gap | Status |
|---------|-------------------|-----|--------|
| L0-USE-04 Intended use | Specs | None | NOT_ASSESSED |
"""

QA_OK = "# QA v0.1.0\n\nCandidate: abc1234\n\n- NOTE: the timeline scrolls slowly\n"


def junit(*cases):
    """A JUnit-style result file. Each case is (name, outcome)."""
    body = []
    for name, outcome in cases:
        inner = {
            "passed": "",
            "failed": "<failure message='boom'>trace</failure>",
            "error": "<error message='crash'>trace</error>",
            "skipped": "<skipped/>",
        }[outcome]
        body.append(f'<testcase name="{name}" classname="com.example.SomeTest">{inner}</testcase>')
    return f'<?xml version="1.0"?><testsuite name="s">{"".join(body)}</testsuite>'


class Workspace:
    """A temporary folder holding suites, a plan and release records."""

    def __init__(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        (self.root / "releases").mkdir()
        self.plan = self.root / "plan.md"
        self.plan.write_text(PLAN)

    def suite(self, name, *cases, nested="TEST-a.xml"):
        folder = self.root / name
        path = folder / nested
        path.parent.mkdir(parents=True, exist_ok=True)
        if cases:
            path.write_text(junit(*cases))
        return folder

    def release_file(self, name, text):
        (self.root / "releases" / name).write_text(text)

    def run(self, *suite_args, version="v0.1.0"):
        report = self.root / "report.md"
        argv = [
            "--plan", str(self.plan),
            "--version", version,
            "--commit", "abc1234",
            "--releases-dir", str(self.root / "releases"),
            "--report", str(report),
        ]
        for arg in suite_args:
            argv += ["--suite", arg]
        code = gate.main(argv)
        return code, report.read_text() if report.exists() else ""

    def close(self):
        self._tmp.cleanup()


def results_for(*cases, suites=None):
    """Statuses for one ISOLATED suite holding the given cases."""
    claims = gate.read_claims(PLAN)
    if suites is None:
        suites = [gate.Suite("unit", "ISOLATED", [gate.Case(n, "T", o) for n, o in cases])]
    return gate.statuses(claims, suites)


class ReadClaims(unittest.TestCase):
    def test_reads_ids_and_wording_from_the_critical_instance_table(self):
        claims = gate.read_claims(PLAN)
        self.assertEqual(list(claims), ["C1", "C2", "C3"])
        self.assertEqual(claims["C3"], "A medicine entry shows the dose that was entered")

    def test_a_plan_without_claims_is_an_input_error(self):
        with self.assertRaises(gate.GateInputError):
            gate.read_claims("# Nothing here\n")


class PlanPartial(unittest.TestCase):
    plan = PLAN.replace("| L2-NUM-03 | NOT_ASSESSED |",
                        "| L2-NUM-03 | PARTIAL (ISOLATED): time zone not yet |")

    def test_reads_claims_the_plan_marks_partial(self):
        self.assertEqual(gate.partial_in_plan(self.plan), {"C3"})

    def test_a_plan_without_partial_claims(self):
        self.assertEqual(gate.partial_in_plan(PLAN), set())

    def test_passing_tests_for_a_partial_claim_give_partial(self):
        results = {"C1": gate.ClaimResult("PASS", ["t"], ["ISOLATED"]),
                   "C3": gate.ClaimResult("PASS", ["t"], ["ISOLATED"])}
        gate.cap_by_plan(results, {"C3"})
        self.assertEqual(results["C1"].status, "PASS")
        self.assertEqual(results["C3"].status, "PARTIAL")

    def test_the_plan_never_raises_a_status(self):
        for status in ("FAIL", "BLOCKED", "NOT_ASSESSED"):
            with self.subTest(status=status):
                results = {"C3": gate.ClaimResult(status, [], [])}
                gate.cap_by_plan(results, {"C3"})
                self.assertEqual(results["C3"].status, status)


class Labels(unittest.TestCase):
    def test_one_id_leading_a_spaced_name(self):
        self.assertEqual(gate.labels("C3 a dose is shown as it was entered"), ["C3"])

    def test_several_ids_leading_an_underscored_name(self):
        self.assertEqual(gate.labels("C1_C5_import_lands_in_own_family"), ["C1", "C5"])

    def test_several_ids_with_spaces(self):
        self.assertEqual(gate.labels("C1 C5 import lands in own family"), ["C1", "C5"])

    def test_an_id_later_in_the_name_is_not_a_label(self):
        self.assertEqual(gate.labels("dose C3 is shown"), [])

    def test_lowercase_is_not_a_label(self):
        self.assertEqual(gate.labels("c3 dose"), [])

    def test_a_word_starting_with_c_and_digits_needs_a_separator(self):
        self.assertEqual(gate.labels("C3PO walks"), [])

    def test_a_name_that_is_only_an_id(self):
        self.assertEqual(gate.labels("C2"), ["C2"])

    def test_junit_parameter_suffix_after_an_id(self):
        self.assertEqual(gate.labels("C2[1]"), [])


class Statuses(unittest.TestCase):
    def test_all_labelled_tests_passed_is_pass(self):
        r = results_for(("C1 one", "passed"), ("C1 two", "passed"))
        self.assertEqual(r["C1"].status, "PASS")
        self.assertEqual(r["C1"].evidence_classes, ["ISOLATED"])
        self.assertEqual(len(r["C1"].tests), 2)

    def test_one_failure_among_passes_is_fail(self):
        r = results_for(("C1 one", "passed"), ("C1 two", "failed"))
        self.assertEqual(r["C1"].status, "FAIL")

    def test_skipped_labelled_test_blocks(self):
        r = results_for(("C1 one", "passed"), ("C1 two", "skipped"))
        self.assertEqual(r["C1"].status, "BLOCKED")

    def test_no_labelled_test_is_not_assessed(self):
        r = results_for(("plain test", "passed"))
        self.assertEqual({k: v.status for k, v in r.items()},
                         {"C1": "NOT_ASSESSED", "C2": "NOT_ASSESSED", "C3": "NOT_ASSESSED"})

    def test_fail_wins_over_skip(self):
        r = results_for(("C1 one", "skipped"), ("C1 two", "failed"))
        self.assertEqual(r["C1"].status, "FAIL")

    def test_missing_suite_blocks_every_claim_not_failed(self):
        suites = [
            gate.Suite("unit", "ISOLATED", [gate.Case("C1 ok", "T", "passed"),
                                            gate.Case("C2 bad", "T", "failed")]),
            gate.Suite("emulator", "INTEGRATED", []),
        ]
        r = results_for(suites=suites)
        self.assertEqual(r["C1"].status, "BLOCKED")
        self.assertEqual(r["C2"].status, "FAIL")
        self.assertEqual(r["C3"].status, "BLOCKED")

    def test_a_suite_whose_tests_were_all_skipped_counts_as_missing(self):
        suites = [
            gate.Suite("unit", "ISOLATED", [gate.Case("C1 ok", "T", "passed")]),
            gate.Suite("emulator", "INTEGRATED", [gate.Case("plain", "T", "skipped")]),
        ]
        r = results_for(suites=suites)
        self.assertEqual(r["C1"].status, "BLOCKED")

    def test_a_suite_whose_job_step_failed_counts_as_cut_short(self):
        # The database checks stop at the first failure, so the checks after it never report.
        suites = [
            gate.Suite("unit", "ISOLATED", [gate.Case("C1 ok", "T", "passed")]),
            gate.Suite("schema", "INTEGRATED", [gate.Case("C2 bad", "schema", "failed"),
                                                gate.Case("schema tests", "job step", "failed")]),
        ]
        r = results_for(suites=suites)
        self.assertEqual(r["C1"].status, "BLOCKED")
        self.assertEqual(r["C2"].status, "FAIL")
        self.assertEqual(r["C3"].status, "BLOCKED")

    def test_a_failed_test_in_a_step_that_passed_does_not_block_other_claims(self):
        suites = [
            gate.Suite("unit", "ISOLATED", [gate.Case("C1 ok", "T", "passed"),
                                            gate.Case("plain", "T", "failed"),
                                            gate.Case("checks", "job step", "passed")]),
        ]
        r = results_for(suites=suites)
        self.assertEqual(r["C1"].status, "PASS")

    def test_evidence_classes_come_from_the_suites_that_hold_the_tests(self):
        suites = [
            gate.Suite("unit", "ISOLATED", [gate.Case("C2 a", "T", "passed")]),
            gate.Suite("schema", "INTEGRATED", [gate.Case("C2 b", "T", "passed")]),
        ]
        r = results_for(suites=suites)
        self.assertEqual(r["C2"].evidence_classes, ["ISOLATED", "INTEGRATED"])

    def test_unknown_label_is_an_input_error(self):
        with self.assertRaises(gate.GateInputError):
            results_for(("C9 not in the plan", "passed"))


class ReadSuite(unittest.TestCase):
    def setUp(self):
        self.ws = Workspace()

    def tearDown(self):
        self.ws.close()

    def test_reads_result_files_in_nested_folders(self):
        folder = self.ws.suite("unit", ("C1 a", "passed"), ("b", "skipped"),
                               nested="deep/er/TEST-x.xml")
        suite = gate.read_suite("unit", "ISOLATED", folder)
        self.assertEqual([(c.name, c.outcome) for c in suite.cases],
                         [("C1 a", "passed"), ("b", "skipped")])

    def test_an_error_counts_as_a_failure(self):
        folder = self.ws.suite("unit", ("C2 crashes", "error"))
        self.assertEqual(gate.read_suite("unit", "ISOLATED", folder).cases[0].outcome, "failed")

    def test_reads_testsuites_wrapper(self):
        folder = self.ws.root / "wrapped"
        folder.mkdir()
        (folder / "r.xml").write_text(
            "<testsuites><testsuite><testcase name='C1 x' classname='T'/></testsuite></testsuites>")
        self.assertEqual(len(gate.read_suite("w", "ISOLATED", folder).cases), 1)

    def test_a_missing_folder_is_an_empty_suite(self):
        suite = gate.read_suite("gone", "ISOLATED", self.ws.root / "nope")
        self.assertEqual(suite.cases, [])

    def test_an_unreadable_result_file_is_an_input_error(self):
        folder = self.ws.root / "broken"
        folder.mkdir()
        (folder / "r.xml").write_text("<testsuite><testcase")
        with self.assertRaises(gate.GateInputError):
            gate.read_suite("broken", "ISOLATED", folder)

    def test_an_unknown_evidence_class_is_an_input_error(self):
        with self.assertRaises(gate.GateInputError):
            gate.read_suite("unit", "SOMEWHERE", self.ws.root)


class SignOff(unittest.TestCase):
    claims = gate.read_claims(PLAN)

    def test_reads_ids_and_reasons(self):
        text = "# Sign-off v0.1.0\n\n- C3: no medicine screen in this release\n- C1:  later  \n"
        self.assertEqual(gate.read_signoff(text, self.claims),
                         {"C3": "no medicine screen in this release", "C1": "later"})

    def test_no_file_is_no_signoff(self):
        self.assertEqual(gate.read_signoff(None, self.claims), {})

    def test_an_empty_reason_is_not_a_signoff(self):
        self.assertEqual(gate.read_signoff("- C3:   \n", self.claims), {})

    def test_an_unknown_id_is_an_input_error(self):
        with self.assertRaises(gate.GateInputError):
            gate.read_signoff("- C8: typo\n", self.claims)


class Qa(unittest.TestCase):
    def test_a_record_with_a_candidate_and_only_notes_is_ok(self):
        qa = gate.read_qa(QA_OK)
        self.assertTrue(qa.ok)
        self.assertEqual(qa.candidate, "abc1234")

    def test_a_missing_record_blocks(self):
        self.assertFalse(gate.read_qa(None).ok)

    def test_a_record_without_a_candidate_blocks(self):
        self.assertFalse(gate.read_qa("- NOTE: fine\n").ok)

    def test_a_blocking_finding_blocks(self):
        qa = gate.read_qa(QA_OK + "- BLOCKING: the bottle form loses the amount\n")
        self.assertFalse(qa.ok)
        self.assertIn("the bottle form loses the amount", qa.reason)


class Decide(unittest.TestCase):
    def decide(self, statuses, signoff=None, qa=QA_OK, any_failed=False):
        results = {k: gate.ClaimResult(s, [], []) for k, s in statuses.items()}
        failed = ["unit: T.some test"] if any_failed else []
        return gate.decide(results, signoff or {}, gate.read_qa(qa), failed)

    def test_all_pass_with_qa_is_allowed(self):
        self.assertTrue(self.decide({"C1": "PASS", "C2": "PASS"}).allowed)

    def test_not_assessed_without_signoff_blocks(self):
        d = self.decide({"C1": "PASS", "C2": "NOT_ASSESSED"})
        self.assertFalse(d.allowed)
        self.assertTrue(any("C2" in r for r in d.reasons))

    def test_not_assessed_with_signoff_is_allowed(self):
        self.assertTrue(self.decide({"C1": "PASS", "C2": "NOT_ASSESSED"},
                                    signoff={"C2": "accepted for the family release"}).allowed)

    def test_partial_without_signoff_blocks(self):
        self.assertFalse(self.decide({"C1": "PARTIAL"}).allowed)

    def test_partial_with_signoff_is_allowed(self):
        self.assertTrue(self.decide({"C1": "PARTIAL"}, signoff={"C1": "rest later"}).allowed)

    def test_signoff_cannot_clear_fail_or_blocked(self):
        for status in ("FAIL", "BLOCKED"):
            with self.subTest(status=status):
                d = self.decide({"C1": status}, signoff={"C1": "please"})
                self.assertFalse(d.allowed)

    def test_any_failed_test_blocks_release(self):
        d = self.decide({"C1": "PASS"}, any_failed=True)
        self.assertFalse(d.allowed)

    def test_a_suite_that_ran_nothing_blocks(self):
        d = gate.decide({"C1": gate.ClaimResult("PASS", [], [])}, {}, gate.read_qa(QA_OK), [],
                        ["sync"])
        self.assertFalse(d.allowed)
        self.assertEqual(d.reasons, ["suite sync ran no tests"])

    def test_missing_qa_blocks_even_when_every_claim_passes(self):
        self.assertFalse(self.decide({"C1": "PASS"}, qa=None).allowed)

    def test_a_missing_qa_record_as_the_only_reason_is_waiting(self):
        d = self.decide({"C1": "PASS", "C2": "PARTIAL"}, signoff={"C2": "rest later"}, qa=None)
        self.assertTrue(d.waiting)
        self.assertFalse(d.allowed)

    def test_an_allowed_release_is_not_waiting(self):
        self.assertFalse(self.decide({"C1": "PASS"}).waiting)

    def test_a_missing_qa_record_with_any_other_reason_is_not_waiting(self):
        for status in ("FAIL", "BLOCKED", "PARTIAL", "NOT_ASSESSED"):
            with self.subTest(status=status):
                self.assertFalse(self.decide({"C1": status}, qa=None).waiting)
        with self.subTest("a failed test"):
            self.assertFalse(self.decide({"C1": "PASS"}, qa=None, any_failed=True).waiting)
        with self.subTest("a suite that ran nothing"):
            d = gate.decide({"C1": gate.ClaimResult("PASS", [], [])}, {}, gate.read_qa(None), [],
                            ["sync"])
            self.assertFalse(d.waiting)

    def test_a_qa_record_that_does_not_let_the_release_through_is_not_waiting(self):
        for qa in ("- NOTE: no candidate\n", QA_OK + "- BLOCKING: an entry is lost\n", ""):
            with self.subTest(qa=qa):
                d = self.decide({"C1": "PASS"}, qa=qa)
                self.assertFalse(d.allowed)
                self.assertFalse(d.waiting)


class Main(unittest.TestCase):
    def setUp(self):
        self.ws = Workspace()

    def tearDown(self):
        self.ws.close()

    def all_claims_pass(self):
        return f"unit:ISOLATED={self.ws.suite('unit', ('C1 a', 'passed'), ('C2 b', 'passed'), ('C3 c', 'passed'))}"

    def test_allowed_release_exits_0_and_reports(self):
        self.ws.release_file("v0.1.0-qa.md", QA_OK)
        code, report = self.ws.run(self.all_claims_pass())
        self.assertEqual(code, 0)
        self.assertIn("v0.1.0", report)
        self.assertIn("abc1234", report)
        self.assertIn("| C3 | A medicine entry shows the dose that was entered | PASS | ISOLATED |", report)
        self.assertIn("Release allowed", report)

    def test_blocked_release_exits_1_and_says_why(self):
        unit = self.ws.suite("unit", ("C1 a", "passed"))
        code, report = self.ws.run(f"unit:ISOLATED={unit}")
        self.assertEqual(code, 1)
        self.assertIn("Release blocked", report)
        self.assertIn("NOT_ASSESSED", report)
        self.assertIn("QA", report)

    def test_only_the_qa_record_missing_exits_3_and_says_it_is_waiting(self):
        code, report = self.ws.run(self.all_claims_pass())
        self.assertEqual(code, 3)
        self.assertIn("Waiting for your check", report)
        self.assertIn("no QA record for this version", report)
        self.assertNotIn("Release allowed", report)
        self.assertNotIn("Release blocked", report)

    def test_a_failed_test_without_a_qa_record_exits_1(self):
        unit = self.ws.suite("unit", ("C1 a", "passed"), ("C2 b", "passed"), ("C3 c", "passed"),
                             ("unlabelled", "failed"))
        code, report = self.ws.run(f"unit:ISOLATED={unit}")
        self.assertEqual(code, 1)
        self.assertIn("Release blocked", report)

    def test_a_blocking_finding_exits_1(self):
        self.ws.release_file("v0.1.0-qa.md", QA_OK + "- BLOCKING: an entry is lost\n")
        code, report = self.ws.run(self.all_claims_pass())
        self.assertEqual(code, 1)
        self.assertIn("Release blocked", report)

    def test_report_names_failed_tests_and_suites_that_ran_nothing(self):
        self.ws.release_file("v0.1.0-qa.md", QA_OK)
        unit = self.ws.suite("unit", ("C1 a", "passed"), ("lint step", "failed"))
        code, report = self.ws.run(f"unit:ISOLATED={unit}",
                                   f"sync:DEPLOYED={self.ws.root / 'never-uploaded'}")
        self.assertEqual(code, 1)
        self.assertIn("test failed: unit: com.example.SomeTest.lint step", report)
        self.assertIn("suite sync ran no tests", report)

    def test_signoff_reason_appears_in_the_report(self):
        self.ws.release_file("v0.1.0-qa.md", QA_OK)
        self.ws.release_file("v0.1.0-signoff.md", "- C2: no other family exists yet\n- C3: not built\n")
        unit = self.ws.suite("unit", ("C1 a", "passed"))
        code, report = self.ws.run(f"unit:ISOLATED={unit}")
        self.assertEqual(code, 0)
        self.assertIn("no other family exists yet", report)

    def test_a_claim_the_plan_marks_partial_needs_signoff_even_when_tests_pass(self):
        self.ws.plan.write_text(PLAN.replace("| L2-NUM-03 | NOT_ASSESSED |",
                                             "| L2-NUM-03 | PARTIAL (ISOLATED): time zone not yet |"))
        self.ws.release_file("v0.1.0-qa.md", QA_OK)
        code, report = self.ws.run(self.all_claims_pass())
        self.assertEqual(code, 1)
        self.assertIn("C3 is PARTIAL and has no sign-off", report)

    def test_signoff_for_another_version_does_not_count(self):
        self.ws.release_file("v0.1.0-qa.md", QA_OK)
        self.ws.release_file("v0.0.9-signoff.md", "- C2: old\n- C3: old\n")
        unit = self.ws.suite("unit", ("C1 a", "passed"))
        code, _ = self.ws.run(f"unit:ISOLATED={unit}")
        self.assertEqual(code, 1)

    def test_bad_input_exits_2(self):
        unit = self.ws.suite("unit", ("C9 typo", "passed"))
        code, _ = self.ws.run(f"unit:ISOLATED={unit}")
        self.assertEqual(code, 2)

    def test_malformed_suite_argument_exits_2(self):
        code, _ = self.ws.run("unit-without-class")
        self.assertEqual(code, 2)

    def test_no_suites_exits_2(self):
        code, _ = self.ws.run()
        self.assertEqual(code, 2)

    def test_a_version_with_a_path_in_it_exits_2(self):
        code, _ = self.ws.run(self.all_claims_pass(), version="../v1")
        self.assertEqual(code, 2)


if __name__ == "__main__":
    unittest.main()
