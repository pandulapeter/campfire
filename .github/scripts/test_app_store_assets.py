# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import tempfile
import unittest
from pathlib import Path
from unittest import mock

import app_store_assets
import store_listings


class PlaceImagesTest(unittest.TestCase):

    def place(self, state="PREPARE_FOR_SUBMISSION"):
        calls, ids = [], iter(range(1, 100))

        def request(method, path, body=None, missing_ok=False, conflict_ok=False):
            calls.append((method, path, body))
            if path.endswith("/appStoreVersionLocalizations"):
                return {"data": [{"id": f"v-{locale}", "attributes": {"locale": locale}} for locale in ("es-ES", "es-MX", "fr-FR")]}
            if path.endswith("/assetLibrary"):
                return {"data": {"id": "library"}}
            if method == "GET" and "/placements?" in path:
                return {"data": [{"id": f"old-{path.split('/')[2]}"}]}
            if method == "GET":
                return {"data": {"attributes": {"state": state, "fileName": "a.png"}}}
            if method == "POST":
                return {"data": {"id": f"n{next(ids)}", "attributes": {"uploadOperations": []}}}
            return None

        with tempfile.TemporaryDirectory() as folder:
            spanish = Path(folder, "app-store", "es")
            spanish.mkdir(parents=True)
            for name in ("iphone-1.png", "iphone-duo-1.png", "iphone-duo-2.png", "header.png"):
                (spanish / name).write_bytes(b"png")
            with mock.patch.object(app_store_assets, "request", request), \
                    mock.patch.object(store_listings, "app_languages", return_value=["es", "fr"]), \
                    mock.patch("builtins.print"):
                try:
                    app_store_assets.place_images("app", {"id": "version"}, folder)
                    failed = False
                except SystemExit:
                    failed = True
        return calls, failed

    def test_an_image_is_uploaded_once_and_placed_in_every_locale_of_its_language(self):
        calls, failed = self.place()
        self.assertFalse(failed)
        uploads = [body["data"]["attributes"]["fileName"] for method, path, body in calls if (method, path) == ("POST", "/appAssetLibraryImages")]
        self.assertEqual(["iphone-duo-1.png", "iphone-duo-2.png", "header.png"], uploads)
        placements = [body["data"] for method, path, body in calls if (method, path) == ("POST", "/appAssetLibraryPlacements")]
        placed = [(item["relationships"]["appStoreVersionLocalization"]["data"]["id"], item["attributes"]["placementType"],
                   item["relationships"]["image"]["data"]["id"]) for item in placements]
        one = [("APP_SCREENSHOT", "n1"), ("APP_SCREENSHOT", "n2"), ("PRODUCT_PAGE_HEADER_ASSET", "n3")]
        self.assertEqual([(locale, *item) for locale in ("v-es-ES", "v-es-MX") for item in one], placed)

    def test_an_image_uploaded_again_gets_a_reference_name_of_its_own(self):
        names = [body["data"]["attributes"]["referenceName"] for calls, _ in (self.place(), self.place())
                 for method, path, body in calls if (method, path) == ("POST", "/appAssetLibraryImages")]
        self.assertEqual(6, len(set(names)))

    def test_the_old_placements_go_only_after_every_image_is_processed(self):
        calls, _ = self.place()
        first_delete = next(index for index, (method, _, _) in enumerate(calls) if method == "DELETE")
        self.assertGreater(first_delete, max(index for index, (method, path, _) in enumerate(calls) if path.startswith("/appAssetLibraryImages")))

    def test_a_refused_image_leaves_the_placements_as_they_were(self):
        calls, failed = self.place(state="FAILED")
        self.assertTrue(failed)
        self.assertFalse(any(method == "DELETE" for method, _, _ in calls))


if __name__ == "__main__":
    unittest.main()
