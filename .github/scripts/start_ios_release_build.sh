# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Starts the iOS release build (the Release configuration, built for the simulator without signing) on a simulator, for
# tests.yml. The release framework is Kotlin/Native compiled with its optimizations on, which the tests and the debug
# framework never are, and what they break (a devirtualized call, an object frozen or initialized out of order) fails
# only once the app runs. So the app is installed fresh and started as a first run (the demo library imported, which
# reaches serialization, Koin, the file storage, and the ChordPro parser), then started again past the onboarding, which
# refuses links, and taken through every app link the quick actions and the widgets open, and once more by a link; after
# each step the process has to be alive, and neither the app's own crash marker (`campfire.crash`, written by the
# process log for an exception nobody caught) nor a crash report of the system may be there; at the end the app's log
# may name no exception. The app has to be signed to run locally (ad hoc), so that its entitlements, the Keychain's
# and the App Group's, are there: unsigned, reading the sync credentials fails and is logged.
#
#     bash .github/scripts/start_ios_release_build.sh APP [DEVICE]
#
# APP is the built Campfire.app; DEVICE a simulator's name or UDID, booted here when it is not (the newest iPhone the
# installed runtime offers when it is left out).

APP="$1"
DEVICE="$2"
BUNDLE_ID=com.pandulapeter.campfire
SONG=traditional_american-house_of_the_rising_sun
SETLIST_SONG=getting_started/traditional_american-home_on_the_range_my_western_home
if [ ! -d "$APP" ]; then
  echo "::error::No app at '$APP'." >&2
  exit 2
fi
if [ -z "$DEVICE" ]; then
  DEVICE=$(xcrun simctl list devices available | sed -n 's/^ *\(iPhone[^(]*\) (\([0-9A-F-]*\)).*/\2/p' | tail -n 1)
  [ -n "$DEVICE" ] || { echo "::error::No iPhone simulator is available." >&2; exit 2; }
fi
REPORTS="$HOME/Library/Logs/DiagnosticReports"
MARKER=$(mktemp)

xcrun simctl bootstatus "$DEVICE" -b > /dev/null || exit 1
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
xcrun simctl uninstall "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
xcrun simctl install "$DEVICE" "$APP" || exit 1
DATA=$(xcrun simctl get_app_container "$DEVICE" "$BUNDLE_ID" data) || exit 1
LOG="$DATA/Library/Caches/campfire.log"
PREFERENCES="$DATA/Library/Application Support/preferences/preferences.json"

# launchctl inside the simulator names the app's process by its bundle ID; the PID column is "-" once it has ended.
pid() {
  xcrun simctl spawn "$DEVICE" launchctl list 2> /dev/null | awk -v job="UIKitApplication:$BUNDLE_ID[" \
    'index($3, job) == 1 && $1 != "-" { print $1 }'
}

fail() {
  echo "::error::The iOS release build did not survive: $1."
  cat "$DATA/Library/Caches/campfire.crash" 2> /dev/null
  find "$REPORTS" -name 'Campfire*' -newer "$MARKER" -exec cat {} \; 2> /dev/null | head -n 200
  echo "--- campfire.log ---"
  tail -n 200 "$LOG" 2> /dev/null
  exit 1
}

# Waits for the step to settle, then fails it when the app died or anything crashed meanwhile.
check() {
  sleep "${2:-5}"
  [ -e "$DATA/Library/Caches/campfire.crash" ] && fail "$1 (an exception nobody caught)"
  [ -n "$(find "$REPORTS" -name 'Campfire*' -newer "$MARKER" 2> /dev/null)" ] && fail "$1 (a crash report)"
  [ -n "$(pid)" ] || fail "$1 (the process is gone)"
  echo "Survived: $1."
}

open_link() {
  xcrun simctl openurl "$DEVICE" "campfire://$1" || fail "campfire://$1 (not opened)"
  check "campfire://$1"
}

xcrun simctl launch "$DEVICE" "$BUNDLE_ID" > /dev/null || exit 1
for _ in $(seq 60); do
  ls "$DATA/Documents/library/songs/"*.cho > /dev/null 2>&1 && [ -f "$PREFERENCES" ] && break
  [ -n "$(pid)" ] || break
  sleep 1
done
ls "$DATA/Documents/library/songs/"*.cho > /dev/null 2>&1 || fail "the first launch (no demo library in a minute)"
check "the first launch" 10

# The onboarding refuses links and cannot be skipped without a tap, so it is marked done in the preferences it is owed by,
# as Skip would, while the app is not running.
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" || exit 1
python3 - "$PREFERENCES" << 'PYTHON' || fail "the onboarding's preference (not found)"
import json, sys
with open(sys.argv[1], encoding="utf-8") as file:
    preferences = json.load(file)
if not preferences.get("isOnboardingPending"):
    sys.exit("The first run left no onboarding owed.")
preferences["isOnboardingPending"] = False
with open(sys.argv[1], "w", encoding="utf-8") as file:
    json.dump(preferences, file)
PYTHON
xcrun simctl launch "$DEVICE" "$BUNDLE_ID" > /dev/null || exit 1
check "a second launch" 10

for LINK in setlists metronome tuner chords scales settings "song/$SONG" "setlist/$SETLIST_SONG" "song/$SONG/edit"; do
  open_link "$LINK"
done

# Last, since the editor they open keeps its text over a restart and refuses every link after it.
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" || exit 1
open_link "song/$SONG"
open_link paste
open_link new
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
# An exception the app caught and logged is a failure too, as the desktop's start counts one (start_release_build.sh).
grep -q "Exception" "$LOG" && fail "the whole run (the log names an exception)"
rm -f "$MARKER"
echo "The iOS release build started and followed every link."
