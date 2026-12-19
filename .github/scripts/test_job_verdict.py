# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import json
import os
import re
import tempfile
import unittest
import unittest.mock
from pathlib import Path

import job_verdict
from job_verdict import FAILED, MISSING, PASSED, RUNNING, SKIPPED, UNACQUIRED, WAITING, expected_tests, tests_verdict, units

WORKFLOWS = Path(__file__).parents[1] / "workflows"
EXPECTED = ["Run the tests", "Run the iOS tests, part 1", "Run the iOS tests, part 2", "Run the unit and UI tests on macOS"]


def job(name, conclusion="success", runner_name="GitHub Actions 1000004398", steps=({"name": "Set up job"},), status="completed"):
    return {"name": name, "status": status, "conclusion": conclusion, "runner_name": runner_name, "steps": list(steps)}


def unacquired(name):
    return job(name, "cancelled", runner_name="", steps=())


def skipped(name):
    return job(name, "skipped", runner_name=None, steps=())


def ios_leg(prefix, part, *tries):
    """A leg of the iOS tests with its tries' conclusions, its askers between them as a release lists them."""
    leg = f"{prefix}Run the iOS tests, part {part}"
    names = ["Compile the iOS app and run its tests", "Compile the iOS app and run its tests, again",
             "Compile the iOS app and run its tests, a third time"]
    jobs = []
    for index, name in enumerate(names):
        conclusion = tries[index] if index < len(tries) else "skipped"
        jobs.append({"unacquired": unacquired, "skipped": skipped}.get(conclusion, lambda n: job(n, conclusion))(f"{leg} / {name} ({part}/3)"))
        if index < 2:
            asker = "Ask whether the first try got a runner" if index == 0 else "Ask whether the second try got a runner"
            jobs.append(job(f"{leg} / {asker} / Ask, and wait before another try") if conclusion == "unacquired" else skipped(f"{leg} / {asker}"))
    return jobs


class UnitsTest(unittest.TestCase):

    def test_the_6_1_0_leg_that_passed_on_its_third_try_passed(self):
        # Cancelled for want of a runner, its second try cancelled too, its third through: what 6.1.0's leg 1/3 did.
        jobs = ios_leg("Tests / ", 1, "unacquired", "unacquired", "success")
        self.assertEqual({"Run the iOS tests, part 1": PASSED}, units(jobs, "Tests / "))

    def test_a_job_that_ran_and_failed_failed(self):
        # 6.0.0's first attempt: the iOS test job ran and failed, so no try came after it.
        self.assertEqual({"Run the iOS tests, part 2": FAILED}, units(ios_leg("Tests / ", 2, "failure"), "Tests / "))

    def test_a_leg_whose_every_try_got_no_runner_is_unacquired(self):
        self.assertEqual(UNACQUIRED, units(ios_leg("", 1, "unacquired", "unacquired", "unacquired"))["Run the iOS tests, part 1"])

    def test_a_retried_job_of_the_workflow_itself_is_its_first_tries_unit(self):
        jobs = [unacquired("Run the unit and UI tests on macOS"), job("Ask whether the first try got a runner / Ask, and wait before another try"),
                job("Run the unit and UI tests on macOS, again"), skipped("Ask whether the second try got a runner"),
                skipped("Run the unit and UI tests on macOS, a third time")]
        self.assertEqual({"Run the unit and UI tests on macOS": PASSED}, units(jobs))

    def test_jobs_outside_the_prefix_are_no_units(self):
        jobs = [job("Check the version and read the release notes"), job("Tests / Run the tests"), skipped("Tests")]
        self.assertEqual({"Run the tests": PASSED}, units(jobs, "Tests / "))

    def test_a_job_still_queued_is_running(self):
        self.assertEqual(RUNNING, units([job("Run the tests", None, status="queued")])["Run the tests"])

    def test_every_job_skipped_is_skipped(self):
        self.assertEqual(SKIPPED, units([skipped("Start the iOS release build")])["Start the iOS release build"])

    def test_a_store_busy_with_another_version_is_waiting(self):
        steps = [{"name": "Set up job", "conclusion": "success"}, {"name": job_verdict.WAITING_STEP, "conclusion": "failure"}]
        jobs = [job("iOS / Submit / Submit to the App Store", "failure", steps=steps)]
        self.assertEqual({"Submit": WAITING}, units(jobs, "iOS / "))

    def test_the_waiting_step_is_named_as_the_workflows_name_it(self):
        for workflow in ["submit-app-store.yml", "publish-windows.yml"]:
            self.assertIn(f"- name: {job_verdict.WAITING_STEP}\n", (WORKFLOWS / workflow).read_text(encoding="utf-8"))


