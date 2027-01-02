# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2027.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Drives the iOS release build that start_ios_release_build.sh started through what a user does in the first minutes,
# for tests.yml: the first launch and a second start, a song file opened with the app and a second one shared to it
# while the first is open, and a song typed in the editor; then, on that song, what only the keyboard on iOS's screen
# can break, and a drawing, and last a song shared while the app is in the background. The flows are Maestro's
# (.github/flows, most of them the ones Android's run_android_flows.sh runs), which finds what it taps by what the app
# tells VoiceOver. The files are handed over between them as iOS hands them over: the first as an "Open with" (a copy in
# Documents/Inbox, named by the launch as the start check names its links, `-CampfireOpenLink`, since `simctl openurl`
# waits on a confirmation), the second as the share extension leaves one (a folder in the App Group's ShareInbox,
# announced by its Darwin notification). The app is installed afresh first, so that the first launch is one. Every wait
# is for a condition, bounded; a failure prints the app's log and keeps what the simulator showed, and after every flow
# neither the app's crash marker nor a crash report of the system may be there. Where Maestro lost its own driver instead
# (XCTest ends it when the simulator is too busy to tell it that the app it killed is gone), everything runs once more from
# the fresh install, since a flow cannot start again from its middle; CAMPFIRE_FLOWS_AGAIN marks that second run.
#
#     MAESTRO=<maestro binary> bash .github/scripts/run_ios_flows.sh APP [DEVICE] [DEBUG_OUTPUT]
#
# APP is the built Campfire.app; DEVICE a simulator's name or UDID (the booted iPhone when left out, which the start
# check boots); DEBUG_OUTPUT gets Maestro's screenshots and hierarchies of a failed step, for the workflow to keep.

APP="$1"
DEVICE="$2"
DEBUG_OUTPUT="${3:-$(mktemp -d)}"
BUNDLE_ID=com.pandulapeter.campfire
FLOWS="$(dirname "$0")/../flows"
FIXTURES="$(dirname "$0")/../../tools/screenshots/src/test/resources/songs"
FIRST_SONG=campfire_tests-a_new_song.cho
SECOND_SONG=campfire_tests-the_long_road_north.cho
THIRD_SONG=campfire_tests-the_lighthouse_keeper.cho
REPORTS="$HOME/Library/Logs/DiagnosticReports"
# Maestro reports runs to its makers unless told not to.
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true
MAESTRO="${MAESTRO:-maestro}"
if [ ! -d "$APP" ] || [ ! -d "$FLOWS" ] || [ ! -f "$FIXTURES/$FIRST_SONG" ]; then
  echo "::error::No app at '$APP', or no flows or fixtures beside the script." >&2
  exit 2
fi
if [ -z "$DEVICE" ]; then
  DEVICE=$(xcrun simctl list devices booted | grep -v "iPhone Duo" | sed -n 's/^ *iPhone[^(]* (\([0-9A-F-]*\)).*/\1/p' | head -n 1)
  [ -n "$DEVICE" ] || { echo "::error::No iPhone simulator is booted." >&2; exit 2; }
fi
MARKER=$(mktemp)
mkdir -p "$DEBUG_OUTPUT"

fail() {
  echo "::error::The iOS release build failed a flow: $1."
  xcrun simctl io "$DEVICE" screenshot "$DEBUG_OUTPUT/failure.png" > /dev/null 2>&1
  cat "$DATA/Library/Caches/campfire.crash" 2> /dev/null
  find "$REPORTS" -name 'Campfire*' -newer "$MARKER" -exec cat {} \; 2> /dev/null | head -n 200
  echo "--- campfire.log ---"
  tail -n 200 "$DATA/Library/Caches/campfire.log" 2> /dev/null
  exit 1
}

# Fails the flow $1 where the app crashed meanwhile.
check_crashes() {
  [ -e "$DATA/Library/Caches/campfire.crash" ] && fail "$1 (an exception nobody caught)"
  [ -n "$(find "$REPORTS" -name 'Campfire*' -newer "$MARKER" 2> /dev/null)" ] && fail "$1 (a crash report)"
}

# Runs the flows named, then fails where Maestro did, or where anything crashed meanwhile. Maestro does not exit once an
# exception ended its main thread, so it is stopped then, with the xcodebuild it started.
flow() {
  local name="$1" output="$DEBUG_OUTPUT/$1.log" maestro children verdict
  shift
  "$MAESTRO" --device "$DEVICE" test --platform ios --no-ansi --debug-output "$DEBUG_OUTPUT/$name" "$@" > "$output" 2>&1 &
  maestro=$!
  while kill -0 "$maestro" 2> /dev/null; do
    if grep -q '^Exception in thread "main"' "$output"; then
      # Maestro first, which might otherwise end by itself, and well, once its children are gone.
      children=$(pgrep -P "$maestro")
      kill -9 "$maestro" 2> /dev/null
      [ -n "$children" ] && kill $children 2> /dev/null
      break
    fi
    sleep 1
  done
  wait "$maestro" 2> /dev/null
  verdict=$?
  cat "$output"
  if [ "$verdict" != 0 ] && grep -q "Device became unreachable" "$output"; then
    # The system takes a few seconds to write a report.
    sleep 10
    check_crashes "$name"
    [ -n "$CAMPFIRE_FLOWS_AGAIN" ] && fail "$name (Maestro lost its driver, twice)"
    echo "::warning::Maestro lost its driver in $name, with no crash of the app: every flow runs once more."
    rm -f "$MARKER"
    CAMPFIRE_FLOWS_AGAIN=1 exec bash "$0" "$APP" "$DEVICE" "$DEBUG_OUTPUT/again"
  fi
  [ "$verdict" = 0 ] || fail "$name (Maestro, above)"
  check_crashes "$name"
  echo "Passed: $name."
}

