# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import json
import os
import unittest
from unittest import mock

from passed_tests import main


def printed(results, *stores):
    needs = {job: {"result": result, "outputs": {}} for job, result in results.items()}
    output = io.StringIO()
    with mock.patch.dict(os.environ, {"RESULTS": json.dumps(needs)}), \
            contextlib.redirect_stdout(output), contextlib.redirect_stderr(io.StringIO()):
        main(stores)
    return output.getvalue().split()


class PassedTestsTest(unittest.TestCase):

    def test_a_failure_holds_back_only_the_stores_that_wait_for_it(self):
        results = {"test": "success", "test-android": "success", "test-windows": "failure"}
        self.assertEqual(["android=true", "windows=false"],
                         printed(results, "android=test,test-android", "windows=test,test-windows"))

    def test_a_later_try_stands_for_a_job_that_got_no_runner(self):
        self.assertEqual(["macos=true"], printed({"test-macos": "abandoned", "test-macos-again": "success"}, "macos=test-macos"))
        self.assertEqual(["macos=true"], printed(
            {"test-macos": "abandoned", "test-macos-again": "abandoned", "test-macos-third": "success"}, "macos=test-macos"))

    def test_a_skipped_or_missing_job_has_not_passed(self):
        self.assertEqual(["ios=false"], printed({"compile-ios": "skipped", "compile-ios-again": "skipped"}, "ios=compile-ios"))
        self.assertEqual(["ios=false"], printed({}, "ios=compile-ios"))


if __name__ == "__main__":
    unittest.main()
