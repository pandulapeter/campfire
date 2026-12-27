# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import json
import re
import unittest
from datetime import datetime, timezone
from pathlib import Path

import release_outcome
from job_verdict import WAITING_STEP
from release_description import ReleaseDescriptionError

NOW = datetime(2026, 12, 3, 20, 0, tzinfo=timezone.utc)
WORKFLOWS = Path(__file__).parents[1] / "workflows"
TESTS = "jobs:\n  test:\n    name: Run the tests\n  test-macos:\n    name: Run the unit and UI tests on macOS\n"
PLAN = {"screenshots": "false", "update_priority": "2", "play_store_submit": "true", "app_store_submit": "false",
        "mac_app_store_submit": "true", "play_store_listings": "true", "app_store_listings": "true",
        "mac_app_store_listings": "false", "microsoft_store_listings": "true", "fresh": "false", "push_run": "", "push_attempt": ""}


def job(name, conclusion="success", runner_name="GitHub Actions 1", steps=({"name": "Set up job"},), status="completed"):
    return {"name": name, "status": status, "conclusion": conclusion, "runner_name": runner_name, "steps": list(steps)}


def unacquired(name):
    return job(name, "cancelled", runner_name="", steps=())


def skipped(name):
    return job(name, "skipped", runner_name=None, steps=())


def store_jobs(prefix=""):
    return [job(f"{prefix}Android / Build and Publish"), job(f"{prefix}Web / Build and Publish"), job(f"{prefix}Linux / Linux (amd64)"),
            job(f"{prefix}Linux / Linux (arm64)"), job(f"{prefix}Windows / Build and Submit"),
            job(f"{prefix}iOS / Build and Upload the iOS App"), job(f"{prefix}iOS / Submit / Submit to the App Store"),
            job(f"{prefix}macOS / Build and Upload the Mac App"), job(f"{prefix}macOS / Submit / Submit to the App Store")]


def replace(jobs, name, *replacements):
    return [entry for entry in jobs if entry["name"] != name] + list(replacements)


class Repo:
    """The API as next_step asks it, with one release run (id 1) and whatever was dispatched since."""

    def __init__(self, release_jobs, *, conclusion="failure", status="completed", created="2026-12-03T10:00:00Z", plan=PLAN,
                 artifacts=(), dispatched=(), description=""):
        self.run = {"id": 1, "run_attempt": 1, "status": status, "conclusion": conclusion, "created_at": created,
                    "head_branch": "6.1.0", "head_sha": "abc"}
        self.release_jobs, self.plan_, self.artifacts_ = release_jobs, plan, {1: set(artifacts)}
        self.description_ = description
        self.runs = {}  # workflow: [run]
        self.run_jobs = {1: release_jobs}
        for index, (workflow, run_jobs, extra) in enumerate(dispatched, start=2):
            run = {"id": index, "run_attempt": 1, "status": "completed", "created_at": f"2026-12-03T1{index}:00:00Z",
                   "display_title": "", "head_sha": "main", **extra}
            self.runs.setdefault(workflow, []).append(run)
            self.run_jobs[index] = run_jobs
            self.artifacts_[index] = set(extra.get("artifacts", ()))

    def description(self, tag):
        return self.description_

    def latest_release(self):
        return self.run

    def jobs(self, run_id, attempt):
        return self.run_jobs[run_id]

    def artifacts(self, run_id):
        return self.artifacts_.get(run_id, set())

    def plan(self, run_id):
        return self.plan_

    def dispatched(self, workflow, since, title=None, head_sha=None):
        return [run for run in self.runs.get(workflow, [])
                if (title is None or run["display_title"] == title) and (head_sha is None or run["head_sha"] == head_sha)]

    def workflow_text(self, ref):
        return TESTS


def passed_tests(prefix="Tests / "):
    return [job(f"{prefix}Run the tests"), job(f"{prefix}Run the unit and UI tests on macOS")]


def workflows(actions):
    return [action["workflow"] for action in actions]