class OutcomeTest(unittest.TestCase):

    def test_a_store_is_done_once_every_unit_passed_or_was_skipped(self):
        self.assertEqual(PASSED, job_verdict.outcome({"Build": PASSED, "Submit": SKIPPED}))

    def test_the_worst_unit_decides(self):
        self.assertEqual(UNACQUIRED, job_verdict.outcome({"Build": UNACQUIRED, "Submit": SKIPPED}))
        self.assertEqual(FAILED, job_verdict.outcome({"Build": PASSED, "Submit": FAILED}))

    def test_a_store_that_never_ran_has_no_outcome(self):
        self.assertIsNone(job_verdict.outcome({}))
        self.assertIsNone(job_verdict.outcome({"Build": SKIPPED}))


class TestsVerdictTest(unittest.TestCase):

    def test_the_6_1_0_release_passes_once_the_third_try_passed(self):
        push = units([job("Run the tests"), *ios_leg("", 2, "success"), job("Run the unit and UI tests on macOS")])
        release = units([skipped("Tests / Run the tests"), *ios_leg("Tests / ", 1, "unacquired", "unacquired", "success")], "Tests / ")
        self.assertEqual(PASSED, tests_verdict(EXPECTED, [push, release])[0])

    def test_a_real_failure_anywhere_fails_every_store(self):
        release = units([job("Run the tests"), *ios_leg("", 1, "success"), *ios_leg("", 2, "failure"), job("Run the unit and UI tests on macOS")])
        verdict, judged = tests_verdict(EXPECTED, [release])
        self.assertEqual(FAILED, verdict)
        self.assertEqual(FAILED, judged["Run the iOS tests, part 2"])

    def test_a_failure_outranks_a_job_without_a_runner(self):
        release = units([job("Run the tests", "failure"), *ios_leg("", 1, "unacquired", "unacquired", "unacquired")])
        self.assertEqual(FAILED, tests_verdict(EXPECTED, [release])[0])

    def test_a_job_without_a_runner_is_no_failure(self):
        release = units([job("Run the tests"), *ios_leg("", 1, "unacquired", "unacquired", "unacquired"), *ios_leg("", 2, "success"),
                         job("Run the unit and UI tests on macOS")])
        verdict, judged = tests_verdict(EXPECTED, [release])
        self.assertEqual(UNACQUIRED, verdict)
        self.assertEqual([UNACQUIRED], [state for state in judged.values() if state != PASSED])

    def test_the_newest_run_that_tried_a_unit_judges_it(self):
        push = units([job("Run the tests", "failure"), job("Run the unit and UI tests on macOS")])
        release = units([job("Tests / Run the tests"), skipped("Tests / Run the unit and UI tests on macOS")], "Tests / ")
        self.assertEqual(PASSED, tests_verdict(["Run the tests", "Run the unit and UI tests on macOS"], [push, release])[0])

    def test_a_unit_no_run_tried_is_missing(self):
        verdict, judged = tests_verdict(["Run the tests", "Run the unit and UI tests on macOS"], [units([job("Run the tests")])])
        self.assertEqual((UNACQUIRED, MISSING), (verdict, judged["Run the unit and UI tests on macOS"]))

    def test_a_unit_every_run_skipped_passed(self):
        verdict, _ = tests_verdict(["Start the iOS release build"], [units([skipped("Start the iOS release build")])])
        self.assertEqual(PASSED, verdict)

    def test_a_unit_a_cancelled_run_skipped_is_missing(self):
        # Cancelled while its first macOS jobs were held back: GitHub lists a job that calls a workflow as skipped (run
        # 50512669751's askers), a plain one as cancelled without a runner.
        jobs = [job("Run the tests"), skipped("Run the iOS tests, part 1"), skipped("Run the iOS tests, part 2"),
                unacquired("Run the unit and UI tests on macOS")]
        verdict, judged = tests_verdict(EXPECTED, [units(jobs, cancelled=True)])
        self.assertEqual(UNACQUIRED, verdict)
        self.assertEqual([PASSED, MISSING, MISSING, UNACQUIRED], [judged[unit] for unit in EXPECTED])

    def test_a_unit_a_cancelled_run_skipped_is_judged_by_the_run_that_tried_it(self):
        push = units([job("Run the tests"), skipped("Run the iOS tests, part 1")], cancelled=True)
        release = units([skipped("Tests / Run the tests"), *ios_leg("Tests / ", 1, "success")], "Tests / ")
        self.assertEqual(PASSED, tests_verdict(["Run the tests", "Run the iOS tests, part 1"], [push, release])[0])
        # Skipped by the release's own condition (part 3 outside a run from scratch), it passed.
        release = units([skipped("Tests / Run the iOS tests, part 3")], "Tests / ")
        push = units([skipped("Run the iOS tests, part 3")], cancelled=True)
        self.assertEqual(PASSED, tests_verdict(["Run the iOS tests, part 3"], [push, release])[0])

    def test_nothing_run_passes_nothing(self):
        self.assertEqual(UNACQUIRED, tests_verdict(EXPECTED, [])[0])

    def test_a_job_still_running_is_waited_for(self):
        release = units([job("Run the tests", None, status="in_progress"), *ios_leg("", 1, "unacquired")])
        self.assertEqual(RUNNING, tests_verdict(EXPECTED, [release])[0])


