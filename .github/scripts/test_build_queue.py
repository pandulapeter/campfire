#!/usr/bin/env python3
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""Tests of the queue builds and landings wait in (.githooks/lib.sh, land), over a wrapper that only writes when it runs."""

import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import unittest

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
WRAPPER = """#!/bin/sh
echo "start $1" >> "$LOG"
while [ -e "$HOLD-$1" ]; do sleep 0.05; done
echo "end $1" >> "$LOG"
"""


@unittest.skipIf(os.name == "nt", "the fake wrapper is a shell script")
class BuildQueueTest(unittest.TestCase):

    def setUp(self):
        self.folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.folder, ignore_errors=True)
        self.main = os.path.join(self.folder, "main")
        self.log = os.path.join(self.folder, "log")
        self.hold = os.path.join(self.folder, "hold")
        os.makedirs(os.path.join(self.main, ".github", "scripts"))
        shutil.copytree(os.path.join(ROOT, ".githooks"), os.path.join(self.main, ".githooks"))
        for script in ("landing.py", "build_queue.py", "check_sizes.py"):
            shutil.copy(os.path.join(ROOT, ".github", "scripts", script), os.path.join(self.main, ".github", "scripts"))
        self.write(os.path.join(self.main, "gradlew"), WRAPPER)
        self.write(os.path.join(self.main, ".githooks", "verify"),
                   "#!/bin/sh\n. .githooks/lib.sh\ngradle_queued \"$(git symbolic-ref --short HEAD)\"\n")
        self.environment = {
            **{name: value for name, value in os.environ.items() if not name.startswith(("GIT_", "CAMPFIRE_"))},
            "LOG": self.log, "HOLD": self.hold, "CAMPFIRE_QUEUE_POLL": "0.05",
            "GIT_AUTHOR_NAME": "a", "GIT_AUTHOR_EMAIL": "a@a", "GIT_COMMITTER_NAME": "a", "GIT_COMMITTER_EMAIL": "a@a",
        }
        self.git("init", "-q", "-b", "main")
        self.git("config", "core.hooksPath", "none")
        self.git("add", ".")
        self.git("commit", "-q", "-m", "base")

    def write(self, path, text):
        with open(path, "w", encoding="utf-8") as file:
            file.write(text)
        os.chmod(path, 0o755)

    def git(self, *arguments, folder=None):
        return subprocess.run(["git", *arguments], cwd=folder or self.main, env=self.environment, check=True,
                              capture_output=True, text=True).stdout

    def branch(self, name):
        """A worktree whose branch adds a text, which lands unread but not unchecked."""
        folder = os.path.join(self.folder, name)
        self.git("worktree", "add", "-q", "-b", name, folder)
        self.write(os.path.join(folder, f"{name}.txt"), name)
        self.git("add", ".", folder=folder)
        self.git("commit", "-q", "-m", name, folder=folder)
        return folder

    def start(self, folder, *command):
        process = subprocess.Popen(command, cwd=folder, env=self.environment, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        self.addCleanup(process.wait)
        self.addCleanup(process.kill)
        return process

    def held(self, name):
        self.write(f"{self.hold}-{name}", "")

    def let_go(self, name):
        os.remove(f"{self.hold}-{name}")

    def lines(self):
        try:
            with open(self.log, encoding="utf-8") as file:
                return file.read().splitlines()
        except FileNotFoundError:
            return []

    def wait_for(self, line):
        end = time.monotonic() + 20
        while line not in self.lines():
            self.assertLess(time.monotonic(), end, f"never saw '{line}' in {self.lines()}")
            time.sleep(0.02)

    def unit_tests(self, *files):
        return subprocess.run(["sh", "-c", '. .githooks/lib.sh; unit_test_tasks "$1"', "sh", "\n".join(files)], cwd=ROOT,
                              check=True, capture_output=True, text=True).stdout.split()

    def test_a_commit_tests_the_modules_it_changes(self):
        app = ":app:desktop:compileKotlin"
        self.assertEqual([app, ":data:model:desktopTest", ":presentation:music:desktopTest"], self.unit_tests(
            "presentation/music/src/commonMain/kotlin/A.kt", "data/model/src/commonMain/kotlin/A.kt",
            "data/model/src/commonTest/kotlin/ATest.kt", "data/model/build.gradle.kts"))
        self.assertEqual([app], self.unit_tests("app/android/src/main/kotlin/A.kt", "tools/screenshots/src/test/kotlin/ATest.kt"))

    def test_a_commit_outside_every_module_tests_them_all(self):
        for file in ("gradle.properties", "gradle/libs.versions.toml", "gradle/build-logic/src/main/kotlin/A.kt", "gone/src/A.kt"):
            self.assertEqual(["desktopTest"], self.unit_tests("data/model/src/commonMain/kotlin/A.kt", file), file)

    def test_a_landing_waits_for_one_build_and_goes_before_those_in_line(self):
        for name in ("one", "two", "three", "work"):
            self.held(name)
        work = self.branch("work")
        self.start(self.main, ".githooks/gradle", "one")
        self.wait_for("start one")
        self.start(self.main, ".githooks/gradle", "two")
        self.wait_for("start two")
        landing = self.start(work, ".githooks/land")
        # Its rebase and its first look at the reads come before it takes the lock.
        time.sleep(2)
        self.start(self.main, ".githooks/gradle", "three")
        time.sleep(0.5)
        self.assertEqual(["start one", "start two"], self.lines())
        # The first of them, whichever slot it has: a landing never waits for a certain one.
        self.let_go("one")
        self.wait_for("start work")
        self.assertNotIn("start three", self.lines())
        self.let_go("two")
        self.wait_for("start three")
        self.let_go("work")
        self.assertEqual(0, landing.wait(20))
        self.let_go("three")

    def test_builds_go_in_the_order_they_came(self):
        for name in ("one", "two"):
            self.held(name)
            self.start(self.main, ".githooks/gradle", name)
            self.wait_for(f"start {name}")
        killed = self.start(self.main, sys.executable, ".github/scripts/build_queue.py", "build", "./gradlew", "killed")
        time.sleep(0.4)
        later = [str(number) for number in range(8)]
        for name in later:
            self.start(self.main, ".githooks/gradle", name)
            time.sleep(0.4)
        killed.kill()
        killed.wait()
        self.let_go("two")
        self.wait_for("end 7")
        self.assertEqual([f"start {name}" for name in later], [line for line in self.lines()[3:] if line.startswith("start")])
        self.let_go("one")
        self.assertEqual([], [name for name in os.listdir(os.path.join(self.main, ".git", "build-queue")) if name.startswith("build-")])

    def test_branches_land_one_after_the_other_each_checked_once(self):
        folders = {name: self.branch(name) for name in ("first", "second")}
        self.held("first")
        first = self.start(folders["first"], ".githooks/land")
        self.wait_for("start first")
        second = self.start(folders["second"], ".githooks/land")
        time.sleep(0.5)
        self.assertNotIn("start second", self.lines())
        self.let_go("first")
        self.assertEqual([0, 0], [first.wait(20), second.wait(20)])
        self.assertEqual(["start first", "end first", "start second", "end second"], self.lines())
        self.assertEqual({"first", "second", "base"}, set(self.git("log", "--format=%s", "main").split()))
        with open(os.path.join(self.main, ".git", "landing-log"), encoding="utf-8") as file:
            self.assertEqual([["1", "first"], ["1", "second"]], [line.split()[2:] for line in file])

    def test_scripts_land_on_their_own_tests_without_a_build(self):
        work = self.branch("work")
        self.git("rm", "-q", "work.txt", folder=work)
        scripts = os.path.join(work, ".github", "scripts")
        self.write(os.path.join(scripts, "test_it.py"), "import unittest\nclass T(unittest.TestCase):\n    def test(self): self.fail()\n")
        self.git("add", ".", folder=work)
        self.git("commit", "-q", "-m", "broken", folder=work)
        self.assertNotEqual(0, self.start(work, ".githooks/land").wait(20))
        self.write(os.path.join(scripts, "test_it.py"), "import unittest\nclass T(unittest.TestCase):\n    def test(self): pass\n")
        self.git("commit", "-q", "-am", "mended", folder=work)
        self.assertEqual(0, self.start(work, ".githooks/land").wait(20))
        self.assertEqual([], self.lines())

    def test_a_landing_that_was_killed_holds_up_nobody(self):
        self.held("first")
        first = self.start(self.branch("first"), ".githooks/land")
        self.wait_for("start first")
        first.kill()
        first.wait()
        second = self.start(self.branch("second"), ".githooks/land")
        # The build the first one left running keeps its slot until it ends.
        self.let_go("first")
        self.assertEqual(0, second.wait(20))

    def test_a_worktree_older_than_the_queue_builds_through_the_main_checkouts(self):
        work = self.branch("work")
        os.remove(os.path.join(work, ".github", "scripts", "build_queue.py"))
        self.assertEqual(0, self.start(work, "sh", "-c", ". .githooks/lib.sh; gradle_queued task").wait(20))
        self.assertIn("end task", self.lines())

    def test_what_a_build_leaves_running_does_not_keep_its_slot(self):
        self.write(os.path.join(self.main, "gradlew"), "#!/bin/sh\nsleep 30 &\necho $! >> \"$LOG\"\n")
        for _ in range(3):
            self.assertEqual(0, self.start(self.main, ".githooks/gradle", "task").wait(20))
        for daemon in self.lines():
            subprocess.run(["kill", daemon], check=False)

    def test_a_failed_build_fails_and_gives_its_slot_back(self):
        self.write(os.path.join(self.main, "gradlew"), "#!/bin/sh\nexit 3\n")
        self.assertEqual(3, self.start(self.main, ".githooks/gradle", "task").wait(20))
        self.write(os.path.join(self.main, "gradlew"), WRAPPER)
        self.assertEqual(0, self.start(self.main, ".githooks/gradle", "task").wait(20))


class ShellHookTest(unittest.TestCase):

    def refused(self, command, **environment):
        outside = {name: value for name, value in os.environ.items() if name != "CI"}
        result = subprocess.run(
            [sys.executable, os.path.join(ROOT, ".github", "scripts", "landing.py"), "--hook"], capture_output=True, text=True,
            input=json.dumps({"tool_input": {"command": command}}), env={**outside, **environment},
        )
        return result.returncode == 2

    def test_a_build_outside_the_queue_is_refused(self):
        for command in ("./gradlew desktopTest", "cd /a && ./gradlew test", "nohup ./gradlew test &", "A=1 ./gradlew x",
                        "ls\n./gradlew x", "sh -c './gradlew x'", "/a/b/gradlew x", "if true; then ./gradlew x; fi",
                        "(./gradlew x)", "timeout 600 ./gradlew x", "caffeinate -i ./gradlew x", "env A=1 ./gradlew x",
                        "sh ./gradlew x", "time -p ./gradlew x", '"$ROOT/gradlew" test', "JAVA_HOME=$(home -v 21) ./gradlew x",
                        "cat > a <<'E'\nb\nE\n./gradlew x"):
            self.assertTrue(self.refused(command), command)

    def test_anything_else_is_not(self):
        for command in (".githooks/gradle desktopTest", "grep gradlew README.md", "grep -rn './gradlew test' a", "git commit -m \"./gradlew x\"", "cat gradlew", "pgrep -f gradlew",
                        "sh -c '. .githooks/lib.sh; gradle_queued x'", "cat > a.md <<'E'\n./gradlew x\nE\nls",
                        "CAMPFIRE_UNQUEUED=1 ./gradlew :app:desktop:run", "cat > a <<E\ngit -C /a merge --ff-only b\nE"):
            self.assertFalse(self.refused(command), command)
        self.assertFalse(self.refused("./gradlew test", CI="true"))


if __name__ == "__main__":
    unittest.main()
