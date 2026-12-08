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
# refuses links, and started once by every app link the quick actions and the widgets open, the link named by the launch
# (`-CampfireOpenLink`, which the app takes as iOS's own opening of it): `simctl openurl` first asks "Open in Campfire?",
# which nothing on a runner can answer. After each step the process has to be alive, and neither the app's own crash marker (`campfire.crash`, written by the
# process log for an exception nobody caught) nor a crash report of the system may be there; every link has to reach
# the app (its "App link opened" line in the app's log); at the end the app's log may name no exception. A runner's
# simulator can take many seconds to start, end, or hand a link to the app, so each step waits for what it expects
# (bounded) rather than for a fixed time, and a failure prints the simulator's own log of the app's last minutes. The
# app has to be signed to run locally (ad hoc), so that its entitlements, the Keychain's and the App Group's, are there:
# unsigned, reading the sync credentials fails and is logged.
#
#     bash .github/scripts/start_ios_release_build.sh APP [DEVICE]
#
# APP is the built Campfire.app; DEVICE a simulator's name or UDID, booted here when it is not (the newest iPhone of one
# screen the installed runtime offers when it is left out: not the iPhone Duo, whose two displays a screenshot has to
# choose between).

APP="$1"
DEVICE="$2"
BUNDLE_ID=com.pandulapeter.campfire
# Every launch below is marked as automated (-CampfireNoUpdateCheck YES), so that the update check sends nothing from a
# machine (ui/update/CLAUDE.md).
SONG=traditional_american-house_of_the_rising_sun
SETLIST_SONG=getting_started/traditional_american-home_on_the_range_my_western_home
if [ ! -d "$APP" ]; then
  echo "::error::No app at '$APP'." >&2
  exit 2
fi
if [ -z "$DEVICE" ]; then
  DEVICE=$(xcrun simctl list devices available | grep -v "iPhone Duo" | sed -n 's/^ *\(iPhone[^(]*\) (\([0-9A-F-]*\)).*/\2/p' | \
    tail -n 1)
  [ -n "$DEVICE" ] || { echo "::error::No iPhone simulator is available." >&2; exit 2; }
fi
REPORTS="$HOME/Library/Logs/DiagnosticReports"
MARKER=$(mktemp)

xcrun simctl bootstatus "$DEVICE" -b > /dev/null || exit 1
# A simulator booted by simctl alone has no display, so nothing drives the app's frames: Compose never composes, and the
# links, which a composed effect collects, may never be taken. Simulator.app gives the device one, as a phone has, where
# the runner's Xcode has it (inside Xcode, where Launch Services does not find it by its name); one without it goes on
# headless, saying so.
SIMULATOR_APP=$(xcode-select -p)/Applications/Simulator.app
if [ -d "$SIMULATOR_APP" ]; then
  open -a "$SIMULATOR_APP" --args -CurrentDeviceUDID "$DEVICE" || exit 1
else
  echo "::warning::No Simulator.app at $SIMULATOR_APP: the simulator runs without a display."
fi
SCREENSHOTS="${RUNNER_TEMP:-$(mktemp -d)}/ios-start-screenshots"
mkdir -p "$SCREENSHOTS"
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
xcrun simctl uninstall "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
xcrun simctl install "$DEVICE" "$APP" || exit 1
DATA=$(xcrun simctl get_app_container "$DEVICE" "$BUNDLE_ID" data) || exit 1
LOG="$DATA/Library/Caches/campfire.log"
PREFERENCES="$DATA/Library/Application Support/preferences/preferences.json"
DRAFT="$DATA/Library/Application Support/preferences/editor-draft.json"

# launchctl inside the simulator names the app's process by its bundle ID; the PID column is "-" once it has ended.
# Asked again once when it names none, since a slow runner's spawn can fail and print nothing, which is no answer.
pid() {
  local found
  for _ in 1 2; do
    found=$(xcrun simctl spawn "$DEVICE" launchctl list 2> /dev/null | awk -v job="UIKitApplication:$BUNDLE_ID[" \
      'index($3, job) == 1 && $1 != "-" { print $1 }')
    [ -n "$found" ] && break
    sleep 1
  done
  echo "$found"
}

