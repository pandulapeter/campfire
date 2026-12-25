# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

# Starts a desktop release build before it is published, for tests.yml and publish-linux.yml, publish-windows.yml and
# publish-macos.yml. ProGuard breaks an application in ways that only running it shows - a VerifyError on the first
# frame is how the last one looked, and a class it stripped from a screen opened later fails only when that screen is.
# So the app is started as a first run in an empty data directory: the demo library appearing proves that Koin started,
# the window composed and the library was written, and the process still being there a while later proves the first
# frames did not kill it. With --class-load, most of the classes that first run loaded have to come from the class data
# sharing archive the packaging recorded: a start that does not map it is as slow as one without it, and says so only in
# a warning.
#
# Then it is walked through the app links Android's check follows (start_android_release_build.sh, by the demo library's
# file names), as the system opens a `campfire://` link on the desktop: the app started again with the link as its
# argument, which hands it over to the running instance (SingleInstance.kt) and exits. The onboarding, which refuses
# links, is marked done in the preferences first, as Skip would, while the app is not running, and the app is started
# again once by a link. After every step the hand-over has to have ended, the app has to be running, its log has to say
# it opened the link (`App link opened`, never `not followed` or `names nothing in the library`), and nothing may have
# crashed (`campfire.crash`, which an exception nobody caught leaves) or been logged as an "Exception".
#
# Each workflow prepares the environment first (the display, the home directory, the sandbox copy) and calls
#
#     bash .github/scripts/start_release_build.sh --launcher PATH --data DIR --log FILE \
#         [--class-load FILE --min-shared-percent 80] [--windows] [--started MESSAGE] [-- COMMAND ...]
#
# COMMAND starts the launcher where it needs a wrapper (xvfb-run), and is given each link as its last argument; without
# it the launcher is started on its own. On Windows the launcher is not a process Git Bash can signal, so it is asked
# about and stopped by its image name, and the app writes its own log into the data directory rather than to the
# launcher's output. Written for the bash 3.2 macOS ships and for Git Bash alike.

LAUNCHER=""
DATA=""
LOG=""
CLASS_LOAD=""
MIN_SHARED_PERCENT=80
WINDOWS=false
STARTED="The release build started"
SONG=traditional_american-house_of_the_rising_sun
SETLIST_SONG=getting_started/traditional_american-home_on_the_range_my_western_home
while [ $# -gt 0 ]; do
  case "$1" in
    --launcher) LAUNCHER="$2"; shift 2 ;;
    --data) DATA="$2"; shift 2 ;;
    --log) LOG="$2"; shift 2 ;;
    --class-load) CLASS_LOAD="$2"; shift 2 ;;
    --min-shared-percent) MIN_SHARED_PERCENT="$2"; shift 2 ;;
    --windows) WINDOWS=true; shift ;;
    --started) STARTED="$2"; shift 2 ;;
    --) shift; break ;;
    *) echo "::error::Unknown argument: $1" >&2; exit 2 ;;
  esac
done
if [ -z "$LAUNCHER" ] || [ -z "$DATA" ] || [ -z "$LOG" ]; then
  echo "::error::--launcher, --data and --log are required." >&2
  exit 2
