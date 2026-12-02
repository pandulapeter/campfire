# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from check_layers import ROOT, module_of, problems

KOTLIN = "src/commonMain/kotlin/com/pandulapeter/campfire/presentation/"
SHELL = "presentation/" + KOTLIN
SONGS = "presentation/feature-songs/" + KOTLIN
STATE = "presentation/state/" + KOTLIN
MODULES = {
    f"{ROOT}.ui": {"presentation"},
    f"{ROOT}.ui.chrome": {"presentation"},
    f"{ROOT}.ui.screens.songs": {"presentation/feature-songs"},
    f"{ROOT}.ui.navigation": {"presentation/state"},
}


def source(package, *imports):
    lines = [f"package {ROOT}.{package}" if package else f"package {ROOT}", ""]
    lines += [f"import {ROOT}.{imported}" for imported in imports]
    return "\n".join(lines) + "\n"


class CheckLayersTest(unittest.TestCase):

    def test_a_file_of_a_package_its_own_module_holds_passes(self):
        text = source("ui.screens.songs", "ui.navigation.CampfireDestination")
        self.assertEqual([], problems(SONGS + "ui/screens/songs/SongList.kt", text, MODULES))

    def test_a_file_of_a_package_another_module_holds_fails_naming_that_module(self):
        failures = problems(SHELL + "ui/screens/songs/SongList.kt", source("ui.screens.songs"), MODULES)
        self.assertEqual(1, len(failures))
        self.assertIn("presentation/feature-songs holds", failures[0])

    def test_a_new_package_passes_in_any_module(self):
        self.assertEqual([], problems(STATE + "ui/state/fresh/Fresh.kt", source("ui.state.fresh"), MODULES))

    def test_the_ui_package_takes_the_view_model_and_the_rest_of_the_shell_does_not(self):
        self.assertEqual([], problems(SHELL + "ui/CampfireApp.kt", source("ui", "ui.CampfireViewModel"), MODULES))
        failures = problems(SHELL + "ui/chrome/Rail.kt", source("ui.chrome", "ui.CampfireViewModel"), MODULES)
        self.assertEqual(1, len(failures))
        self.assertIn("only the ui package itself", failures[0])

    def test_a_test_source_file_is_not_judged(self):
        path = "presentation/state/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songs/X.kt"
        self.assertEqual([], problems(path, source("ui.screens.songs", "ui.CampfireViewModel"), MODULES))

    def test_the_shared_test_helpers_are_not_judged(self):
        path = "presentation/testing/" + KOTLIN + "ui/screens/songs/Fake.kt"
        self.assertIsNone(module_of(path))
        self.assertEqual([], problems(path, source("ui.screens.songs"), MODULES))

    def test_the_module_of_a_file_is_the_folder_before_its_source_set(self):
        self.assertEqual("presentation", module_of(SHELL + "ui/CampfireApp.kt"))
        self.assertEqual("presentation/feature-song-details", module_of("presentation/feature-song-details/" + KOTLIN + "X.kt"))

    def test_a_file_outside_presentation_is_not_judged(self):
        self.assertEqual([], problems("tools/screenshots/src/main/kotlin/Shot.kt", source("ui.screens.songs"), MODULES))


if __name__ == "__main__":
    unittest.main()
