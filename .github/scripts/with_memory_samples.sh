#!/usr/bin/env bash
# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Runs a command on a macOS runner and prints the machine's swap use and free memory once a minute while it runs, then
# the most swap seen: a standard macOS runner has 7 GB, which the iOS release link inside the Gradle daemon (its heap)
# and LLVM (beside it) may outgrow, and a build that swaps takes several times as long without saying why.
#
#     with_memory_samples.sh COMMAND [ARGUMENT...]

set -uo pipefail

swap_used_mb() {
  sysctl -n vm.swapusage | sed -E 's/.*used = ([0-9.]+)M.*/\1/'
}

PEAK_FILE=$(mktemp)
echo 0 > "$PEAK_FILE"
(
  while sleep 60; do
    used=$(swap_used_mb)
    free=$(memory_pressure -Q 2> /dev/null | sed -nE 's/.*free percentage: ([0-9]+)%.*/\1/p')
    echo "[memory] swap used ${used} MB, ${free:-?}% free"
    awk -v used="$used" '{ if (used + 0 > $1 + 0) print used; else print $1 }' "$PEAK_FILE" > "$PEAK_FILE.next"
    mv "$PEAK_FILE.next" "$PEAK_FILE"
  done
) &
SAMPLER=$!

"$@"
STATUS=$?

kill "$SAMPLER" 2> /dev/null
wait "$SAMPLER" 2> /dev/null
echo "[memory] most swap used while it ran: $(cat "$PEAK_FILE") MB"
rm -f "$PEAK_FILE"
exit "$STATUS"
