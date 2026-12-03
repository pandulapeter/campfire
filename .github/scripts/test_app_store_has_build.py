# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest
from unittest import mock

import app_store_has_build


class HasBuildTest(unittest.TestCase):

    def has_build(self, builds):
        with mock.patch.object(app_store_has_build, "find_app", return_value={"id": "app"}), \
                mock.patch.object(app_store_has_build, "request", return_value={"data": builds}) as request:
            answer = app_store_has_build.has_build("com.example", "IOS", "5.1.0", "65")
        path = request.call_args.args[1]
        self.assertIn("filter[version]=65&filter[preReleaseVersion.version]=5.1.0&filter[preReleaseVersion.platform]=IOS", path)
        return answer

    def test_only_a_build_app_store_connect_lists_is_there(self):
        self.assertTrue(self.has_build([{"id": "b"}]))
        self.assertFalse(self.has_build([]))


if __name__ == "__main__":
    unittest.main()
