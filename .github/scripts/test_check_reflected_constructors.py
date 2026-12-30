# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import os
import tempfile
import unittest

from check_reflected_constructors import WORK_DATABASE, main, missing_constructors, reflected_classes

SOURCE = """
package com.pandulapeter.campfire.widget

class ShuffleAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) = Unit
}

internal class TurnPage() : androidx.glance.appwidget.action.ActionCallback

internal class RandomPicksWidget : GlanceAppWidget()

internal class Refresh internal constructor() : WidgetAction(), ActionCallback {

class NamedCallback(val callback: ActionCallback)

internal class Wrapped internal constructor() :
    WidgetAction(),
    ActionCallback {
    val unrelated = 1
}

internal class Unrelated : GlanceAppWidget() {
    val callback: ActionCallback = ShuffleAction()
}
"""
SHUFFLE = "com.pandulapeter.campfire.widget.ShuffleAction"
TURN_PAGE = "com.pandulapeter.campfire.widget.TurnPage"
REFRESH = "com.pandulapeter.campfire.widget.Refresh"
WRAPPED = "com.pandulapeter.campfire.widget.Wrapped"


class ReflectedConstructorsTest(unittest.TestCase):

    def test_every_action_callback_is_found_by_its_full_name(self):
        self.assertEqual([SHUFFLE, TURN_PAGE, REFRESH, WRAPPED], reflected_classes([SOURCE]))

    def test_a_callback_behind_another_supertype_or_a_declared_constructor_is_found(self):
        self.assertIn(REFRESH, reflected_classes([SOURCE]))

    def test_a_callback_on_a_wrapped_line_of_supertypes_is_found(self):
        self.assertIn(WRAPPED, reflected_classes([SOURCE]))

    def test_a_class_kept_by_name_alone_is_reported(self):
        seeds = f"{SHUFFLE}\n{TURN_PAGE}\n{TURN_PAGE}: TurnPage()\n"
        self.assertEqual([SHUFFLE], missing_constructors([SHUFFLE, TURN_PAGE], seeds))

    def test_kept_constructors_pass(self):
        seeds = f"{SHUFFLE}\n{SHUFFLE}: ShuffleAction()\n"
        self.assertEqual([], missing_constructors([SHUFFLE], seeds))

    def test_the_widgets_database_has_to_be_kept_too(self):
        with tempfile.TemporaryDirectory() as folder:
            with open(os.path.join(folder, "Widget.kt"), "w", encoding="utf-8") as source:
                source.write(SOURCE)
            kept = [f"{name}: {name.rsplit('.', 1)[-1]}()" for name in (SHUFFLE, TURN_PAGE, REFRESH, WRAPPED, WORK_DATABASE)]
            seeds = os.path.join(folder, "seeds.txt")
            for lines, code in ((kept, 0), (kept[:-1], 1)):
                with open(seeds, "w", encoding="utf-8") as file:
                    file.write("\n".join(lines))
                with contextlib.redirect_stdout(io.StringIO()):
                    self.assertEqual(code, main(seeds, folder))


if __name__ == "__main__":
    unittest.main()
