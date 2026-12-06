# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import unittest

from marked_launches import main

START = "Campfire 5.8.2 (release) started"
MARKER = "Update check: off for this launch"
TOUR = "Screen tour started."


def checked(arguments, lines):
    output = io.StringIO()
    with contextlib.redirect_stdout(output):
        status = main(arguments, io.StringIO("".join(line + "\n" for line in lines)))
    return status, output.getvalue()


def stamped(message):
    return f"[2026-12-07T10:00:00.000Z] {message}"


def logcat(pid, message):
    return f"12-07 10:00:00.123  {pid}  {pid} I System.out: {message}"


class InOrderTest(unittest.TestCase):
    def test_sessions_each_marked_pass(self):
        status, _ = checked(["--at-least", "2"], [START, "Loading", MARKER, START, MARKER])
        self.assertEqual(status, 0)

    def test_a_timestamped_prefix_and_a_trailing_carriage_return_are_read_through(self):
        lines = [stamped(START) + "\r", stamped(MARKER) + "\r", stamped(START), stamped(MARKER) + "\r"]
        self.assertEqual(checked(["--at-least", "2"], lines)[0], 0)

    def test_an_unmarked_session_fails_and_is_named(self):
        status, output = checked(["--at-least", "1"], [START, MARKER, START, "Library read"])
        self.assertEqual(status, 1)
        self.assertIn("::error::", output)
        self.assertIn("session 2", output)
        self.assertNotIn("session 1", output)
        self.assertIn("-CampfireNoUpdateCheck YES", output)

    def test_the_tours_session_is_skipped(self):
        status, _ = checked(["--at-least", "2"], [START, MARKER, START, TOUR, "Screen tour passed", START, MARKER])
        self.assertEqual(status, 0)

    def test_the_tours_session_is_not_counted(self):
        self.assertEqual(checked(["--at-least", "2"], [START, MARKER, START, TOUR])[0], 1)

    def test_lines_before_the_first_start_line_are_ignored(self):
        status, _ = checked(["--at-least", "1"], ["Library read", "Sync finished", START, MARKER])
        self.assertEqual(status, 0)

    def test_fewer_sessions_than_asked_for_fail(self):
        self.assertEqual(checked(["--at-least", "2"], [START, MARKER])[0], 1)

    def test_an_empty_log_fails(self):
        self.assertEqual(checked(["--at-least", "1"], [])[0], 1)

    def test_a_start_line_with_text_before_it_is_still_found(self):
        self.assertEqual(checked(["--at-least", "1"], ["something: " + START, MARKER])[0], 0)


class ByPidTest(unittest.TestCase):
    def test_interleaved_lines_are_grouped_by_pid(self):
        lines = [
            logcat(100, START),
            logcat(200, START),
            logcat(100, "Library read"),
            logcat(200, MARKER),
            logcat(100, MARKER),
        ]
        self.assertEqual(checked(["--by-pid", "--at-least", "2"], lines)[0], 0)

    def test_an_unmarked_pid_fails_and_is_named(self):
        lines = [logcat(100, START), logcat(200, START), logcat(100, MARKER)]
        status, output = checked(["--by-pid", "--at-least", "1"], lines)
        self.assertEqual(status, 1)
        self.assertIn("PID 200", output)
        self.assertNotIn("PID 100", output)
        self.assertIn("NO_UPDATE_CHECK", output)

    def test_two_start_lines_of_one_pid_with_one_marker_pass(self):
        lines = [logcat(100, START), logcat(100, MARKER), logcat(100, START)]
        self.assertEqual(checked(["--by-pid", "--at-least", "1"], lines)[0], 0)

    def test_two_start_lines_of_one_pid_count_as_one_session(self):
        lines = [logcat(100, START), logcat(100, MARKER), logcat(100, START)]
        self.assertEqual(checked(["--by-pid", "--at-least", "2"], lines)[0], 1)

    def test_logcats_own_lines_and_pids_that_never_started_are_ignored(self):
        lines = [
            "--------- beginning of main",
            logcat(300, "Maestro driver ready"),
            logcat(100, START) + "\r",
            "--------- beginning of system",
            logcat(100, MARKER) + "\r",
        ]
        self.assertEqual(checked(["--by-pid", "--at-least", "1"], lines)[0], 0)

    def test_the_tours_pid_is_skipped(self):
        lines = [logcat(100, START), logcat(100, TOUR), logcat(200, START), logcat(200, MARKER)]
        self.assertEqual(checked(["--by-pid", "--at-least", "1"], lines)[0], 0)


if __name__ == "__main__":
    unittest.main()
