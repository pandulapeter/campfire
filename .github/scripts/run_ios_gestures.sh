# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Drives the iOS release build by the system's keyboard and text gestures (app/ios/gestures), for tests.yml: every one
# of them in both panes of the editor, then a minute of them drawn by lot in every text field, whose seed the test
# prints. The app is the one run_ios_flows.sh left on the simulator, past its onboarding. Maestro cannot make these
# gestures (a finger held, then moved; three fingers), so they are an XCUITest, in an Xcode project of its own.
#
#     bash .github/scripts/run_ios_gestures.sh [DEVICE] [RESULTS]
#
# DEVICE is a simulator's UDID (the booted iPhone when left out); RESULTS gets the build and, as gestures.xcresult, what
# the test saw. The test reads CAMPFIRE_SEED and CAMPFIRE_SECONDS (the lot's), and CAMPFIRE_KNOWN_CRASHES=YES, which makes
# the gestures known to crash Compose too: the way to see that a crash is caught, and that an update of Compose fixed one.
# It fails where the app crashed or stopped answering, or where the test found nothing to press in a pane of the editor
# twice over (or does not compile); a slow start, or a gesture the menu did not offer, is a warning.

DEVICE="$1"
RESULTS="${2:-$(mktemp -d)}"
# In seconds, a try: about four times what the gestures take on a laptop, and two of them well inside the step's own bound.
LIMIT=720
BUNDLE_ID=com.pandulapeter.campfire
PROJECT="$(dirname "$0")/../../app/ios/gestures/Gestures.xcodeproj"
if [ -z "$DEVICE" ]; then
  DEVICE=$(xcrun simctl list devices booted | grep -v "iPhone Duo" | sed -n 's/^ *iPhone[^(]* (\([0-9A-F-]*\)).*/\1/p' | head -n 1)
  [ -n "$DEVICE" ] || { echo "::error::No iPhone simulator is booted." >&2; exit 2; }
fi
DATA=$(xcrun simctl get_app_container "$DEVICE" "$BUNDLE_ID" data) || exit 2
SONGS="$DATA/Documents/library/songs"
[ -d "$SONGS" ] || { echo "::error::The app has no library yet: run_ios_flows.sh runs first." >&2; exit 2; }

xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" > /dev/null 2>&1
rm -f "$DATA/Library/Caches/campfire.crash"
# The last flow leaves a share nobody answered, whose preview would cover the editor at every start.
SHARED=$(xcrun simctl get_app_container "$DEVICE" "$BUNDLE_ID" groups | cut -f 2 | head -n 1)
[ -d "$SHARED" ] || { echo "::error::The app has no App Group." >&2; exit 2; }
rm -rf "$SHARED/ShareInbox"
# A new simulator's keyboard covers its keys with a tip on sliding over them until the tip is dismissed.
xcrun simctl spawn "$DEVICE" defaults write com.apple.keyboard.preferences DidShowContinuousPathIntroduction -bool true
HEADER='{title: Gestures}\n{artist: Campfire Gestures}\n\n'
LINES='plain words with no chord at all\n[Am]There is a house in [C]New Orleans, they call the [D]rising sun\n\nand it is [E]ruin of many a poor boy'
printf "$HEADER$LINES" > "$SONGS/campfire_gestures-words.cho"
printf "$HEADER$LINES\n\n" > "$SONGS/campfire_gestures-break.cho"
: > "$SONGS/campfire_gestures-empty.cho"
printf "$HEADER"'[Am]שלום עולם [C]יש בית\nשם קוראים לו השמש 👨‍👩‍👧‍👦\n\n[D]סוף\n' > "$SONGS/campfire_gestures-hebrew.cho"

mkdir -p "$RESULTS"
MARKER=$(mktemp)
xcodebuild -project "$PROJECT" -scheme Gestures -destination "id=$DEVICE" -derivedDataPath "$RESULTS/build" \
  build-for-testing > "$RESULTS/build.log" 2>&1 || { grep "error:" "$RESULTS/build.log"; echo "::error::The gestures' test does not build."; exit 1; }

# The app's crashes on this simulator that the test may not have seen, since coming back to the app starts it anew: those
# that are no exception of Kotlin's, which the test reads from the app's own log and knows Compose's among.
native_crashes() {
  find "$HOME/Library/Logs/DiagnosticReports" -name 'Campfire*' -newer "$MARKER" -exec grep -l "$DEVICE" {} + 2> /dev/null |
    while read -r report; do grep -q terminateWithUnhandledException "$report" || echo "$report"; done
}

# Tried once more where a pane of the editor got no gesture, which a slow start may be the reason of.
for ATTEMPT in 1 2; do
  rm -rf "$RESULTS/gestures.xcresult"
  TEST_RUNNER_CAMPFIRE_DATA="$DATA" TEST_RUNNER_CAMPFIRE_SEED="$CAMPFIRE_SEED" TEST_RUNNER_CAMPFIRE_SECONDS="$CAMPFIRE_SECONDS" \
    TEST_RUNNER_CAMPFIRE_KNOWN_CRASHES="$CAMPFIRE_KNOWN_CRASHES" \
    xcodebuild -project "$PROJECT" -scheme Gestures -destination "id=$DEVICE" -derivedDataPath "$RESULTS/build" \
    -resultBundlePath "$RESULTS/gestures.xcresult" -collect-test-diagnostics never test-without-building \
    > "$RESULTS/gestures.log" 2>&1 &
  TEST=$!
  for _ in $(seq "$LIMIT"); do
    kill -0 "$TEST" 2> /dev/null || break
    sleep 1
  done
  if kill "$TEST" 2> /dev/null; then
    echo "::warning::The gestures were stopped after $LIMIT seconds, the app neither gone nor seen to hang."
  fi
  wait "$TEST" 2> /dev/null
  VERDICT=$?
  grep -aE "^Gestures |^::warning::|^Test Case .*(passed|failed)" "$RESULTS/gestures.log"
  # The system takes a few seconds to write a report.
  sleep 10
  NATIVE=$(native_crashes)
  # The marker is the app's own, of an exception the test had no time to read.
  if grep -aq "failed - The release build " "$RESULTS/gestures.log" || [ -e "$DATA/Library/Caches/campfire.crash" ] || [ -n "$NATIVE" ]; then
    echo "::error::A gesture crashed or hung the iOS release build."
    grep -aA 45 "failed - The release build " "$RESULTS/gestures.log" | cut -c 1-300
    tail -n 60 "$DATA/Library/Caches/campfire.log"
    echo "$NATIVE" | while read -r report; do [ -n "$report" ] && head -n 200 "$report"; done
    exit 1
  fi
  if grep -aq "^Gestures made in Text" "$RESULTS/gestures.log" && grep -aq "^Gestures made in Visual" "$RESULTS/gestures.log"; then
    [ "$VERDICT" = 0 ] || echo "::warning::XCTest did not finish the gestures (exit $VERDICT), with no crash or hang of the app."
    echo "The iOS release build outlived every gesture that could be made."
    exit 0
  fi
  tail -n 20 "$RESULTS/gestures.log"
done
echo "::error::The test found nothing to press in a pane of the editor, twice, the app alive: a label it looks for may be renamed."
exit 1