# How many lines of the app's log say $1 so far.
log_count() {
  local count
  count=$(grep -c "$1" "$LOG" 2> /dev/null)
  echo "${count:-0}"
}

fail() {
  echo "::error::The iOS release build did not survive: $1."
  # What was on screen, kept by the workflow as an artifact.
  xcrun simctl io "$DEVICE" screenshot "$SCREENSHOTS/failure.png" > /dev/null
  cat "$DATA/Library/Caches/campfire.crash" 2> /dev/null
  find "$REPORTS" -name 'Campfire*' -newer "$MARKER" -exec cat {} \; 2> /dev/null | head -n 200
  echo "--- campfire.log ---"
  tail -n 200 "$LOG" 2> /dev/null
  # What the system saw of the app: its own lines, and launching, ending, and handing it a link (RunningBoard,
  # FrontBoard, SpringBoard, LaunchServices), which says whether a process that is gone was killed, crashed, or never
  # started, and whether a link that never arrived was delivered at all.
  echo "--- the simulator's log ---"
  xcrun simctl spawn "$DEVICE" log show --last 3m --style compact --predicate \
    "process == \"Campfire\" OR eventMessage CONTAINS \"$BUNDLE_ID\"" 2> /dev/null | tail -n 300
  exit 1
}

# Waits up to $2 seconds for $1 to succeed.
wait_for() {
  for _ in $(seq "$2"); do
    eval "$1" && return 0
    sleep 1
  done
  return 1
}

# Ends the app and waits until it is gone: a link opened while the old process is still ending reaches that one.
terminate() {
  xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1
  wait_for '[ -z "$(pid)" ]' 60 || fail "$1 (the app did not end)"
}

# Waits for the step to settle, then fails it when the app died or anything crashed meanwhile.
check() {
  sleep "${2:-5}"
  [ -e "$DATA/Library/Caches/campfire.crash" ] && fail "$1 (an exception nobody caught)"
  [ -n "$(find "$REPORTS" -name 'Campfire*' -newer "$MARKER" 2> /dev/null)" ] && fail "$1 (a crash report)"
  [ -n "$(pid)" ] || fail "$1 (the process is gone)"
  echo "Survived: $1."
}

# Starts the app anew by the link and waits for it to say it took it; a process that is gone meanwhile fails at once, a
# link not taken in two minutes fails as such. The editor's draft, which the paste and new song links leave and which
# refuses every link after it, goes before each start.
open_link() {
  local before
  terminate "campfire://$1"
  rm -f "$DRAFT"
  before=$(log_count "App link opened")
  xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -CampfireNoUpdateCheck YES -CampfireOpenLink "campfire://$1" > /dev/null || fail "campfire://$1 (not launched)"
  for _ in $(seq 120); do
    [ "$(log_count "App link opened")" -gt "$before" ] && break
    [ -e "$DATA/Library/Caches/campfire.crash" ] && fail "campfire://$1 (an exception nobody caught)"
    sleep 1
  done
  [ "$(log_count "App link opened")" -gt "$before" ] || \
    fail "campfire://$1 ($([ -n "$(pid)" ] && echo "the link never reached the app; received by it $(log_count "App link received") times" \
      || echo "the process is gone"))"
  check "campfire://$1"
}

# A slow runner's freshly booted simulator can take the launch and never start the process: nothing of it in the
# system's log, not a line in the app's. Such a launch is tried once more; a process that started (its "started" line)
# and then ended, or that left a crash behind, is not. An absence is believed only when asked again a few seconds later.
for ATTEMPT in 1 2; do
  xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -CampfireNoUpdateCheck YES > /dev/null || exit 1
  for _ in $(seq 60); do
    ls "$DATA/Documents/library/songs/"*.cho > /dev/null 2>&1 && [ -f "$PREFERENCES" ] && break 2
    [ -e "$DATA/Library/Caches/campfire.crash" ] && break 2
    if [ -z "$(pid)" ]; then
      sleep 3
      [ -z "$(pid)" ] && break
    fi
    sleep 1
  done
  [ "$ATTEMPT" = 1 ] && [ "$(log_count " started$")" -eq 0 ] && [ -z "$(pid)" ] &&
    [ -z "$(find "$REPORTS" -name 'Campfire*' -newer "$MARKER" 2> /dev/null)" ] || break
  echo "::warning::The first launch never started the app; launched again."
