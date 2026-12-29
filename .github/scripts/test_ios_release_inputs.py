# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from ios_release_inputs import fingerprint, is_input


def entry(path, blob="a" * 40):
    return f"100644 blob {blob}\t{path}"


class IosReleaseInputsTest(unittest.TestCase):

    def test_what_the_ios_app_is_built_from_counts(self):
        for path in (
            "libs/chordpro/src/commonMain/kotlin/Parser.kt",
            "presentation/shell/src/iosMain/kotlin/Main.kt",
            "presentation/resources/src/commonMain/composeResources/values/strings.xml",
            "app/ios/iosApp/iosApp/Info.plist",
            "app/ios/build.gradle.kts",
            "gradle/libs.versions.toml",
            "gradle/build-logic/src/main/kotlin/Plugin.kt",
            "gradle.properties",
            "settings.gradle.kts",
        ):
            self.assertTrue(is_input(path), path)

    def test_what_the_job_runs_of_github_counts_and_nothing_else_there(self):
        self.assertTrue(is_input(".github/workflows/tests.yml"))
        self.assertTrue(is_input(".github/actions/setup-jdk/action.yml"))
        self.assertTrue(is_input(".github/scripts/start_ios_release_build.sh"))
        self.assertTrue(is_input(".github/scripts/ios_release_inputs.py"))
        self.assertTrue(is_input(".github/scripts/run_ios_flows.sh"))
        self.assertTrue(is_input(".github/scripts/run_ios_gestures.sh"))
        self.assertTrue(is_input(".github/flows/editor.yaml"))
        self.assertFalse(is_input(".github/scripts/run_android_flows.sh"))
        self.assertFalse(is_input(".github/workflows/publish-ios.yml"))
        self.assertFalse(is_input(".github/scripts/play_store_release.py"))
        self.assertFalse(is_input(".github/CLAUDE.md"))

    def test_notes_tests_and_other_platforms_do_not_count(self):
        for path in (
            "CLAUDE.md",
            "presentation/CLAUDE.md",
            "README.md",
            "documentation/ROADMAP.md",
            "libs/chordpro/src/commonTest/kotlin/ParserTest.kt",
            "data/source/local/implementation/src/iosTest/kotlin/StorageTest.kt",
            "presentation/shell/src/androidMain/kotlin/Main.kt",
            "presentation/shell/src/desktopMain/kotlin/Main.kt",
            "presentation/shell/src/jvmSharedMain/kotlin/Main.kt",
            "presentation/shell/src/wasmJsMain/kotlin/Main.kt",
            "app/android/src/main/AndroidManifest.xml",
            "app/desktop/build.gradle.kts",
            "app/web/build.gradle.kts",
            "tools/screenshots/src/main/kotlin/Main.kt",
            ".claude/skills/code-style/SKILL.md",
        ):
            self.assertFalse(is_input(path), path)

    def test_the_song_files_the_flows_open_count(self):
        self.assertTrue(is_input("tools/screenshots/src/test/resources/songs/campfire_tests-a_new_song.cho"))
        self.assertFalse(is_input("tools/screenshots/src/test/resources/setlists/campfire_tests-a_setlist.json"))

    def test_a_folder_nobody_named_counts(self):
        self.assertTrue(is_input("payments/src/commonMain/kotlin/Pay.kt"))
        self.assertTrue(is_input("libs/chordpro/src/appleMain/kotlin/Apple.kt"))

    def test_the_hash_follows_only_the_files_that_count(self):
        source = entry("libs/chordpro/src/commonMain/kotlin/Parser.kt")
        notes = entry("documentation/ROADMAP.md")
        self.assertEqual(fingerprint([source, notes]), fingerprint([source]))
        self.assertEqual(fingerprint([source, entry("documentation/ROADMAP.md", "b" * 40)]), fingerprint([source]))
        self.assertNotEqual(
            fingerprint([entry("libs/chordpro/src/commonMain/kotlin/Parser.kt", "b" * 40)]), fingerprint([source])
        )

    def test_the_hash_follows_a_renamed_file_and_not_the_order_listed(self):
        first = entry("libs/chordpro/src/commonMain/kotlin/Parser.kt")
        second = entry("libs/chordpro/src/commonMain/kotlin/Chords.kt", "b" * 40)
        self.assertEqual(fingerprint([first, second]), fingerprint([second, first]))
        self.assertNotEqual(
            fingerprint([entry("libs/chordpro/src/commonMain/kotlin/Reader.kt")]), fingerprint([first])
        )


if __name__ == "__main__":
    unittest.main()
