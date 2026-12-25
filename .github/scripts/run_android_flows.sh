# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Drives the Android release build that start_android_release_build.sh started (installed again where the device lacks
# it) through what a user does in the first minutes, for tests.yml: the first launch and a second start, two song files
# opened with the app (the second while the first is open), and a song typed in the editor; then, on that song, what only
# the platform's own clipboard, keyboard, and rotation can break, a drawing, and a song with a picture saved as a PDF.
# The flows are Maestro's (.github/flows, most of them the ones run_ios_flows.sh runs), which finds what it taps by what
# the app tells the screen readers; the files are handed over between them as a file manager hands one over, a VIEW
# intent naming a MediaStore document with a read grant. The app's data is cleared first, so that the first launch is
# one. Every wait is for a condition, bounded; a failure prints what the screen holds, and after every flow the crash
# buffer has to be empty.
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

# Copies the file at $1 into Downloads, where the media scanner indexes it, and keeps its MediaStore document's address in
# URI.
publish() {
  local id name
  name=$(basename "$1")
  adb push "$1" "/sdcard/Download/$name" > /dev/null || fail "pushing $name"
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Download/$name" > /dev/null
  for _ in $(seq 60); do
    id=$(adb shell content query --uri content://media/external/file --projection _id --where "_display_name=\\'$name\\'" | \
      sed -n 's/.*_id=\([0-9]*\).*/\1/p' | head -n 1)
    [ -n "$id" ] && break
    sleep 1
  done
  [ -n "$id" ] || fail "indexing $name (not in MediaStore in a minute)"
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
publish "$FIXTURES/$FIRST_SONG"
FIRST_URI="$URI"
publish "$FIXTURES/$SECOND_SONG"
SECOND_URI="$URI"
# An archive as the app exports one: a song and the picture it names by its content, in images/. The picture is a plain
# square, as large as a photograph would be drawn.
PICTURED=$(mktemp -d)/campfire_tests-the_painted_door.zip
python3 - "$PICTURED" << 'END' || fail "making the archive with a picture"
import hashlib, struct, sys, zipfile, zlib

def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

side = 200
rows = (b"\0" + b"\xff\x88\x22" * side) * side
picture = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", side, side, 8, 2, 0, 0, 0)) + \
    chunk(b"IDAT", zlib.compress(rows)) + chunk(b"IEND", b"")
name = hashlib.sha256(picture).hexdigest() + ".png"
song = "{title: The Painted Door}\n{artist: Campfire Tests}\n\n{image: " + name + "}\n\n[C]Somebody painted a [G]door on the wall\n"
with zipfile.ZipFile(sys.argv[1], "w") as archive:
    archive.writestr("campfire_tests-the_painted_door.cho", song)
    archive.writestr("images/" + name, picture)
END
publish "$PICTURED"
PICTURED_URI="$URI"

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
# An emulator with a hardware keyboard would keep the one on the screen away, which turning the phone is about.
adb shell settings put secure show_ime_with_hard_keyboard 1
flow typed_song "$FLOWS/copy_words.yaml" "$FLOWS/turn_while_typing.yaml" "$FLOWS/draw.yaml"

adb shell am force-stop "$PACKAGE"
open_file "$PICTURED_URI"
flow save_pdf "$FLOWS/save_pdf.yaml"
# Every process the flows started was marked as automated (ui/update/CLAUDE.md): first_launch and draw start two each,
# the others but open_first one each.
kill "$STREAM"
python3 "$(dirname "$0")/marked_launches.py" --by-pid --at-least 9 < "$STANDARD_OUTPUT" || fail "the update check's mark (above)"
echo "The Android release build passed every flow."
