# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import os
import unittest
from unittest import mock

import app_store_submission
import microsoft_store_submission
import store_takes_version


class StoreTakesVersionTest(unittest.TestCase):

    def takes(self, platform, version):
        try:
            with mock.patch("builtins.print"):
                store_takes_version.main(platform, "Campfire", version)
        except SystemExit:
            return False
        return True

    def apple_takes(self, *listed):
        versions = [{"attributes": {"versionString": version, "appStoreState": state}} for version, state in listed]
        with mock.patch.object(app_store_submission, "find_app", return_value={"id": "app"}), \
                mock.patch.object(app_store_submission, "request", return_value={"data": versions}):
            return self.takes("IOS", "2.0.0")

    def microsoft_takes(self, pending=None, published="1.0.0.0", event="release"):
        submissions = {"s0": {"status": "Published", "applicationPackages": [{"version": published}]}}
        app = {"id": "app", "packageIdentityName": "Campfire", "lastPublishedApplicationSubmission": {"id": "s0"}}
        if pending:
            version, status = pending
            submissions["s1"] = {"status": status, "applicationPackages": [{"version": version}]}
            app["pendingApplicationSubmission"] = {"id": "s1"}

        def request(method, url, body=None):
            return {"value": [app]} if url.startswith("/applications?") else submissions[url.rsplit("/", 1)[1]]

        with mock.patch.object(microsoft_store_submission, "request", request), \
                mock.patch.dict(os.environ, {"GITHUB_EVENT_NAME": event}):
            return self.takes("WINDOWS", "2.0.0.0")

    def test_apple_takes_no_version_while_another_is_in_review(self):
        self.assertFalse(self.apple_takes(("1.0.0", "IN_REVIEW")))

    def test_apple_takes_a_version_already_in_review_or_with_nothing_in_review(self):
        self.assertTrue(self.apple_takes(("2.0.0", "IN_REVIEW")))
        self.assertTrue(self.apple_takes(("1.0.0", "READY_FOR_SALE"), ("2.0.0", "PREPARE_FOR_SUBMISSION")))

    def test_microsoft_takes_no_version_while_another_is_in_certification(self):
        for status in ["Certification", "CommitStarted"]:
            self.assertFalse(self.microsoft_takes(("1.5.0.0", status)))

    def test_microsoft_takes_a_version_already_in_certification_or_with_nothing_in_it(self):
        self.assertTrue(self.microsoft_takes(("2.0.0.0", "Certification")))
        self.assertTrue(self.microsoft_takes())

    def test_a_published_release_does_not_wait_for_a_later_one(self):
        self.assertTrue(self.microsoft_takes(("3.0.0.0", "Certification"), published="2.0.0.0"))
        self.assertFalse(self.microsoft_takes(("3.0.0.0", "Certification"), published="2.0.0.0", event="workflow_dispatch"))

    def test_a_draft_or_a_failed_submission_is_not_waited_for(self):
        for status in ["PendingCommit", "CertificationFailed"]:
            self.assertTrue(self.microsoft_takes(("1.5.0.0", status)))


if __name__ == "__main__":
    unittest.main()
