# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import live_versions
import play_store_release


def app_store_versions(*listed):
    return [{"attributes": {"versionString": version, "appStoreState": state}} for version, state in listed]


def play_track(*releases):
    return {"releases": [{"name": name, "status": status} for name, status in releases]}


def play_summaries(*releases):
    return {"releases": [{"releaseName": name, "releaseLifecycleState": f"RELEASE_LIFECYCLE_STATE_{state}"} for name, state in releases]}


class LiveVersionsTest(unittest.TestCase):

    def test_the_app_store_version_on_sale_is_live_not_one_waiting_for_review_or_release(self):
        versions = app_store_versions(("5.8.2", "WAITING_FOR_REVIEW"), ("5.8.1", "READY_FOR_SALE"),
                                      ("5.8.0", "REPLACED_WITH_NEW_VERSION"), ("5.9.0", "PENDING_DEVELOPER_RELEASE"))
        self.assertEqual("5.8.1", live_versions.app_store_live_version(versions))
        self.assertIsNone(live_versions.app_store_live_version(app_store_versions(("1.0.0", "PREPARE_FOR_SUBMISSION"))))

    def test_play_counts_a_staged_rollout_only_once_it_is_completed(self):
        track = play_track(("5.8.2 (68)", "inProgress"), ("5.8.1 (67)", "completed"))
        summaries = play_summaries(("5.8.2 (68)", "PUBLISHED"), ("5.8.1 (67)", "PUBLISHED"))
        self.assertEqual({"android": "5.8.1"}, live_versions.play_live_versions(track, summaries))

    def test_a_completed_play_release_is_not_live_before_its_review_is_over(self):
        track = play_track(("5.8.2 (68)", "completed"))
        for state in ("NOT_SENT_FOR_REVIEW", "IN_REVIEW", "QUEUED", "APPROVED_NOT_PUBLISHED", "NOT_APPROVED"):
            with self.subTest(state):
                summaries = play_summaries(("5.8.2 (68)", state), ("5.8.1 (67)", "PUBLISHED"))
                self.assertEqual({}, live_versions.play_live_versions(track, summaries))
        self.assertEqual({"android": "5.8.2"}, live_versions.play_live_versions(track, play_summaries(("5.8.2 (68)", "PUBLISHED"))))

    def test_a_play_track_without_a_completed_release_has_no_live_version(self):
        self.assertEqual({"android": None}, live_versions.play_live_versions(play_track(("1.0.0 (1)", "draft")), {}))
        self.assertEqual({"android": None}, live_versions.play_live_versions({}, {}))

    def test_play_reads_the_version_from_a_release_named_in_the_console(self):
        track, summaries = play_track(("67 (5.8.1)", "completed")), play_summaries(("67 (5.8.1)", "PUBLISHED"))
        self.assertEqual({"android": "5.8.1"}, live_versions.play_live_versions(track, summaries))

    def test_a_release_play_reviews_keeps_the_entry_and_the_run_green(self):
        def answer(method, path, body=None):
            if path.endswith("/edits"):
                return {"id": "1"}
            if path.endswith("/edits/1/tracks/production"):
                return play_track(("5.8.2 (68)", "completed"))
            if path.endswith("/package/tracks/production/releases"):
                return play_summaries(("5.8.2 (68)", "IN_REVIEW"), ("5.8.1 (67)", "PUBLISHED"))
            self.assertEqual("DELETE", method)

        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(live_versions, "ask_app_store", return_value={"ios": "5.8.2", "macos": "5.8.2"}), \
                mock.patch.object(play_store_release, "request", side_effect=answer), \
                mock.patch.object(live_versions, "is_publishing_to_play", return_value=False), \
                mock.patch.object(live_versions, "ask_microsoft_store", return_value="5.8.2"), \
                mock.patch.object(live_versions, "ask_github", return_value={"linux": "5.8.2", "web": "5.8.2"}), \
                mock.patch("builtins.print"):
            versions, answers = Path(folder) / "versions.json", Path(folder) / "answers.json"
            versions.write_text(json.dumps({"android": {"version": "5.8.1"}}))
            status = live_versions.main(["ask", str(answers), str(versions), "bundle", "package", "identity", "owner/repository"])
            self.assertEqual(0, status)
            live_versions.write_if_changed(folder, json.loads(answers.read_text()))
            self.assertEqual("5.8.1", json.loads(versions.read_text())["android"]["version"])

    def test_a_windows_package_version_is_written_as_the_version_name(self):
        submission = {"applicationPackages": [
            {"version": "5.8.0.0", "fileStatus": "PendingDelete"}, {"version": "5.8.1.0", "fileStatus": "Uploaded"},
        ]}
        self.assertEqual("5.8.1", live_versions.windows_live_version(submission))
        self.assertEqual("5.10.0", live_versions.version_name("5.10.0.0"))
        self.assertIsNone(live_versions.windows_live_version({"applicationPackages": []}))

    def test_the_linux_version_is_the_latest_release_tag(self):
        self.assertEqual("5.8.1", live_versions.linux_live_version({"tag_name": "5.8.1"}))
        self.assertEqual("5.8.1", live_versions.linux_live_version({"tag_name": "v5.8.1"}))
        self.assertIsNone(live_versions.linux_live_version({"tag_name": "nightly"}))

    def test_linux_waits_for_the_release_to_carry_its_packages(self):
        release = {"tag_name": "5.8.2", "assets": [{"name": "campfire-5.8.2-linux-amd64.deb"}]}
        self.assertEqual({"web": "5.8.2"}, live_versions.github_live_versions(release))
        release["assets"].append({"name": "campfire-5.8.2-linux-arm64.deb"})
        self.assertEqual({"linux": "5.8.2", "web": "5.8.2"}, live_versions.github_live_versions(release))

    def test_a_release_still_waiting_for_its_packages_keeps_the_run_green(self):
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(live_versions, "ask_app_store", return_value={"ios": "5.8.1", "macos": "5.8.1"}), \
                mock.patch.object(live_versions, "ask_play", return_value={"android": "5.8.1"}), \
                mock.patch.object(live_versions, "is_publishing_to_play", return_value=False), \
                mock.patch.object(live_versions, "ask_microsoft_store", return_value="5.8.1"), \
                mock.patch.object(live_versions, "request_json", return_value={"tag_name": "5.8.2", "assets": []}), \
                mock.patch.dict(os.environ, {"GITHUB_TOKEN": "token"}), \
                mock.patch("builtins.print"):
            answers = Path(folder) / "answers.json"
            status = live_versions.main(["ask", str(answers), str(Path(folder) / "versions.json"), "bundle", "package", "identity", "owner/repository"])
            self.assertEqual(0, status)
            self.assertNotIn("linux", json.loads(answers.read_text()))

    def test_versions_compare_numerically(self):
        track = play_track(("5.9.0", "completed"), ("5.10.0", "completed"))
        summaries = play_summaries(("5.9.0", "PUBLISHED"), ("5.10.0", "PUBLISHED"))
        self.assertEqual({"android": "5.10.0"}, live_versions.play_live_versions(track, summaries))

    def test_a_channel_not_read_keeps_its_previous_entry(self):
        previous = {"web": {"version": "5.8.1"}, "android": {"version": "5.8.0"}, "ios": {"version": "5.8.0"}}
        result = live_versions.merged(previous, {"android": "5.8.1", "ios": None, "linux": "5.8.1"})
        self.assertEqual(
            {"android": {"version": "5.8.1"}, "ios": {"version": "5.8.0"}, "linux": {"version": "5.8.1"},
             "web": {"version": "5.8.1"}},
            result,
        )
        self.assertEqual(["android", "ios", "linux", "web"], list(result))

    def test_a_channel_never_read_is_not_guessed(self):
        self.assertEqual({}, live_versions.merged({}, {"windows": None}))

    def test_an_entry_keeps_its_other_fields(self):
        result = live_versions.merged({"ios": {"version": "1.0.0", "url": "https://example.com"}}, {"ios": "1.1.0"})
        self.assertEqual({"ios": {"version": "1.1.0", "url": "https://example.com"}}, result)

    def test_the_files_are_written_only_when_something_changed(self):
        with tempfile.TemporaryDirectory() as folder:
            latest = Path(folder) / "latest"
            path = latest / "versions.json"
            self.assertEqual(["versions.json"], live_versions.write_if_changed(latest, {"linux": "5.8.1"}))
            self.assertEqual({"linux": {"version": "5.8.1"}}, json.loads(path.read_text()))
            written = path.stat().st_mtime_ns
            self.assertEqual([], live_versions.write_if_changed(latest, {"linux": "5.8.1", "android": None}))
            self.assertEqual(written, path.stat().st_mtime_ns)
            self.assertEqual(["versions.json"], live_versions.write_if_changed(latest, {"web": "5.8.2"}))
            self.assertEqual({"linux": {"version": "5.8.1"}, "web": {"version": "5.8.2"}}, json.loads(path.read_text()))

    def test_released_versions_are_the_tags_from_five_on(self):
        tags = ["4.9.9", "5.0.0", "v5.10.0", "5.2.1", "ui-tests-covered", "5.2.1"]
        self.assertEqual(["5.0.0", "5.2.1", "5.10.0"], live_versions.released_versions(tags))

    def test_every_released_version_of_every_asked_platform_gets_the_platforms_answer(self):
        with tempfile.TemporaryDirectory() as folder:
            latest = Path(folder)
            changed = live_versions.write_if_changed(latest, {"ios": "5.8.1", "web": "5.8.2"}, ["5.8.0", "5.8.1"])
            self.assertEqual(["versions.json", "ios/5.8.0.json", "ios/5.8.1.json"], changed)
            self.assertEqual({"version": "5.8.1"}, json.loads((latest / "ios" / "5.8.0.json").read_text()))
            self.assertFalse((latest / "web").exists())
            # A channel not read this time still answers under a version released since, with its kept entry.
            changed = live_versions.write_if_changed(latest, {"ios": None}, ["5.8.0", "5.8.1", "5.8.2"])
            self.assertEqual(["ios/5.8.2.json"], changed)
            changed = live_versions.write_if_changed(latest, {"ios": "5.8.2"}, ["5.8.0", "5.8.1", "5.8.2"])
            self.assertEqual(["versions.json", "ios/5.8.0.json", "ios/5.8.1.json", "ios/5.8.2.json"], changed)

    MINIMUMS = {
        "6.1.0": {"ios": "15.3", "android": "28"},
        "6.3.0": {"ios": "15.3", "android": "28"},
        "6.4.0": {"ios": "16.0", "android": "28"},
        "6.5.0": {"ios": "16", "android": "28"},
    }

    def offered(self, running, live, platform="ios", minimums=None):
        return live_versions.offered_version(
            platform, running, live, list(self.MINIMUMS), self.MINIMUMS if minimums is None else minimums)

    def test_a_version_left_behind_is_told_of_the_last_release_for_its_operating_system(self):
        self.assertEqual("6.3.0", self.offered("6.1.0", "6.5.0"))

    def test_the_last_release_for_an_operating_system_is_told_of_the_live_one(self):
        self.assertEqual("6.5.0", self.offered("6.3.0", "6.5.0"))

    def test_a_version_the_live_one_leaves_no_system_of_behind_is_told_of_the_live_one(self):
        self.assertEqual("6.5.0", self.offered("6.4.0", "6.5.0"))
        self.assertEqual("6.5.0", self.offered("6.1.0", "6.5.0", platform="android"))
        self.assertEqual("6.3.0", self.offered("6.1.0", "6.3.0"))

    def test_a_release_the_channel_does_not_serve_yet_is_never_offered(self):
        minimums = {**self.MINIMUMS, "6.4.0": {"ios": "16.0"}, "6.5.0": {"ios": "15.3"}}
        self.assertEqual("6.3.0", self.offered("6.1.0", "6.4.0", minimums=minimums))
        self.assertEqual("6.4.0", self.offered("6.5.0", "6.4.0", minimums=minimums))

    def test_an_unknown_minimum_puts_no_limit_on_the_live_version(self):
        self.assertEqual("6.5.0", self.offered("6.1.0", "6.5.0", minimums={}))

    def test_an_answer_names_the_oldest_operating_system_its_version_installs_on(self):
        content = {"ios": {"version": "6.5.0"}, "linux": {"version": "6.5.0"}, "web": {"version": "6.5.0"}}
        files = live_versions.answer_files(content, list(self.MINIMUMS), self.MINIMUMS)
        self.assertEqual({"version": "6.3.0", "minimumOs": "15.3"}, json.loads(files["ios/6.1.0.json"]))
        self.assertEqual({"version": "6.5.0", "minimumOs": "16"}, json.loads(files["ios/6.3.0.json"]))
        self.assertEqual({"version": "6.5.0"}, json.loads(files["linux/6.1.0.json"]))

    def test_every_platforms_oldest_operating_system_is_found_in_this_checkouts_build_files(self):
        root = Path(__file__).resolve().parents[2]
        for platform, (path, _) in live_versions.MINIMUM_OS.items():
            with self.subTest(platform):
                self.assertIsNotNone(live_versions.minimum_os(platform, (root / path).read_text(encoding="utf-8")))

    def test_the_apps_own_target_decides_the_oldest_ios(self):
        def configuration(target, identifier):
            return (f'isa = XCBuildConfiguration;\nbuildSettings = {{\nIPHONEOS_DEPLOYMENT_TARGET = {target};\n'
                    f'PRODUCT_BUNDLE_IDENTIFIER = "{identifier}";\n}};\n')
        project = configuration("17.0", "$(BUNDLE_ID).widgets") + configuration("15.3", "$(BUNDLE_ID)")
        self.assertEqual("15.3", live_versions.minimum_os("ios", project))
        self.assertIsNone(live_versions.minimum_os("ios", project + configuration("16.0", "$(BUNDLE_ID)")))

    def test_the_oldest_operating_systems_are_read_from_each_releases_own_tag(self):
        def read(tag, path):
            return {"v5.9.0": 'android-minSdk = "26"', "6.0.0": 'android-minSdk = "28"'}[tag] if path.endswith(".toml") else None
        with mock.patch("builtins.print"):
            minimums = live_versions.read_minimums(["4.0.0", "v5.9.0", "6.0.0"], read)
        self.assertEqual({"5.9.0": {"android": "26"}, "6.0.0": {"android": "28"}}, minimums)

    def test_one_channel_failing_ends_red_after_the_others_were_asked(self):
        def fail():
            raise SystemExit(1)

        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(live_versions, "ask_app_store", return_value={"ios": "5.8.1", "macos": "5.8.1"}), \
                mock.patch.object(live_versions, "ask_play", side_effect=fail), \
                mock.patch.object(live_versions, "is_publishing_to_play", return_value=False), \
                mock.patch.object(live_versions, "ask_microsoft_store", return_value="5.8.1"), \
                mock.patch.object(live_versions, "ask_github", return_value={"linux": None, "web": None}), \
                mock.patch("builtins.print"):
            answers = Path(folder) / "answers.json"
            status = live_versions.main(["ask", str(answers), str(Path(folder) / "versions.json"), "bundle", "package", "identity", "owner/repository"])
            self.assertEqual(1, status)
            self.assertEqual(
                {"ios": "5.8.1", "macos": "5.8.1", "android": None, "windows": "5.8.1", "linux": None, "web": None},
                json.loads(answers.read_text()),
            )

    def test_no_store_is_asked_while_every_channel_serves_the_latest_release(self):
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(live_versions, "ask_app_store") as app_store, \
                mock.patch.object(live_versions, "ask_play") as play, \
                mock.patch.object(live_versions, "ask_microsoft_store") as microsoft_store, \
                mock.patch.object(live_versions, "ask_github", return_value={"linux": "5.8.2", "web": "5.8.2"}), \
                mock.patch("builtins.print"):
            versions = Path(folder) / "versions.json"
            versions.write_text(json.dumps({platform: {"version": "5.8.2"} for platform in live_versions.PLATFORMS}))
            answers = Path(folder) / "answers.json"
            status = live_versions.main(["ask", str(answers), str(versions), "bundle", "package", "identity", "owner/repository"])
            self.assertEqual(0, status)
            self.assertEqual({platform: "5.8.2" for platform in live_versions.ASKED}, json.loads(answers.read_text()))
            for store in (app_store, play, microsoft_store):
                store.assert_not_called()

    def test_every_store_is_asked_once_a_channel_is_behind_the_latest_release(self):
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(live_versions, "ask_app_store", return_value={"ios": "5.8.2", "macos": "5.8.2"}), \
                mock.patch.object(live_versions, "ask_play", return_value={"android": "5.8.2"}), \
                mock.patch.object(live_versions, "is_publishing_to_play", return_value=False), \
                mock.patch.object(live_versions, "ask_microsoft_store", return_value="5.8.2"), \
                mock.patch.object(live_versions, "ask_github", return_value={"linux": "5.8.2", "web": "5.8.2"}), \
                mock.patch("builtins.print"):
            versions = Path(folder) / "versions.json"
            entries = {platform: {"version": "5.8.2"} for platform in live_versions.PLATFORMS}
            versions.write_text(json.dumps({**entries, "ios": {"version": "5.8.1"}}))
            answers = Path(folder) / "answers.json"
            status = live_versions.main(["ask", str(answers), str(versions), "bundle", "package", "identity", "owner/repository"])
            self.assertEqual(0, status)
            self.assertEqual({platform: "5.8.2" for platform in live_versions.ASKED}, json.loads(answers.read_text()))
            live_versions.ask_microsoft_store.assert_called_once()


    def test_play_is_not_asked_while_a_release_is_published_to_it(self):
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.object(live_versions, "ask_app_store", return_value={"ios": "5.8.2", "macos": "5.8.2"}), \
                mock.patch.object(live_versions, "ask_play") as play, \
                mock.patch.object(live_versions, "is_publishing_to_play", return_value=True), \
                mock.patch.object(live_versions, "ask_microsoft_store", return_value="5.8.2"), \
                mock.patch.object(live_versions, "ask_github", return_value={"linux": "5.8.2", "web": "5.8.2"}), \
                mock.patch("builtins.print"):
            answers = Path(folder) / "answers.json"
            status = live_versions.main(["ask", str(answers), str(Path(folder) / "versions.json"), "bundle", "package", "identity", "owner/repository"])
            self.assertEqual(0, status)
            self.assertNotIn("android", json.loads(answers.read_text()))
            play.assert_not_called()

    def test_only_the_android_publish_job_running_holds_a_play_edit(self):
        def job(name, status="in_progress"):
            return {"name": name, "status": status}
        self.assertTrue(live_versions.holds_play_edit("publish-all.yml", [job("Android / Build and Publish")]))
        self.assertTrue(live_versions.holds_play_edit("publish-android.yml", [job("Build and Publish")]))
        self.assertFalse(live_versions.holds_play_edit("publish-all.yml", [job("Web / Build and Publish")]))
        self.assertFalse(live_versions.holds_play_edit("publish-all.yml", [job("Android / Build and Publish", "completed")]))

    def test_a_release_whose_run_is_queued_for_another_job_still_holds_its_play_edit(self):
        def answer(method, url, token):
            if "/workflows/publish-all.yml/runs" in url:
                self.assertNotIn("status=", url)
                return {"workflow_runs": [{"id": 2, "status": "queued"}, {"id": 1, "status": "completed"}]}
            if "/workflows/" in url:
                return {"workflow_runs": []}
            self.assertIn("/runs/2/jobs", url)
            return {"jobs": [{"name": "Android / Build and Publish", "status": "in_progress"}]}
        with mock.patch.dict(os.environ, {"GITHUB_TOKEN": "token"}), \
                mock.patch.object(live_versions, "request_json", side_effect=answer):
            self.assertTrue(live_versions.is_publishing_to_play("owner/repository"))

    def test_a_finished_run_is_not_asked_for_its_jobs(self):
        def answer(method, url, token):
            self.assertIn("/workflows/", url)
            return {"workflow_runs": [{"id": 1, "status": "completed"}]}
        with mock.patch.dict(os.environ, {"GITHUB_TOKEN": "token"}), \
                mock.patch.object(live_versions, "request_json", side_effect=answer):
            self.assertFalse(live_versions.is_publishing_to_play("owner/repository"))


if __name__ == "__main__":
    unittest.main()