fi
if [ $# -eq 0 ]; then
  set -- "$LAUNCHER"
fi
COMMAND=("$@")
APP_LOG="$DATA/campfire.log"
PREFERENCES="$DATA/preferences/preferences.json"
# Git Bash turns an argument that looks like a path into a Windows one, which a link may be taken for.
export MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*'
# Every start is marked as automated, so that the update check sends nothing from a machine (ui/update/CLAUDE.md).
export CAMPFIRE_NO_UPDATE_CHECK=1

if [ "$WINDOWS" = true ]; then
  IMAGE=$(basename "$LAUNCHER")
  # Starts the app, or a hand-over to it, with the arguments given; HANDOVER is the process for wait_for_hand_over.
  launch() {
    "${COMMAND[@]}" "$@" &
    HANDOVER=$!
  }
  is_running() {
    tasklist /FI "IMAGENAME eq $IMAGE" | grep -q "$IMAGE"
  }
  kill_app() {
    taskkill /F /IM "$IMAGE" > /dev/null 2>&1 || true
  }
else
  launch() {
    "${COMMAND[@]}" "$@" >> "$LOG" 2>&1 &
    HANDOVER=$!
  }
  # The processes started from the launcher, and a wrapper naming it: this script's own command line names the launcher
  # too, as do the subshells it runs, so those are left out by its name, and awk is given the launcher through its
  # environment, never its command line. A Campfire installed elsewhere never matches.
  app_processes() {
    ps -A -o pid= -o args= |
      MATCH="$LAUNCHER" awk 'index($0, ENVIRON["MATCH"]) && $0 !~ /start_release_build/ { print $1 }'
  }
  is_running() {
    kill -0 "$PID" 2> /dev/null
  }
  kill_app() {
    for MATCH in $(app_processes); do
      kill "$MATCH" 2> /dev/null || true
    done
    kill "$PID" 2> /dev/null || true
  }
fi

# Stops the app and waits for it to be gone, since a start beside a closing one would wait for its lock.
stop() {
  kill_app
  for _ in $(seq 30); do
    if [ "$WINDOWS" = true ]; then
      is_running || return 0
    else
      [ -z "$(app_processes)" ] && ! is_running && return 0
    fi
    sleep 1
  done
}

fail() {
  echo "::error::$1"
  cat "$LOG" 2> /dev/null || true
  stop
  exit 1
}

# The app's log and crash marker after a step: nothing nobody caught, and no exception logged.
check_log() {
  [ -e "$DATA/campfire.crash" ] && fail "The release build did not survive $1: an exception nobody caught."
  [ -f "$LOG" ] || fail "The release build wrote no log."
  grep -q "Exception" "$LOG" && fail "The release build logged an exception after $1."
}

# Starts the app with the arguments given and waits for it to be running with its library read and drawn.
start() {
  launch "$@"
  PID=$HANDOVER
  sleep 15
  is_running || fail "The release build exited on its own as it was started again."
}

opened_links() {
  cat "$APP_LOG" 2> /dev/null | grep -c "App link opened"
}

# Opens campfire://$1 as the system does, then fails the step unless the app followed it and is still running.
open_link() {
  BEFORE=$(opened_links)
  launch "campfire://$1"
  for _ in $(seq 90); do
    kill -0 "$HANDOVER" 2> /dev/null || break
    sleep 1
  done
  kill -0 "$HANDOVER" 2> /dev/null && fail "campfire://$1 was not handed over to the running app in 90 seconds."
  for _ in $(seq 30); do
    [ "$(opened_links)" -gt "$BEFORE" ] && break
    sleep 1
  done
  [ "$(opened_links)" -gt "$BEFORE" ] || fail "The release build never opened campfire://$1."
  sleep 5
  is_running || fail "The release build exited after it opened campfire://$1."
  grep -q -e "App link not followed" -e "App link names nothing in the library" "$APP_LOG" &&
    fail "The release build did not follow campfire://$1 (a renamed demo song is renamed here too)."
  check_log "campfire://$1"
  echo "Survived: campfire://$1."
}

launch
PID=$HANDOVER
for _ in $(seq 120); do
  is_running || fail "The release build exited on its own before the library was written."
  if [ -f "$PREFERENCES" ] && ls "$DATA/library/songs/"*.cho > /dev/null 2>&1; then
    break
  fi
  sleep 1
done
ls "$DATA/library/songs/"*.cho > /dev/null 2>&1 ||
  fail "The release build did not write the demo library in two minutes."
sleep 15
is_running || fail "The release build exited on its own after it had written the library."
check_log "the first launch"
stop
# Read before the app is started again, which writes the file anew and loads every class the walk reaches, most of which
# the packaging's short training run never did.
if [ -n "$CLASS_LOAD" ]; then
  [ -s "$CLASS_LOAD" ] || fail "The release build logged no class loading."
  LOADED=$(wc -l < "$CLASS_LOAD")
  SHARED=$(grep -c 'source: shared objects file' "$CLASS_LOAD" || true)
  echo "$SHARED of $LOADED classes came from the class data sharing archives."
  [ $((SHARED * 100)) -ge $((LOADED * MIN_SHARED_PERCENT)) ] || fail "The release build did not use its class data sharing archive."
fi
echo "Survived: the first launch, which wrote: $(ls "$DATA/library/songs")"

grep -q '"isOnboardingPending": *true' "$PREFERENCES" || fail "The first launch left no onboarding owed."
sed 's/"isOnboardingPending": *true/"isOnboardingPending":false/' "$PREFERENCES" > "$PREFERENCES.edited" &&
  mv "$PREFERENCES.edited" "$PREFERENCES" || fail "The onboarding could not be marked done."
start
check_log "a second launch"
echo "Survived: a second launch."
for LINK in setlists metronome tuner chords scales settings "song/$SONG" "setlist/$SETLIST_SONG" "song/$SONG/edit"; do
  open_link "$LINK"
done

# Every screen, dialog, and menu, which the app tours by itself when started with the one argument nothing but this
# script passes (ScreenTour), offline, and ends with: waited for by its line in the log, bounded, never for a fixed time.
stop
launch --campfire-screen-tour
PID=$HANDOVER
for _ in $(seq 600); do
  grep -q -e "Screen tour passed" -e "Screen tour failed" "$APP_LOG" 2> /dev/null && break
  is_running || break
  sleep 1
done
grep "Screen tour failed" "$APP_LOG" && fail "The release build's screen tour failed."
grep "Screen tour passed" "$APP_LOG" || fail "The release build's screen tour did not finish in ten minutes, or ended without a word."
stop
check_log "the screen tour"

# Last, since the editor it opens keeps its text over a restart and asks before every link after it.
stop
BEFORE=$(opened_links)
start "campfire://song/$SONG"
[ "$(opened_links)" -gt "$BEFORE" ] || fail "The release build started by campfire://song/$SONG never opened it."
check_log "a launch by campfire://song/$SONG"
echo "Survived: a launch by campfire://song/$SONG."
open_link new
stop
cat "$LOG"
echo "$STARTED and followed every link."
