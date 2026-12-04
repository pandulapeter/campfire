# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest
from datetime import datetime, timezone
from pathlib import Path

import release_outcome

NOW = datetime(2026, 12, 3, 20, 0, tzinfo=timezone.utc)


def needs(**changes):
    every = {name: {"result": "success", "outputs": {}} for name in [*release_outcome.STORES, *release_outcome.IMAGES]}
    every["ios"] = every["macos"] = {"result": "failure", "outputs": {"submitted": "true"}}
    every["prepare"] = {"result": "success", "outputs": {"screenshots": "true"}}
    return {**every, **{name.replace("_", "-"): need for name, need in changes.items()}}


class SummaryTest(unittest.TestCase):

    def test_an_apple_store_submitted_on_a_later_try_is_done(self):
        self.assertEqual([], release_outcome.summary(needs(), "url")[1])

    def test_a_store_that_was_skipped_is_not_done(self):
        text, missing = release_outcome.summary(needs(windows={"result": "skipped", "outputs": {}}), "url")
        self.assertEqual(["Microsoft Store"], missing)
        self.assertIn("| Microsoft Store | **not done** |", text)

    def test_a_release_without_screenshots_misses_none(self):
        skipped = {"result": "skipped", "outputs": {}}
        changed = needs(website_screenshots=skipped, readme_screenshots=skipped, prepare={"result": "success", "outputs": {"screenshots": "false"}})
        self.assertEqual([], release_outcome.summary(changed, "url")[1])


class ShouldRerunTest(unittest.TestCase):

    def should_rerun(self, *, closing="failure", attempt=2, created="2026-12-03T10:00:00Z", conclusion="failure", unacquired=True,
                     failed_step=None):
        jobs = [{"name": "Release finished", "conclusion": closing, "runner_name": "r", "steps": [{}]}]
        if unacquired:
            jobs.append({"name": "iOS / Build", "conclusion": "cancelled", "runner_name": "", "steps": []})
        if failed_step:
            steps = [{"name": "Set up job", "conclusion": "success"}, {"name": failed_step, "conclusion": "failure"}]
            jobs.append({"name": "Windows / Build and Submit", "conclusion": "failure", "runner_name": "r", "steps": steps})
        return release_outcome.should_rerun({"conclusion": conclusion, "created_at": created, "run_attempt": attempt}, jobs, NOW)

    def test_a_release_short_of_runners_is_run_again_for_a_day(self):
        self.assertTrue(self.should_rerun())
        self.assertFalse(self.should_rerun(created="2026-12-02T10:00:00Z"))

    def test_any_other_failure_is_run_again_once(self):
        self.assertTrue(self.should_rerun(unacquired=False, attempt=1))
        self.assertFalse(self.should_rerun(unacquired=False))

    def test_a_release_waiting_for_a_store_is_run_again_for_a_day(self):
        waiting = {"unacquired": False, "attempt": 3, "failed_step": release_outcome.WAITING_STEP}
        self.assertTrue(self.should_rerun(**waiting))
        self.assertFalse(self.should_rerun(**waiting, created="2026-12-02T10:00:00Z"))
        self.assertFalse(self.should_rerun(**{**waiting, "failed_step": "Submit for review"}))

    def test_the_waiting_step_is_named_as_the_workflows_name_it(self):
        for workflow in ["submit-app-store.yml", "publish-windows.yml"]:
            text = (Path(__file__).parents[1] / "workflows" / workflow).read_text(encoding="utf-8")
            self.assertIn(f"- name: {release_outcome.WAITING_STEP}\n", text)

    def test_a_finished_or_cancelled_release_is_left_alone(self):
        self.assertFalse(self.should_rerun(closing="success"))
        self.assertFalse(self.should_rerun(conclusion="cancelled"))

    def test_a_release_still_running_is_waited_for_within_the_day(self):
        run = {"status": "in_progress", "conclusion": None, "created_at": "2026-12-03T10:00:00Z", "run_attempt": 2}
        self.assertEqual("wait", release_outcome.next_step(run, [], NOW))
        self.assertEqual("finished", release_outcome.next_step({**run, "created_at": "2026-12-02T10:00:00Z"}, [], NOW))


if __name__ == "__main__":
    unittest.main()
