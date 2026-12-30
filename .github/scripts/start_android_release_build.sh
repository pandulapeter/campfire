# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Starts the Android release build on the device adb is connected to (ANDROID_SERIAL picks one of several), for
# tests.yml. R8's full mode removes what a library's keep rules forget, and what it breaks fails only at run time, most
# often as the process starts (a widget's session never starts here: check_reflected_constructors.py). So the APK is
# installed fresh and started as a first run (the demo library imported, which reaches serialization, Koin, and the
# ChordPro parser), every app link the launcher shortcuts and the widgets open is followed, and the app is started
# again, once as a second launch and once by a link; after each step the process has to be alive and the crash buffer
# to hold nothing of the app's. Nothing is tapped: the onboarding, which refuses links, is left with Back from its first page.
#
#     bash .github/scripts/start_android_release_build.sh APK

# Every start is marked as automated, so that the update check sends nothing from a machine (ui/update/CLAUDE.md), which
# marked_launches.py checks of every process in the log but the tour's.
NO_UPDATE_CHECK="--ez com.pandulapeter.campfire.NO_UPDATE_CHECK true"

APK="$1"
PACKAGE=com.pandulapeter.campfire
ACTIVITY="$PACKAGE/.CampfireMainActivity"
SONG=traditional_american-house_of_the_rising_sun
SETLIST_SONG=getting_started/traditional_american-home_on_the_range_my_western_home
if [ ! -f "$APK" ]; then
  echo "::error::No APK at '$APK'." >&2
  exit 2
fi

# Waits for the step to settle, then fails it when the app died or anything crashed meanwhile.
check() {
  sleep "${2:-5}"
  # The buffer is every process's, and a device with no free space brings others down too.
  CRASHES=$(adb logcat -b crash -d | grep -A 40 -E "Process: $PACKAGE,|>>> $PACKAGE <<<")
  if [ -n "$CRASHES" ] || ! adb shell pidof "$PACKAGE" > /dev/null; then
    echo "::error::The Android release build did not survive: $1."
    echo "$CRASHES"
    exit 1
  fi
  echo "Survived: $1."
}

open_link() {
  adb shell am start -a android.intent.action.VIEW -d "campfire://$1" $NO_UPDATE_CHECK "$PACKAGE" > /dev/null 2>&1 || exit 1
  check "campfire://$1"
}

adb uninstall "$PACKAGE" > /dev/null 2>&1 || true
adb install "$APK" || exit 1
adb logcat -b crash -c
# The main buffer has to hold every process's lines from its start to the check: by PID, one whose first start line and
# mark scrolled out while a later activity's start line is still there would fail it.
adb logcat -G 16M || exit 1

adb shell am start -n "$ACTIVITY" $NO_UPDATE_CHECK > /dev/null || exit 1
check "the first launch" 15
adb shell input keyevent KEYCODE_BACK
check "leaving the onboarding"

for LINK in setlists metronome tuner chords scales settings "song/$SONG" "setlist/$SETLIST_SONG" "song/$SONG/edit"; do
  open_link "$LINK"
done

adb shell am force-stop "$PACKAGE"
adb shell am start -n "$ACTIVITY" $NO_UPDATE_CHECK > /dev/null || exit 1
check "a second launch" 10

# A device with no free space left, which refuses every write: whatever starts with the app has to live with that. Filled
# as far as an app can, in ever smaller blocks, since the system frees a little as it runs low; emptied whatever comes.
adb shell am force-stop "$PACKAGE"
FILLER=/data/local/tmp/campfire-filler
trap 'adb shell "rm -f $FILLER.*"' EXIT
adb shell "for SIZE in 1m 64k 4k; do dd if=/dev/zero of=$FILLER.\$SIZE bs=\$SIZE; done" > /dev/null 2>&1
adb shell am start -n "$ACTIVITY" $NO_UPDATE_CHECK > /dev/null || exit 1
adb shell "dd if=/dev/zero of=$FILLER.last bs=4k" > /dev/null 2>&1
FREE=$(adb shell stat -f -c %a /data | tr -d '\r')
echo "Free blocks as the app starts: $FREE"
if ! [ "$FREE" -le 256 ]; then
  echo "::error::The device could not be filled, so nothing says whether the app starts on one with no free space."
  exit 1
fi
check "a launch with no free space" 10
adb shell am force-stop "$PACKAGE"
adb shell "rm -f $FILLER.*"
trap - EXIT

# Every screen, dialog, and menu, which the app tours by itself when the shell's debug.campfire.screen_tour property
# says so (ScreenTour), offline, and ends with: waited for by its line in the log, bounded, never for a fixed time.
adb shell am force-stop "$PACKAGE"
# Every process so far was marked as automated; checked before the clear below erases them.
adb logcat -d -v threadtime -s System.out | python3 "$(dirname "$0")/marked_launches.py" --by-pid --at-least 2 || exit 1
adb logcat -c
adb shell setprop debug.campfire.screen_tour true
# -W: without it am returns before the process exists. Right after a force-stop it may still return first (the 5.8.2
# release: started, but not there yet when asked), so the process is waited for, bounded, before its absence counts.
START=$(adb shell am start -W -n "$ACTIVITY" 2>&1) || exit 1
for _ in $(seq 30); do
  adb shell pidof "$PACKAGE" > /dev/null && break
  sleep 1
done
for _ in $(seq 600); do
  TOUR=$(adb logcat -d -s System.out | grep -m 1 -e "Screen tour passed" -e "Screen tour failed")
  [ -n "$TOUR" ] && break
  if ! adb shell pidof "$PACKAGE" > /dev/null; then
    # The tour ends the process right after its word, which may have come after the read above.
    TOUR=$(adb logcat -d -s System.out | grep -m 1 -e "Screen tour passed" -e "Screen tour failed")
    break
  fi
  sleep 1
done
adb shell setprop debug.campfire.screen_tour false
CRASHES=$(adb logcat -b crash -d)
if [ -n "$CRASHES" ] || ! echo "$TOUR" | grep -q "Screen tour passed"; then
  echo "::error::The Android release build's screen tour did not pass: ${TOUR:-no word in ten minutes, or the process ended}."
  echo "$CRASHES"
  echo "The tour's start: $START"
  adb logcat -d -s System.out | tail -n 100
  exit 1
fi
echo "Survived: the screen tour."

# Last, since the editor they open keeps its text over a restart and asks before every link after it.
adb shell am force-stop "$PACKAGE"
open_link "song/$SONG"
open_link paste
open_link new
# After the tour's clear, the only process left to check is the one the last links started.
adb logcat -d -v threadtime -s System.out | python3 "$(dirname "$0")/marked_launches.py" --by-pid --at-least 1 || exit 1
echo "The Android release build started and followed every link."
