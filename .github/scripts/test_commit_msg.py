# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import os
import subprocess
import tempfile
import unittest

HOOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".githooks", "commit-msg")


def is_accepted(message):
    with tempfile.TemporaryDirectory() as folder:
        path = os.path.join(folder, "COMMIT_EDITMSG")
        with open(path, "w", encoding="utf-8") as file:
            file.write(message)
        return subprocess.run(["sh", HOOK, path], capture_output=True).returncode == 0


class CommitMessageTest(unittest.TestCase):

    def test_one_sentence_is_accepted(self):
        self.assertTrue(is_accepted('Update version name to "v4.0.1".\n'))

    def test_a_trailer_or_a_body_is_refused(self):
        self.assertFalse(is_accepted("Fix the tuner.\n\nCo-Authored-By: Someone <someone@example.com>\n"))
        self.assertFalse(is_accepted("Fix the tuner.\n\nIt listened too long.\n"))

    def test_a_missing_period_is_refused(self):
        self.assertFalse(is_accepted("Fix the tuner\n"))

    def test_what_git_adds_for_the_editor_is_no_part_of_the_message(self):
        scissors = "# ------------------------ >8 ------------------------"
        self.assertTrue(is_accepted(f"Fix the tuner.\n\n# Please enter the message\n{scissors}\ndiff --git a/a b/a\n+text\n"))

    def test_what_git_words_itself_is_accepted(self):
        for message in ("Merge branch 'main' into tuner\n", 'Revert "Fix the tuner."\n\nThis reverts commit 1234.\n', "fixup! Fix the tuner.\n"):
            self.assertTrue(is_accepted(message), message)


if __name__ == "__main__":
    unittest.main()
