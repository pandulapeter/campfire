# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import os
import tempfile
import unittest

from uncovered_changes import callers, changed_lines, coverage, markdown, uncovered

CHOICE = "presentation/design-system/src/commonMain/kotlin/com/campfire/controls/ColorChoice.kt"
BUTTON = "presentation/state/src/commonMain/kotlin/com/campfire/labels/TagColorButton.kt"
SHEET = "presentation/state/src/commonMain/kotlin/com/campfire/labels/TagsSheet.kt"

SOURCES = {
    CHOICE: "\n".join([
        "package com.campfire.controls",
        "",
        "@Composable",
        "fun ColorChoice(modifier: Modifier) = FlowRow(",
        "    modifier = modifier.forgivingRounding(),",
        ") {}",
    ]),
    BUTTON: "\n".join([
        "package com.campfire.labels",
        "",
        "@Composable",
        "fun TagColorButton() = OverflowMenu {",
        "    ColorChoice(modifier = Modifier)",
        "}",
    ]),
    SHEET: "\n".join([
        "package com.campfire.labels",
        "",
        "@Composable",
        "fun TagsSheet() = Column {",
        "    ColorChoice(modifier = Modifier)",
        "}",
    ]),
}


def report(lines):
    """A JaCoCo XML report of [lines]: (package folder, file name, line number, whether a test ran it)."""
    packages = {}
    for package, name, number, ran in lines:
        packages.setdefault(package, {}).setdefault(name, []).append(
            f'<line nr="{number}" mi="{0 if ran else 3}" ci="{3 if ran else 0}" mb="0" cb="0"/>')
    body = "".join(
        f'<package name="{package}">'
        + "".join(f'<sourcefile name="{name}">{"".join(rows)}</sourcefile>' for name, rows in files.items())
        + "</package>"
        for package, files in packages.items())
    file = tempfile.NamedTemporaryFile("w", suffix=".xml", delete=False)
    with file:
        file.write(f'<?xml version="1.0"?><report name="ui">{body}</report>')
    return file.name


class UncoveredChangesTest(unittest.TestCase):

    def test_a_diff_counts_only_the_main_sources_of_the_presentation_modules(self):
        diff = "\n".join([
            f"+++ b/{CHOICE}", "@@ -5 +5,2 @@",
            "+++ b/presentation/state/src/commonTest/kotlin/com/campfire/ColorChoiceTest.kt", "@@ -1 +1 @@",
            "+++ b/tools/screenshots/src/main/kotlin/Main.kt", "@@ -1 +1 @@",
            "+++ /dev/null", "@@ -1,3 +0,0 @@",
        ])
        self.assertEqual({CHOICE: {5, 6}}, changed_lines(diff))

    def test_a_caller_no_test_runs_is_listed_even_where_the_changed_line_itself_ran(self):
        path = report([
            ("com/campfire/controls", "ColorChoice.kt", 5, True),
            ("com/campfire/labels", "TagColorButton.kt", 5, False),
            ("com/campfire/labels", "TagsSheet.kt", 5, True),
        ])
        self.addCleanup(os.remove, path)
        changes, callers = uncovered({CHOICE: {5}}, coverage(path), SOURCES)
        self.assertEqual([], changes)
        self.assertEqual([(BUTTON, 5, "ColorChoice(modifier = Modifier)")], callers)

    def test_a_changed_line_no_test_runs_is_listed_but_a_line_without_code_is_not(self):
        path = report([("com/campfire/controls", "ColorChoice.kt", 5, False)])
        self.addCleanup(os.remove, path)
        changes, _ = uncovered({CHOICE: {3, 5}}, coverage(path), SOURCES)
        self.assertEqual([(CHOICE, 5, "modifier = modifier.forgivingRounding(),")], changes)

    def test_a_comparison_with_a_changed_name_is_not_a_call(self):
        sources = {SHEET: "while (Swatch < end) {}\nval row = Swatch<Int>()\nSwatch { }"}
        self.assertEqual([2, 3], [number for _, number, _ in callers(sources, {"Swatch"})])

    def test_nothing_is_written_when_every_place_ran(self):
        self.assertEqual("", markdown([], []))
        self.assertIn("TagColorButton.kt:5", markdown([], [(BUTTON, 5, "ColorChoice()")]))


if __name__ == "__main__":
    unittest.main()