class ExpectedTestsTest(unittest.TestCase):

    def test_later_tries_askers_and_the_verdict_are_no_units(self):
        text = ("jobs:\n  test-macos:\n    name: Run the unit and UI tests on macOS\n  test-macos-unacquired:\n    name: Ask\n"
                "  test-macos-again:\n    name: Run the unit and UI tests on macOS, again\n  verdict:\n    name: Every test passed\n")
        self.assertEqual(["Run the unit and UI tests on macOS"], expected_tests(text))

    def test_every_unit_of_tests_yml_is_named_plainly_and_selectable(self):
        text = (WORKFLOWS / "tests.yml").read_text(encoding="utf-8")
        expected = expected_tests(text)
        self.assertIn("Run the tests", expected)
        self.assertIn("Run the iOS tests, part 3", expected)
        for name in expected:
            self.assertNotIn("${{", name)
            self.assertFalse(name.startswith("Ask "), name)
            # A release runs only the units its push run did not pass, each job choosing itself by its name.
            self.assertIn(f"contains(fromJSON(inputs.only), '{name}')", text, name)


class MainTest(unittest.TestCase):

    def run_main(self, *sources, settled=False, cancelled=()):
        arguments = ["tests", "--workflow", str(WORKFLOWS / "tests.yml")]
        for index, (jobs, prefix) in enumerate(sources):
            with tempfile.NamedTemporaryFile("w", suffix=".jsonl", delete=False, encoding="utf-8") as file:
                file.writelines(json.dumps(entry) + "\n" for entry in jobs)
            self.addCleanup(os.remove, file.name)
            arguments += ["--jobs", f"{file.name}={prefix}"]
            if index in cancelled:
                arguments += ["--cancelled", file.name]
        output = io.StringIO()
        with contextlib.redirect_stdout(output), contextlib.redirect_stderr(io.StringIO()), unittest.mock.patch.dict(os.environ, {"GITHUB_STEP_SUMMARY": ""}):
            status = job_verdict.main([*arguments, *(["--settled"] if settled else [])])
        return status, output.getvalue().strip().splitlines()

    def test_prints_the_verdict_and_what_to_test_again(self):
        status, lines = self.run_main(([job("Tests / Run the tests", "failure")], "Tests / "))
        self.assertEqual(0, status)
        self.assertEqual("verdict=failed", lines[0])
        self.assertIn('"Run the tests"', lines[1])

    def test_a_cancelled_run_named_so_leaves_what_it_skipped_to_test_again(self):
        jobs = [job("Run the tests"), skipped("Run the iOS tests, part 1")]
        _, lines = self.run_main((jobs, ""), cancelled={0})
        self.assertIn('"Run the iOS tests, part 1"', lines[1])
        _, lines = self.run_main((jobs, ""))
        self.assertNotIn('"Run the iOS tests, part 1"', lines[1])

    def test_asks_again_while_the_api_has_a_job_running(self):
        status, lines = self.run_main(([job("Run the tests", None, status="in_progress")], ""), settled=True)
        self.assertEqual((job_verdict.NOT_SETTLED, []), (status, lines))



class IsolationTest(unittest.TestCase):

    def test_no_script_that_imports_another_runs_isolated(self):
        """python3 -I leaves the script's folder off sys.path, so a script importing its siblings fails to start."""
        scripts = WORKFLOWS.parent / "scripts"
        siblings = {path.stem for path in scripts.glob("*.py")}
        for path in [*WORKFLOWS.glob("*.yml"), *scripts.glob("*.sh")]:
            for script in re.findall(r"python3 -I \S*?\.github/scripts/([a-z_]+)\.py", path.read_text(encoding="utf-8")):
                text = (scripts / f"{script}.py").read_text(encoding="utf-8")
                imported = set(re.findall(r"^(?:from|import) ([a-z_]+)", text, re.MULTILINE)) & siblings
                self.assertEqual(set(), imported, f"{path.name} runs {script}.py with -I")


if __name__ == "__main__":
    unittest.main()
