# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Fails where a store is still busy with another version, since it takes one at a time. Asked in a step of its own before
anything is built or submitted, whose name release_outcome.py knows: a release that fails there is tried again for a day.

    store_takes_version.py <IOS | MAC_OS | WINDOWS> <bundle identifier or package identity name> <version>

Reads the same environment as app_store_signing.py, or for WINDOWS as microsoft_store_submission.py.
"""

import sys

import app_store_submission
import microsoft_store_submission
from store_http import fail


def version_in_the_way(platform, identifier, version):
    """The other version the store is busy with and its state, as text, or None where it takes this one."""
    if platform == "WINDOWS":
        app = microsoft_store_submission.find_app(identifier)
        if microsoft_store_submission.is_published(app, version):
            return None
        pending = microsoft_store_submission.pending_submission(app)
        # A draft, or a submission that failed, is microsoft_store_submission.py's to amend or to refuse: waiting changes neither.
        if pending is None or pending.get("status") not in microsoft_store_submission.SUBMITTED_STATES | {"CommitStarted"}:
            return None
        versions = microsoft_store_submission.package_versions(pending)
        return None if version in versions else f"{', '.join(sorted(versions)) or 'no package'} ({pending['status']})"
    app = app_store_submission.find_app(identifier)
    awaiting = [item["attributes"] for item in app_store_submission.awaiting_versions(app["id"], platform)]
    if not awaiting or any(attributes["versionString"] == version for attributes in awaiting):
        return None
    return f"{awaiting[0]['versionString']} ({awaiting[0]['appStoreState']})"


def main(platform, identifier, version):
    other = version_in_the_way(platform, identifier, version)
    if other is not None:
        fail(f"The store is still busy with {other} and takes one version at a time, so {version} has to wait. A release is "
             "tried again for a day; after that, or for a hand dispatch, run this again once the store is free.")
    print(f"The store takes version {version}.")


if __name__ == "__main__":
    if len(sys.argv) != 4 or sys.argv[1] not in {"IOS", "MAC_OS", "WINDOWS"}:
        sys.exit(__doc__.strip().split("\n\n")[1].strip())
    main(*sys.argv[1:])