class SummaryTest(unittest.TestCase):

    def test_a_store_whose_build_passed_on_a_later_try_is_done(self):
        jobs = replace(store_jobs(), "iOS / Build and Upload the iOS App", unacquired("iOS / Build and Upload the iOS App"),
                       job("iOS / Ask whether the build got a runner / Ask, and wait before another try"),
                       job("iOS / Build and Upload the iOS App, again"))
        self.assertEqual([], release_outcome.summary(jobs, False, "url")[1])

    def test_a_store_that_was_skipped_is_not_done(self):
        text, missing, _ = release_outcome.summary(replace(store_jobs(), "Windows / Build and Submit", skipped("Windows")), False, "url")
        self.assertEqual(["Microsoft Store"], missing)
        self.assertIn("| Microsoft Store | **not done** |", text)

    def test_the_website_images_count_only_where_asked_for(self):
        self.assertEqual([], release_outcome.summary(store_jobs(), False, "url")[1])
        self.assertEqual(["Website and README images"], release_outcome.summary(store_jobs(), True, "url")[1])

    def test_a_store_the_api_has_running_is_asked_about_again(self):
        jobs = replace(store_jobs(), "Web / Build and Publish", job("Web / Build and Publish", None, status="in_progress"))
        self.assertTrue(release_outcome.summary(jobs, False, "url")[2])