done
ls "$DATA/Documents/library/songs/"*.cho > /dev/null 2>&1 ||
  fail "the first launch (no demo library in a minute$([ -n "$(pid)" ] || echo ", and the process is gone"))"
check "the first launch" 10

# The onboarding refuses links and cannot be skipped without a tap, so it is marked done in the preferences it is owed by,
# as Skip would, while the app is not running.
terminate "the first launch"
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
STARTS=$(log_count " started$")
xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -CampfireNoUpdateCheck YES > /dev/null || exit 1
wait_for '[ "$(log_count " started$")" -gt "$STARTS" ]' 120 || fail "a second launch (it never started)"
check "a second launch" 10

# Every screen, dialog, and menu, which the app tours by itself when launched with -CampfireScreenTour (ScreenTour),
# offline, and ends with: waited for by its line in the log, bounded, never for a fixed time.
terminate "a second launch"
TOURS=$(log_count "Screen tour \(passed\|failed\)")
xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -CampfireScreenTour YES > /dev/null || fail "the screen tour (not launched)"
# The process is waited for first, bounded by the clock (each pid() takes a second or more): right after the last one
# ended, its absence would say nothing.
TOUR_START=$SECONDS
until [ -n "$(pid)" ] || [ "$(log_count "Screen tour \(passed\|failed\)")" -gt "$TOURS" ]; do
  [ $((SECONDS - TOUR_START)) -lt 60 ] || fail "the screen tour (no process in a minute)"
  sleep 1
done
# Then its word, or its end: a native crash or a process the system ended leaves no campfire.crash, only its absence,
# believed when asked again a few seconds later, since a slow runner's simctl spawn can name nothing for a live app.
while [ "$(log_count "Screen tour \(passed\|failed\)")" -le "$TOURS" ]; do
  [ -e "$DATA/Library/Caches/campfire.crash" ] && break
  # The tour ends its process right after its word, which may have come after the count above: counted once more below.
  if [ -z "$(pid)" ]; then
    sleep 3
    [ -z "$(pid)" ] && break
  fi
  [ $((SECONDS - TOUR_START)) -lt 600 ] || fail "the screen tour (no word in ten minutes)"
  sleep 1
done
[ "$(log_count "Screen tour failed")" -gt 0 ] && fail "the screen tour ($(grep -m 1 "Screen tour failed" "$LOG"))"
[ -e "$DATA/Library/Caches/campfire.crash" ] && fail "the screen tour (an exception nobody caught)"
[ -n "$(find "$REPORTS" -name 'Campfire*' -newer "$MARKER" 2> /dev/null)" ] && fail "the screen tour (a crash report)"
[ "$(log_count "Screen tour passed")" -gt "$TOURS" ] ||
  fail "the screen tour (the process ended without a word, or before its word left the log's pipe)"
echo "Survived: the screen tour."

for LINK in setlists metronome tuner chords scales settings "song/$SONG" "setlist/$SETLIST_SONG" "song/$SONG/edit" paste new; do
  open_link "$LINK"
done
xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1 || true
# An exception the app caught and logged is a failure too, as the desktop's start counts one (start_release_build.sh).
grep -q "Exception" "$LOG" && fail "the whole run (the log names an exception)"
# Every process but the tour's was marked as automated; the rotated half, the older one, first.
cat "$LOG.1" "$LOG" 2> /dev/null | python3 "$(dirname "$0")/marked_launches.py" --at-least 2 || fail "the update check's mark (above)"
rm -f "$MARKER"
echo "The iOS release build started and followed every link."
