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

from check_page_scripts import check, main

SNAPSHOT = '''internal const val PAGE_SNAPSHOT_SCRIPT = """
(() => {
    const measured = document.createRange();
    $PAGE_STACKED_RUNS_SCRIPT

    return JSON.stringify({text: read, title: '', address: location.href, marks: m});
})()
"""
'''
STACKED_RUNS = '''internal const val PAGE_STACKED_RUNS_SCRIPT = """
    function stacked(node, start) {
        measured.setEnd(node, start);
    }
"""
'''
PAGE_TEXT = '''// Safari runs this.
function readPage() {
    const measured = document.createRange();

    function stacked(node, start) {
        measured.setEnd(node, start);
    }
    return {text: read, title: '', address: document.location.href, marks: m};
}

var ExtensionPreprocessingJS = {
    run: function (arguments) { arguments.completionFunction(readPage()); },
};
'''


class CheckPageScriptsTest(unittest.TestCase):

    def run_check(self, snapshot=SNAPSHOT, stacked_runs=STACKED_RUNS, page_text=PAGE_TEXT):
        with tempfile.TemporaryDirectory() as folder:
            page = os.path.join(folder, "page")
            os.mkdir(page)
            for name, text in (("PageSnapshotScript.kt", snapshot), ("PageStackedRunsScript.kt", stacked_runs)):
                with open(os.path.join(page, name), "w", encoding="utf-8") as file:
                    file.write(text)
            page_text_path = os.path.join(folder, "PageText.js")
            with open(page_text_path, "w", encoding="utf-8") as file:
                file.write(page_text)
            errors = io.StringIO()
            with contextlib.redirect_stderr(errors):
                code = main(page, page_text_path)
            return code, errors.getvalue()

    def test_the_repositorys_scripts_agree(self):
        self.assertEqual([], check())

    def test_the_intended_differences_alone_pass(self):
        self.assertEqual((0, ""), self.run_check())

    def test_a_line_missing_from_page_text_fails(self):
        code, errors = self.run_check(page_text=PAGE_TEXT.replace("    const measured = document.createRange();\n", ""))
        self.assertEqual(1, code)
        self.assertIn("-    const measured = document.createRange();", errors)

    def test_a_part_changed_only_in_kotlin_fails(self):
        changed = STACKED_RUNS.replace("        measured.setEnd(node, start);\n", "        measured.setStart(node, start);\n        measured.setEnd(node, start);\n")
        code, errors = self.run_check(stacked_runs=changed)
        self.assertEqual(1, code)
        self.assertIn("measured.setStart(node, start);", errors)

    def test_an_unknown_part_is_a_finding(self):
        code, errors = self.run_check(snapshot=SNAPSHOT.replace("$PAGE_STACKED_RUNS_SCRIPT", "$PAGE_STACKED_RUNS_SCRIPT\n    $PAGE_MISSING_SCRIPT"))
        self.assertEqual(1, code)
        self.assertIn("$PAGE_MISSING_SCRIPT", errors)
        self.assertNotIn("Traceback", errors)

    def test_a_missing_marker_is_a_finding(self):
        code, errors = self.run_check(page_text=PAGE_TEXT.replace("function readPage() {", "function read() {"))
        self.assertEqual(1, code)
        self.assertIn("function readPage() {", errors)


if __name__ == "__main__":
    unittest.main()
