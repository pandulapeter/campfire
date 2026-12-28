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

from landing import BY_HAND, SMALL, brief, is_product, main, missing_reads, state

SONG = "app/src/commonMain/Song.kt"


class LandingTest(unittest.TestCase):

    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.working_directory = os.getcwd()
        os.chdir(self.directory.name)
        self.git("init", "-q", "-b", "main")
        self.commit(SONG, "".join(f"line {n}\n" for n in range(20)))
        self.git("checkout", "-q", "-b", "work")

    def tearDown(self):
        os.chdir(self.working_directory)
        self.directory.cleanup()

    def git(self, *arguments):
        subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@t", *arguments], check=True, capture_output=True)

    def commit(self, path, content):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as file:
            file.write(content)
        self.git("add", ".")
        self.git("commit", "-qm", "change")

    def change(self, *replacements):
        with open(SONG) as file:
            content = file.read()
        for old, new in replacements:
            content = content.replace(old, new)
        self.commit(SONG, content)

    def test_product_code_is_what_a_user_runs(self):
        for path in (SONG, "app/ios/iosApp/ContentView.swift", "app/web/src/wasmJsMain/resources/index.html", "libs/midi/src/main/c/Midi.c"):
            self.assertTrue(is_product(path), path)
        for path in ("a/src/commonTest/SongTest.kt", "tools/screenshots/src/main/Shot.kt", "a/values/strings.xml", "a/CLAUDE.md",
                     "libs/midi/testing/src/commonMain/Fake.kt", ".github/scripts/run.mjs", "a/build.gradle.kts"):
            self.assertFalse(is_product(path), path)

    def test_a_small_change_lands_after_one_clear_read_and_not_after_one_that_found_something(self):
        self.change(("line 5\n", "five\n"))
        self.assertEqual(1, main(["--check"]))
        main(["--read", "found", "it breaks"])
        self.assertEqual(1, main(["--check"]))
        main(["--read", "clear", "nothing"])
        self.assertEqual(0, main(["--check"]))

    def test_a_fix_after_the_read_has_to_be_read_too(self):
        self.change(("line 5\n", "five\n"))
        main(["--read", "clear", "nothing"])
        self.change(("five\n", "5\n"))
        self.assertEqual(1, main(["--check"]))
        self.assertIn("Since its last read", brief())

    def test_a_rebase_keeps_the_read_though_main_changed_the_lines_beside_it(self):
        self.change(("line 5\n", "five\n"))
        main(["--read", "clear", "nothing"])
        self.git("checkout", "-q", "main")
        self.change(("line 0\n", "new\nline 0\n"), ("line 7\n", "seven\n"))
        self.git("checkout", "-q", "work")
        self.git("rebase", "-q", "main")
        self.assertEqual(0, main(["--check"]))

    def test_tests_texts_and_documentation_land_unread(self):
        self.commit("app/src/commonTest/SongTest.kt", "x\n" * 500)
        self.commit("app/CLAUDE.md", "x\n")
        self.assertEqual("", state()[2])
        self.assertEqual(0, main(["--check"]))

    def test_a_larger_change_takes_two_readers_and_its_fix_one(self):
        self.assertEqual(2, missing_reads("a", SMALL + 1, [], []))
        self.assertEqual(1, missing_reads("a", SMALL + 1, ["1"], [("a", "1", "clear"), ("a", "1", "found")]))
        self.assertEqual(1, missing_reads("b", SMALL + 1, ["1", "2"], [("a", "1", "clear"), ("a", "1", "found")]))
        self.assertEqual(0, missing_reads("b", SMALL + 1, ["1", "2"], [("a", "1", "clear"), ("a", "1", "found"), ("b", "2", "clear")]))
        # Another branch's reads are nobody's here.
        self.assertEqual(2, missing_reads("b", SMALL + 1, ["2"], [("a", "1", "clear"), ("a", "1", "clear")]))

    def test_the_hook_refuses_a_fast_forward_typed_by_hand_only(self):
        for command in ("git -C /main merge --ff-only work", "git rebase main && git merge --ff-only work"):
            self.assertTrue(BY_HAND.search(command), command)
        for command in (".githooks/land", "git merge-base main HEAD", "git log --grep=ff-only", "git merge work",
                        "git commit -m 'Never merge --ff-only by hand.'"):
            self.assertFalse(BY_HAND.search(command), command)


if __name__ == "__main__":
    unittest.main()
