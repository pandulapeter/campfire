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

from ui_test_gaps import callers, changed_lines, coverage, markdown, older_gaps, unrun_ranges, uncovered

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


class UiTestGapsTest(unittest.TestCase):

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
        self.assertEqual([(BUTTON, 1, [(5, 5)])], callers)

    def test_a_changed_line_no_test_runs_is_listed_but_a_line_without_code_is_not(self):
        path = report([("com/campfire/controls", "ColorChoice.kt", 5, False)])
        self.addCleanup(os.remove, path)
        changes, _ = uncovered({CHOICE: {3, 5}}, coverage(path), SOURCES)
        self.assertEqual([(CHOICE, 1, [(5, 5)])], changes)

    def test_changes_are_listed_by_file_with_the_most_first_and_split_by_unchanged_lines_no_test_ran(self):
        path = report(
            [("com/campfire/controls", "ColorChoice.kt", 4, False)]
            + [("com/campfire/labels", "TagsSheet.kt", number, False) for number in (1, 2, 4, 5)])
        self.addCleanup(os.remove, path)
        changes, _ = uncovered({CHOICE: {4}, SHEET: {1, 2, 5}}, coverage(path), SOURCES)
        self.assertEqual([(SHEET, 3, [(1, 2), (5, 5)]), (CHOICE, 1, [(4, 4)])], changes)

    def test_every_changed_file_is_listed_however_many_there_are(self):
        files = [(f"F{index}.kt", 1, [(1, 1)]) for index in range(500)]
        self.assertEqual(500, markdown(files, [], [], (1000, 500)).count("- `F"))

    def test_a_comparison_with_a_changed_name_is_not_a_call(self):
        sources = {SHEET: "while (Swatch < end) {}\nval row = Swatch<Int>()\nSwatch { }"}
        self.assertEqual([2, 3], [number for _, number in callers(sources, {"Swatch"})])

    def test_lines_without_code_between_two_unrun_lines_do_not_split_their_range(self):
        self.assertEqual([(3, 7), (10, 10)], unrun_ranges({3: False, 7: False, 8: True, 10: False}))

    def test_older_gaps_go_round_the_files_a_slice_a_run_leaving_out_those_already_listed(self):
        files = [f"presentation/state/src/commonMain/kotlin/com/campfire/F{index}.kt" for index in range(5)]
        sources = dict.fromkeys(files + ["presentation/state/src/desktopMain/kotlin/com/campfire/D.kt"], "")
        lines_run = {f"com/campfire/F{index}.kt": {1: False, 2: True} for index in range(5)}
        lines_run["com/campfire/D.kt"] = {1: False}
        lines_run["com/campfire/F2.kt"] = {1: True}
        gaps = [[path[-5:] for path, _, _ in older_gaps(lines_run, sources, {files[0]}, offset, 2)] for offset in range(3)]
        self.assertEqual([["F1.kt", "F3.kt"], ["F4.kt", "F1.kt"], ["F3.kt", "F4.kt"]], gaps)

    def test_nothing_is_written_when_every_place_ran(self):
        self.assertEqual("", markdown([], [], [], (10, 10)))
        self.assertIn("TagColorButton.kt` (1 line): 5", markdown([], [(BUTTON, 1, [(5, 5)])], [], (10, 9)))
        self.assertIn("1–4, 9", markdown([], [], [(SHEET, 5, [(1, 4), (9, 9)])], (10, 5)))


if __name__ == "__main__":
    unittest.main()
