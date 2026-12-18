# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
The images App Store Connect takes only through its asset library: the iPhone Duo's screenshots, the product page's
header, and the search results image. An image is uploaded into the app's library once, and placed on each version
localization that shows it.

The library's older counterpart, the screenshot sets app_store_submission.py fills, has no type for these. Every image is
uploaded and processed before any placement changes, so a failed upload leaves the version's images as they were.
"""

import http.client
import sys
import time
import urllib.request
from pathlib import Path

import store_images
import store_listings
from app_store_signing import request
from store_http import REQUEST_ATTEMPTS, REQUEST_TIMEOUT_SECONDS, fail

# store_images.py's set -> the placement's type and group, and the category its images are uploaded in.
PLACEMENTS = {
    "IPHONE_DUO": ("APP_SCREENSHOT", "IPHONE_DUO_PROFILE", "APP_SCREENSHOTS_AND_PREVIEWS"),
    "PRODUCT_PAGE_HEADER": ("PRODUCT_PAGE_HEADER_ASSET", "DEFAULT_PROFILE", "CREATIVE_ASSETS"),
    "SEARCH_RESULTS": ("APP_STORE_SEARCH_RESULTS_ASSET", "DEFAULT_PROFILE", "CREATIVE_ASSETS"),
}
PROCESSING_TIMEOUT_SECONDS = 30 * 60
POLL_INTERVAL_SECONDS = 15


def upload_part(operation, data, name):
    """One of the upload operations App Store Connect hands out for a reserved image: raw bytes to a signed URL."""
    offset = operation["offset"]
    headers = {header["name"]: header["value"] for header in operation.get("requestHeaders") or []}
    call = urllib.request.Request(
        operation["url"], data=data[offset:offset + operation["length"]], headers=headers, method=operation["method"],
    )
    for attempt in range(1, REQUEST_ATTEMPTS + 1):
        try:
            with urllib.request.urlopen(call, timeout=REQUEST_TIMEOUT_SECONDS) as response:
                response.read()
                return
        # A part is the same bytes to the same place however often it is sent, so any failure the service or the
        # network may not repeat is tried again. The URL is signed, and never printed.
        except (OSError, http.client.HTTPException) as error:
            code = getattr(error, "code", None)
            if attempt < REQUEST_ATTEMPTS and (code is None or code == 429 or code >= 500):
                print(f"Uploading {name} failed ({code or error}), trying again in {10 * attempt} s.")
                time.sleep(10 * attempt)
                continue
            fail(f"Uploading {name} failed: {code or error}.")


def upload_image(library_id, path, category):
    """Reserves, uploads, and commits one image into the app's asset library, returning its ID."""
    path = Path(path)
    data = path.read_bytes()
    # The library keeps every earlier release's images, and refuses a reference name it already has.
    reference_name = f"{path.parent.name} {path.stem} {time.time_ns()}"
    reserved = request("POST", "/appAssetLibraryImages", {"data": {
        "type": "appAssetLibraryImages",
        "attributes": {"fileName": path.name, "fileSize": len(data), "category": category,
                       "referenceName": reference_name},
        "relationships": {"assetLibrary": {"data": {"type": "appAssetLibraries", "id": library_id}}},
    }})["data"]
    for operation in reserved["attributes"]["uploadOperations"]:
        upload_part(operation, data, path.name)
    request("PATCH", f"/appAssetLibraryImages/{reserved['id']}", {"data": {
        "type": "appAssetLibraryImages", "id": reserved["id"], "attributes": {"uploaded": True},
    }})
    return reserved["id"]


def wait_for_images(ids):
    """Returns once every image can be placed; one that was refused or is still processed at the timeout fails."""
    deadline = time.time() + PROCESSING_TIMEOUT_SECONDS
    pending = list(ids)
    while pending:
        waiting = []
        for item in pending:
            attributes = request("GET", f"/appAssetLibraryImages/{item}")["data"]["attributes"]
            if attributes["state"] == "FAILED":
                fail(f"App Store Connect could not process {attributes['fileName']}: {attributes.get('stateDetails')}.")
            if attributes["state"] in {"AWAITING_UPLOAD", "UPLOAD_COMPLETE"}:
                waiting.append(item)
        if waiting:
            if time.time() > deadline:
                fail(f"{len(waiting)} images were still being processed after {PROCESSING_TIMEOUT_SECONDS // 60} minutes.")
            print(f"{len(waiting)} of the {len(ids)} library images are still being processed.")
            sys.stdout.flush()
            time.sleep(POLL_INTERVAL_SECONDS)
        pending = waiting


def replace_placements(localization_id, kind, image_ids):
    """Empties one of a localization's placement groups, and fills it with the images in their order."""
    placement_type, group, _ = PLACEMENTS[kind]
    surface = {"appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": localization_id}}}
    for old in request("GET", f"/appStoreVersionLocalizations/{localization_id}/placements"
                              f"?filter[placementType]={placement_type}&filter[placementGroup]={group}&limit=200")["data"]:
        request("DELETE", f"/appAssetLibraryPlacements/{old['id']}", missing_ok=True)
    placed = [request("POST", "/appAssetLibraryPlacements", {"data": {
        "type": "appAssetLibraryPlacements",
        "attributes": {"placementType": placement_type, "placementGroup": group},
        "relationships": {"image": {"data": {"type": "appAssetLibraryImages", "id": image}}, **surface},
    }})["data"]["id"] for image in image_ids]
    if len(placed) > 1:
        request("POST", "/appAssetLibraryPlacementOrderingRequests", {"data": {
            "type": "appAssetLibraryPlacementOrderingRequests",
            "attributes": {"placementGroup": group},
            "relationships": {
                "orderedPlacements": {"data": [{"type": "appAssetLibraryPlacements", "id": item} for item in placed]}, **surface,
            },
        }})


def place_images(app_id, version, folder):
    """Replaces the library's images in every version localization of an app language the folder has them in."""
    items = request("GET", f"/appStoreVersions/{version['id']}/appStoreVersionLocalizations")["data"]
    by_locale = {item["attributes"]["locale"]: item["id"] for item in items}
    matched, _, _ = store_listings.match_locales(list(by_locale), store_listings.listed_languages("app-store"))
    images = {code: {kind: paths for kind, paths in store_images.images(folder, "app-store", code).items() if kind in PLACEMENTS}
              for code in set(matched.values())}
    if not any(images.values()):
        return
    library_id = request("GET", f"/apps/{app_id}/assetLibrary")["data"]["id"]
    # By language, since two locales of one show the same images.
    uploaded = {code: {kind: [upload_image(library_id, path, PLACEMENTS[kind][2]) for path in paths] for kind, paths in kinds.items()}
                for code, kinds in images.items()}
    wait_for_images([item for kinds in uploaded.values() for ids in kinds.values() for item in ids])
    for locale, code in matched.items():
        for kind, ids in uploaded[code].items():
            replace_placements(by_locale[locale], kind, ids)
        print(f"{locale}: {', '.join(f'{len(ids)} {kind}' for kind, ids in uploaded[code].items())}.")