# Leaves the song $1 in the App Group as the share extension does (ShareInboxWriter.swift): the folder renamed from its
# .partial name once complete, kept in SHARE.
leave_share() {
  SHARE="$SHARED/ShareInbox/$(date -u +%Y%m%dT%H%M%S000Z)-$(uuidgen)"
  mkdir -p "$SHARE.partial/files/0" || exit 1
  cp "$FIXTURES/$1" "$SHARE.partial/files/0/" || exit 1
  printf '{"version":1,"files":["files/0/%s"]}' "$1" > "$SHARE.partial/share.json" || exit 1
  mv "$SHARE.partial" "$SHARE" || exit 1
}

# The extension's word that a share is there, which an app in front drains the inbox on.
announce_share() {
  xcrun simctl spawn "$DEVICE" notifyutil -p "$GROUP.share-inbox" || fail "announcing the share"
}

xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
xcrun simctl uninstall "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
xcrun simctl install "$DEVICE" "$APP" || exit 1
DATA=$(xcrun simctl get_app_container "$DEVICE" "$BUNDLE_ID" data) || exit 1
GROUP=$(plutil -extract CampfireAppGroup raw "$APP/Info.plist") || exit 1
SHARED=$(xcrun simctl get_app_container "$DEVICE" "$BUNDLE_ID" "$GROUP") || exit 1

flow first_launch "$FLOWS/first_launch.yaml"

# Opened with the app, which starts it: iOS's copy of the file lands in Documents/Inbox first.
mkdir -p "$DATA/Documents/Inbox"
cp "$FIXTURES/$FIRST_SONG" "$DATA/Documents/Inbox/" || exit 1
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1
xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -CampfireNoUpdateCheck YES -CampfireOpenLink "file://$DATA/Documents/Inbox/$FIRST_SONG" > /dev/null || \
  fail "opening $FIRST_SONG (not launched)"
flow open_first "$FLOWS/open_first.yaml"

# Shared while the first is open.
leave_share "$SECOND_SONG"
announce_share
flow open_second "$FLOWS/open_second.yaml"

flow editor "$FLOWS/editor.yaml"
flow typed_song "$FLOWS/join_line.yaml" "$FLOWS/delete_brackets.yaml" "$FLOWS/draw.yaml"

# Shared a moment after the app was left, before iOS suspends it: it still hears of the share, and iOS ends an app it
# suspends while that reads the App Group's files, so the share has to wait for the app to come back. Reading the inbox
# would show in a folder without a manifest, which goes as it is read, a real share's only once it is imported. That the
# app has been left shows in its clearing Documents/Inbox.
mkdir -p "$DATA/Documents/Inbox" || exit 1
LEFT="$DATA/Documents/Inbox/left.txt"
touch "$LEFT" || exit 1
xcrun simctl launch "$DEVICE" com.apple.Preferences > /dev/null || fail "leaving the app"
for _ in $(seq 100); do
  [ -e "$LEFT" ] || break
  sleep 0.1
done
[ -e "$LEFT" ] && fail "leaving the app (Documents/Inbox not cleared in ten seconds)"
UNFINISHED="$SHARED/ShareInbox/20000101T000000000Z-$(uuidgen)"
mkdir -p "$UNFINISHED" || exit 1
leave_share "$THIRD_SONG"
announce_share
# Nothing says that the share was left alone, so what must not happen is given time to.
sleep 3
[ -d "$UNFINISHED" ] && [ -d "$SHARE" ] || fail "a share in the background (read before the app was back)"
xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -CampfireNoUpdateCheck YES > /dev/null || fail "coming back to the app"
flow open_shared "$FLOWS/open_shared.yaml"
[ -d "$UNFINISHED" ] && fail "a share in the background (the inbox was not read once the app was back)"
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
# Every process the flows started was marked as automated (ui/update/CLAUDE.md), Maestro's through its launch arguments.
cat "$DATA/Library/Caches/campfire.log.1" "$DATA/Library/Caches/campfire.log" 2> /dev/null |
  python3 "$(dirname "$0")/marked_launches.py" --at-least 7 || fail "the update check's mark (above)"
rm -f "$MARKER"
echo "The iOS release build passed every flow."
