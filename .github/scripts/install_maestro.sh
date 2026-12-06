# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Installs Maestro, which drives the release builds' flows on Android and iOS (run_android_flows.sh,
# run_ios_flows.sh), for tests.yml: a pinned release, checked against its SHA-256 before it is unpacked, rather than the
# install script Maestro offers, which takes the newest. A bump takes the new digest from the release's
# checksums_sha256.txt. Needs Java 17 or later, which setup-jdk installs. Writes MAESTRO, the binary, into $GITHUB_ENV.
#
#     bash .github/scripts/install_maestro.sh [FOLDER]

VERSION=2.13.0
SHA256=ccc536679ed35e3a84b7e9e5c364f2371204c291fb331fec8c00e3e496dda5ff
FOLDER="${1:-${RUNNER_TEMP:-$(mktemp -d)}/maestro}"

mkdir -p "$FOLDER" || exit 1
for attempt in 1 2 3; do
  curl --fail --silent --show-error --location --output "$FOLDER/maestro.zip" \
    "https://github.com/mobile-dev-inc/maestro/releases/download/cli-$VERSION/maestro.zip" && break
  echo "::warning::Maestro's download failed (attempt $attempt)."
  [ "$attempt" = 3 ] && exit 1
  sleep 30
done
CHECK="sha256sum"
command -v sha256sum > /dev/null || CHECK="shasum -a 256"
echo "$SHA256  $FOLDER/maestro.zip" | $CHECK -c - > /dev/null || {
  echo "::error::Maestro $VERSION's download does not match its SHA-256."
  exit 1
}
unzip -q -o "$FOLDER/maestro.zip" -d "$FOLDER" || exit 1
rm "$FOLDER/maestro.zip"
echo "MAESTRO=$FOLDER/maestro/bin/maestro" >> "${GITHUB_ENV:-/dev/null}"
echo "Maestro $VERSION is in $FOLDER/maestro."
