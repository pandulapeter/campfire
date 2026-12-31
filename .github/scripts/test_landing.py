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

from landing import BY_HAND, SMALL, branch, brief, is_product, main, missing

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

    def read(self, verdict, summary="something"):
        main(["--read", *branch(), verdict, summary])

    def assertLands(self):
        self.assertEqual(0, main(["--check"]))

    def assertRefused(self):
        self.assertEqual(1, main(["--check"]))

    def rebase_onto(self, *replacements):
        self.git("checkout", "-q", "main")
        self.change(*replacements)
        self.git("checkout", "-q", "work")
        self.git("rebase", "-q", "main")

    def test_product_code_is_what_a_user_runs(self):
        for path in (SONG, "app/ios/iosApp/ContentView.swift", "app/web/src/wasmJsMain/resources/index.html",
                     "data/remote/src/desktopMain/native/windows/View.cpp", "data/remote/src/desktopMain/native/macos/View.m",
                     "app/android/src/main/AndroidManifest.xml", "app/desktop/proguard-rules.pro"):
            self.assertTrue(is_product(path), path)
        for path in ("a/src/commonTest/SongTest.kt", "tools/screenshots/src/main/Shot.kt", "a/values/strings.xml", "a/CLAUDE.md",
                     "libs/midi/testing/src/commonMain/Fake.kt", ".github/scripts/run.mjs", "a/build.gradle.kts"):
            self.assertFalse(is_product(path), path)

    def test_a_small_change_lands_once_read_clear(self):
        self.change(("line 5\n", "five\n"))
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_something_found_blocks_however_many_read_it_clear_until_it_is_fixed_or_answered(self):
        self.change(("line 5\n", "five\n"))
        self.read("found", "loses songs")
        self.read("clear")
        self.assertRefused()
        # The second reader is to read apart from the first.
        self.assertNotIn("loses songs", brief())
        main(["--answer", "no song is ever there"])
        main(["--answer", "no song is ever there, typed again"])
        self.assertLands()
        self.read("found", "loses setlists")
        self.assertRefused()

    def test_the_reader_of_a_fix_is_told_what_was_found_however_large_the_fix(self):
        self.change(("line 5\n", "five\n"))
        self.read("found", "loses songs")
        self.change(("five\n", "cinq\n"))
        self.assertIn("loses songs", brief())

    def test_a_finding_outlives_a_rebase_that_conflicts_in_a_document(self):
        self.commit("app/CLAUDE.md", "ours\n")
        self.change(("line 5\n", "five\n"))
        self.read("found", "loses songs")
        self.git("checkout", "-q", "main")
        self.commit("app/CLAUDE.md", "theirs\n")
        self.git("checkout", "-q", "work")
        self.git("rebase", "-q", "-X", "theirs", "main")
        self.read("clear")
        self.assertRefused()

    def test_a_fix_after_the_reads_is_read_by_one_more(self):
        self.change(("line 5\n", "five\n" * (SMALL + 1)))
        self.read("found")
        self.read("clear")
        self.change(("five\nline 6\n", "line 6\n"))
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_a_larger_change_takes_two_readers(self):
        self.change(("line 5\n", "five\n" * (SMALL + 1)))
        self.read("clear")
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_much_added_to_a_small_change_that_was_read_is_read_by_two(self):
        self.change(("line 5\n", "five\n"))
        self.read("clear")
        self.read("clear")
        self.change(("line 6\n", "six\n" * (SMALL + 1)))
        self.read("clear")
        self.assertRefused()

    def test_a_line_moved_or_a_space_taken_out_after_the_read_is_unread(self):
        self.change(("line 5\n", ""), ("line 12\n", "line 5\nline 12\n"))
        self.read("clear")
        self.change(("line 5\n", ""), ("line 15\n", "line 5\nline 15\n"))
        self.assertRefused()
        self.read("clear")
        self.change(("line 5\n", "line5\n"))
        self.assertRefused()

    def test_a_read_is_of_the_commit_the_brief_named_not_of_one_made_meanwhile(self):
        self.change(("line 5\n", "five\n"))
        named = branch()
        self.change(("line 6\n", "six\n"))
        main(["--read", *named, "clear", "nothing"])
        self.assertRefused()

    def test_reads_outlive_a_rebase_before_and_after_a_fix(self):
        self.change(("line 9\n", "nine\n" * (SMALL + 1)))
        self.read("clear")
        self.read("clear")
        self.rebase_onto(("line 0\n", "new\nline 0\n"), ("line 13\n", "thirteen\n"))
        self.assertLands()
        self.change(("nine\nline 10\n", "line 10\n"))
        self.rebase_onto(("line 18\n", "eighteen\n"))
        self.assertRefused()
        self.read("clear")
        self.assertLands()

    def test_the_reads_of_another_branch_and_of_a_landed_one_count_for_nothing(self):
        self.change(("line 5\n", "five\n"))
        self.read("clear")
        self.git("checkout", "-q", "main")
        self.git("merge", "-q", "--ff-only", "work")
        self.git("checkout", "-q", "-b", "next")
        self.change(("line 15\n", "fifteen\n"))
        self.assertRefused()
        self.git("checkout", "-q", "-b", "other", "main")
        self.change(("line 10\n", "ten\n"))
        self.read("clear")
        self.git("checkout", "-q", "next")
        self.assertRefused()

    def test_tests_texts_and_documentation_land_unread(self):
        self.commit("app/src/commonTest/SongTest.kt", "x\n" * 500)
        self.commit("app/CLAUDE.md", "x\n")
        self.assertLands()

    def test_what_is_missing_names_how_many_readers_to_start(self):
        self.assertIn("two fresh agents", missing(SMALL + 1, []))
        self.assertIn(".githooks/verify --branch", missing(1, []))
        self.assertIn("a fresh agent", missing(SMALL + 1, [(3, "a", "clear", "-"), (3, "a", "found", "-")]))

    def test_the_hook_refuses_the_merge_into_the_main_checkout_only(self):
        for command in ("git -C /main merge --ff-only work", 'git rebase main && git -C "/a b" merge --ff-only work'):
            self.assertTrue(BY_HAND.search(command), command)
        for command in (".githooks/land", "git merge --ff-only main", "git -C /main log --grep=ff-only", "grep -r 'merge --ff-only' ."):
            self.assertFalse(BY_HAND.search(command), command)


if __name__ == "__main__":
    unittest.main()