class NextStepTest(unittest.TestCase):

    def next_step(self, repo):
        return release_outcome.next_step(repo, NOW)

    def test_a_finished_cancelled_or_old_release_is_left_alone(self):
        jobs = passed_tests() + store_jobs()
        self.assertEqual(("finished", []), self.next_step(Repo(jobs, conclusion="success")))
        self.assertEqual(("finished", []), self.next_step(Repo([], conclusion="cancelled")))
        self.assertEqual(("finished", []), self.next_step(Repo([], created="2026-12-02T10:00:00Z")))

    def test_a_release_still_running_is_waited_for(self):
        self.assertEqual(("wait", []), self.next_step(Repo([], status="in_progress", conclusion=None)))

    def test_a_release_that_stopped_before_its_tests_is_left_alone(self):
        self.assertEqual(("finished", []), self.next_step(Repo([], plan=None)))

    def test_a_real_test_failure_releases_nothing(self):
        jobs = [job("Tests / Run the tests", "failure"), job("Tests / Run the unit and UI tests on macOS")]
        self.assertEqual(("finished", []), self.next_step(Repo(jobs)))

    def test_only_the_tests_without_a_runner_are_dispatched_from_the_tag(self):
        jobs = [job("Tests / Run the tests"), unacquired("Tests / Run the unit and UI tests on macOS"),
                unacquired("Tests / Run the unit and UI tests on macOS, again"), unacquired("Tests / Run the unit and UI tests on macOS, a third time")]
        step, actions = self.next_step(Repo(jobs))
        self.assertEqual("wait", step)
        self.assertEqual([{"workflow": "tests.yml", "ref": "6.1.0",
                           "inputs": {"fresh": "false", "only": '["Run the unit and UI tests on macOS"]'}}], actions)

    def test_the_push_run_and_dispatched_tests_count_with_the_release(self):
        plan = {**PLAN, "push_run": "9", "push_attempt": "1"}
        repo = Repo([unacquired("Tests / Run the unit and UI tests on macOS"), *store_jobs()], plan=plan,
                    dispatched=[("tests.yml", [skipped("Run the tests"), job("Run the unit and UI tests on macOS")], {"head_sha": "abc"})])
        repo.run_jobs["9"] = [job("Run the tests"), unacquired("Run the unit and UI tests on macOS")]
        self.assertEqual(("finished", []), self.next_step(repo))

    def test_the_missing_stores_are_dispatched_from_main_with_the_releases_switches(self):
        jobs = passed_tests() + [entry for entry in store_jobs() if not entry["name"].startswith(("Android", "iOS"))] + [skipped("Android"), skipped("iOS")]
        step, actions = self.next_step(Repo(jobs))
        self.assertEqual("wait", step)
        self.assertEqual({"publish-android.yml": {"release_tag": "6.1.0", "update_priority": "2", "submit": "true", "listings": "true", "screenshots_run": ""},
                          "publish-ios.yml": {"release_tag": "6.1.0", "submit": "false", "listings": "true", "upload": "true", "screenshots_run": ""}},
                         {action["workflow"]: action["inputs"] for action in actions})
        self.assertEqual({MAIN_REF}, {action["ref"] for action in actions})

    def test_a_submission_the_description_switches_off_later_is_held_back_and_none_is_switched_on(self):
        jobs = passed_tests() + [entry for entry in store_jobs() if not entry["name"].startswith(("Android", "iOS", "macOS"))]
        description = "<!-- mac-app-store submit: false -->\n<!-- app-store submit: true -->"
        description += "\n<!-- play-store submit: true -->\n<!-- play-store submit: false -->"
        _, actions = self.next_step(Repo(jobs, description=description))
        submits = {action["workflow"]: action["inputs"].get("submit") for action in actions}
        self.assertEqual("false", submits["publish-macos.yml"])
        self.assertEqual("false", submits["publish-ios.yml"])
        self.assertEqual("false", submits["publish-android.yml"])

    def test_a_switch_mistyped_into_the_description_later_dispatches_nothing(self):
        jobs = passed_tests() + [entry for entry in store_jobs() if not entry["name"].startswith("iOS")]
        for comment in ["<!-- app-store submit: flase -->", "<!-- appstore submit: false -->", "<!-- app-store submit : false -->"]:
            with self.assertRaises(ReleaseDescriptionError):
                self.next_step(Repo(jobs, description=comment))

    def test_an_app_store_build_already_uploaded_is_not_built_again(self):
        steps = [{"name": "Set up job", "conclusion": "success"}, {"name": WAITING_STEP, "conclusion": "failure"}]
        jobs = replace(passed_tests() + store_jobs(), "iOS / Submit / Submit to the App Store",
                       job("iOS / Submit / Submit to the App Store", "failure", steps=steps))
        _, actions = self.next_step(Repo(jobs))
        self.assertEqual("false", actions[0]["inputs"]["upload"])

    def test_a_store_still_busy_with_another_version_is_tried_for_a_day(self):
        steps = [{"name": "Set up job", "conclusion": "success"}, {"name": WAITING_STEP, "conclusion": "failure"}]
        waiting = [job("Build and Submit", "failure", steps=steps)]
        jobs = replace(passed_tests() + store_jobs(), "Windows / Build and Submit", job("Windows / Build and Submit", "failure", steps=steps))
        dispatched = [("publish-windows.yml", waiting, {"display_title": "Publish Windows 6.1.0"})] * 3
        self.assertEqual(["publish-windows.yml"], workflows(self.next_step(Repo(jobs, dispatched=dispatched))[1]))

    def test_any_other_failure_is_tried_once_more(self):
        jobs = replace(passed_tests() + store_jobs(), "Android / Build and Publish", job("Android / Build and Publish", "failure"))
        self.assertEqual(["publish-android.yml"], workflows(self.next_step(Repo(jobs))[1]))
        failed = [("publish-android.yml", [job("Build and Publish", "failure")], {"display_title": "Publish Android 6.1.0"})]
        self.assertEqual(("finished", []), self.next_step(Repo(jobs, dispatched=failed)))

    def test_a_store_dispatched_and_running_is_waited_for(self):
        jobs = replace(passed_tests() + store_jobs(), "Android / Build and Publish", job("Android / Build and Publish", "failure"))
        running = [("publish-android.yml", [job("Build and Publish", None, status="in_progress")], {"display_title": "Publish Android 6.1.0"})]
        self.assertEqual(("wait", []), self.next_step(Repo(jobs, dispatched=running)))

    def test_a_store_done_by_a_dispatched_run_is_done(self):
        jobs = replace(passed_tests() + store_jobs(), "Android / Build and Publish", job("Android / Build and Publish", "failure"))
        done = [("publish-android.yml", [job("Build and Publish")], {"display_title": "Publish Android 6.1.0"}),
                ("publish-android.yml", [job("Build and Publish")], {"display_title": "Publish Android 6.0.0"})]
        self.assertEqual(("finished", []), self.next_step(Repo(jobs, dispatched=done)))

    def test_missing_images_are_rendered_again_before_any_store_that_shows_them(self):
        plan = {**PLAN, "screenshots": "true"}
        jobs = passed_tests() + replace(store_jobs(), "Android / Build and Publish", skipped("Android"))
        self.assertEqual((["screenshots.yml"]), workflows(self.next_step(Repo(jobs, plan=plan))[1]))
        render = [("screenshots.yml", [], {"display_title": "Screenshots of 6.1.0", "status": "in_progress"})]
        self.assertEqual(("wait", []), self.next_step(Repo(jobs, plan=plan, dispatched=render)))

    def test_the_web_and_linux_wait_for_no_render(self):
        plan = {**PLAN, "screenshots": "true"}
        jobs = passed_tests() + [skipped("Android"), skipped("Web"), skipped("Linux")]
        self.assertEqual(["screenshots.yml", "publish-web.yml", "publish-linux.yml"], workflows(self.next_step(Repo(jobs, plan=plan))[1]))
        failed = [("screenshots.yml", [], {"display_title": "Screenshots of 6.1.0"})] * 2
        self.assertEqual(["publish-web.yml", "publish-linux.yml"], workflows(self.next_step(Repo(jobs, plan=plan, dispatched=failed))[1]))

    def test_a_dispatched_run_not_yet_ended_is_never_dispatched_again(self):
        jobs = replace(passed_tests() + store_jobs(), "iOS / Build and Upload the iOS App", unacquired("iOS / Build and Upload the iOS App"))
        queued = [("publish-ios.yml", [], {"display_title": "Publish iOS 6.1.0", "status": "queued"})]
        self.assertEqual(("wait", []), self.next_step(Repo(jobs, dispatched=queued)))
        tests = [job("Tests / Run the tests"), unacquired("Tests / Run the unit and UI tests on macOS")]
        queued = [("tests.yml", [], {"head_sha": "abc", "status": "queued"})]
        self.assertEqual(("wait", []), self.next_step(Repo(tests, dispatched=queued)))

    def test_the_stores_take_the_images_of_the_run_that_made_them(self):
        plan = {**PLAN, "screenshots": "true"}
        jobs = passed_tests() + [entry for entry in store_jobs() if not entry["name"].startswith("Windows")]
        render = [("screenshots.yml", [], {"display_title": "Screenshots of 6.1.0", "artifacts": ["screenshots", "screenshots-apple", "screenshots-website"]})]
        _, actions = self.next_step(Repo(jobs, plan=plan, dispatched=render))
        self.assertEqual({"publish-windows.yml": "2", "website-images.yml": "2"}, {action["workflow"]: action["inputs"]["screenshots_run"] for action in actions})

    def test_a_failed_website_frame_is_rendered_again_twice_at_most(self):
        plan = {**PLAN, "screenshots": "true"}
        jobs = passed_tests() + store_jobs()
        repo = Repo(jobs, plan=plan, artifacts=["screenshots", "screenshots-apple"])
        self.assertEqual(["screenshots.yml"], workflows(self.next_step(repo)[1]))
        failed = [("screenshots.yml", [], {"display_title": "Screenshots of 6.1.0"})] * 2
        self.assertEqual(("finished", []), self.next_step(Repo(jobs, plan=plan, artifacts=["screenshots", "screenshots-apple"], dispatched=failed)))

    def test_every_dispatched_input_is_one_its_workflow_takes(self):
        plan = {**PLAN, "screenshots": "true"}
        _, actions = self.next_step(Repo(passed_tests(), plan=plan, artifacts=["screenshots", "screenshots-apple", "screenshots-website"]))
        self.assertEqual(7, len(actions))
        for action in actions:
            text = (WORKFLOWS / action["workflow"]).read_text(encoding="utf-8")
            dispatch_inputs = re.search(r"\n  workflow_dispatch:\n    inputs:\n(.*?)\n\S", text, re.S).group(1)
            for name in action["inputs"]:
                self.assertRegex(dispatch_inputs, rf"\n      {name}:\n|^      {name}:\n", f"{action['workflow']} {name}")

    def test_every_store_names_its_runs_as_found(self):
        for store in [*release_outcome.STORES, release_outcome.WEBSITE]:
            text = (WORKFLOWS / store.workflow).read_text(encoding="utf-8")
            self.assertIn(f"run-name: {store.title} ${{{{ inputs.release_tag }}}}\n", text)
            self.assertIn(f"    name: {store.caller}\n    needs:", (WORKFLOWS / "publish-all.yml").read_text(encoding="utf-8"))


MAIN_REF = release_outcome.MAIN

if __name__ == "__main__":
    unittest.main()
