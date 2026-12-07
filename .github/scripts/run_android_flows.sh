# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Drives the Android release build that start_android_release_build.sh started (installed again where the device lacks
# it) through three flows a user takes in the first minutes, for tests.yml: the first launch and a second start, two song
# files opened with the app (the second while the first is open), and a song typed in the editor. The flows are
# Maestro's (.github/flows, the same ones run_ios_flows.sh runs), which finds what it taps by what the app tells the
# screen readers; the files are handed over between them as a file manager hands one over, a VIEW intent naming a
# MediaStore document with a read grant. The app's data is cleared first, so that the first launch is one. Every wait is
# for a condition, bounded; a failure prints what the screen holds, and after every flow the crash buffer has to be
# empty.
#
#     MAESTRO=<maestro binary> bash .github/scripts/run_android_flows.sh APK [DEBUG_OUTPUT]
#
# ANDROID_SERIAL picks one of several devices, as for adb. DEBUG_OUTPUT gets Maestro's screenshots and hierarchies of a
# failed step, for the workflow to keep.

MAESTRO="${MAESTRO:-maestro}"
APK="$1"
DEBUG_OUTPUT="${2:-$(mktemp -d)}"
PACKAGE=com.pandulapeter.campfire
ACTIVITY="$PACKAGE/.CampfireMainActivity"
FLOWS="$(dirname "$0")/../flows"
FIXTURES="$(dirname "$0")/../../tools/screenshots/src/test/resources/songs"
FIRST_SONG=campfire_tests-a_new_song.cho
SECOND_SONG=campfire_tests-the_long_road_north.cho
# Maestro reports runs to its makers unless told not to.
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

fail() {
  echo "::error::The Android release build failed a flow: $1."
  echo "--- the screen ---"
  adb exec-out uiautomator dump /dev/tty 2> /dev/null | grep -o 'text="[^"]\+"\|content-desc="[^"]\+"'
  echo "--- crashes ---"
  adb logcat -b crash -d
  echo "--- the app's log ---"
  adb logcat -d --pid="$(adb shell pidof "$PACKAGE" | tr -d '\r')" 2> /dev/null | tail -n 100
  exit 1
}

# Runs the flows named, then fails where Maestro did, or where anything crashed meanwhile. The device is named, since
# Maestro would otherwise take any device it finds, a booted iOS simulator too.
flow() {
  local name="$1"
  shift
  "$MAESTRO" --device "$DEVICE" test --platform android --no-ansi --debug-output "$DEBUG_OUTPUT/$name" "$@" || \
    fail "$name (Maestro, above)"
  [ -z "$(adb logcat -b crash -d)" ] && echo "Passed: $name." || fail "$name (a crash)"
}

# Copies a fixture into Downloads, where the media scanner indexes it, and keeps its MediaStore document's address in URI.
publish() {
  local id
  adb push "$FIXTURES/$1" "/sdcard/Download/$1" > /dev/null || fail "pushing $1"
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Download/$1" > /dev/null
  for _ in $(seq 60); do
    id=$(adb shell content query --uri content://media/external/file --projection _id --where "_display_name=\\'$1\\'" | \
      sed -n 's/.*_id=\([0-9]*\).*/\1/p' | head -n 1)
    [ -n "$id" ] && break
    sleep 1
  done
  [ -n "$id" ] || fail "indexing $1 (not in MediaStore in a minute)"
  URI="content://media/external/file/$id"
}

open_file() {
  adb shell am start -a android.intent.action.VIEW -d "$1" --grant-read-uri-permission \
    --ez com.pandulapeter.campfire.NO_UPDATE_CHECK true -n "$ACTIVITY" > /dev/null || \
    fail "opening $1"
}

if [ ! -f "$APK" ] || [ ! -d "$FLOWS" ] || [ ! -f "$FIXTURES/$FIRST_SONG" ]; then
  echo "::error::No APK at '$APK', or no flows or fixtures beside the script." >&2
  exit 2
fi
adb shell pm path "$PACKAGE" > /dev/null 2>&1 || adb install "$APK" > /dev/null || exit 1
DEVICE="${ANDROID_SERIAL:-$(adb get-serialno)}"
publish "$FIRST_SONG"
FIRST_URI="$URI"
publish "$SECOND_SONG"
SECOND_URI="$URI"

# The start check left the app past the onboarding with the editor's draft; a first launch needs no data at all.
adb shell am force-stop "$PACKAGE"
adb shell pm clear "$PACKAGE" > /dev/null || fail "clearing the app's data"
adb logcat -b crash -c
# The app's lines are streamed into a file for the update check's marks at the end, since logcat's own buffer does not
# keep every flow's processes to the end of the run.
mkdir -p "$DEBUG_OUTPUT"
STANDARD_OUTPUT="$DEBUG_OUTPUT/standard_output.log"
adb logcat -v threadtime -s System.out > "$STANDARD_OUTPUT" &
STREAM=$!
trap 'kill "$STREAM" 2> /dev/null' EXIT
flow first_launch "$FLOWS/first_launch.yaml"

open_file "$FIRST_URI"
flow open_first "$FLOWS/open_first.yaml"
open_file "$SECOND_URI"
flow open_second "$FLOWS/open_second.yaml"

flow editor "$FLOWS/editor.yaml"
# Every process the flows started was marked as automated (ui/update/CLAUDE.md): first_launch starts two, open_second
# and editor one each.
kill "$STREAM"
python3 "$(dirname "$0")/marked_launches.py" --by-pid --at-least 4 < "$STANDARD_OUTPUT" || fail "the update check's mark (above)"
echo "The Android release build passed every flow."
