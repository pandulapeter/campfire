# End the iOS start check's wait for the screen tour as soon as the tour's process is gone

**Kind:** CI · **Severity:** low · **Platforms:** iOS (CI only)
**Files:** `.github/scripts/start_ios_release_build.sh`, `.github/CLAUDE.md` (only if its screen tour sentence needs it)

**Challenged:** amended — the process's absence is believed only when `pid()` says so twice, a few seconds apart, since
the loop asks `pid()` some hundreds of times a tour (the script's other checks ask it about fifteen times a run) and a
slow runner's `simctl spawn` can name nothing for a live app; the first wait bounded by elapsed time too; the iOS
log's non-blocking pipe, which a process that exits right after its word can leave the word in, named as what "ended
without a word" may mean.

Land after plan 06 (same script; 06 adds a call at its end).

## Problem

`start_ios_release_build.sh` waits up to ten minutes for the tour's word, and ends the wait early only on the app's
own crash marker:

```sh
terminate "a second launch"
TOURS=$(log_count "Screen tour \(passed\|failed\)")
xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -CampfireScreenTour YES > /dev/null || fail "the screen tour (not launched)"
wait_for '[ "$(log_count "Screen tour \(passed\|failed\)")" -gt "$TOURS" ] || [ -e "$DATA/Library/Caches/campfire.crash" ]' 600 ||
  fail "the screen tour (no word in ten minutes)"
[ "$(log_count "Screen tour failed")" -gt 0 ] && fail "the screen tour ($(grep -m 1 "Screen tour failed" "$LOG"))"
[ -e "$DATA/Library/Caches/campfire.crash" ] && fail "the screen tour (an exception nobody caught)"
echo "Survived: the screen tour."
```

`campfire.crash` is written only for a Kotlin exception nobody caught (`ProcessLog.ios.kt`'s unhandled exception hook).
A native crash (a signal: a bad access in the release framework, the kind of breakage this check exists to find)
leaves only a crash report in `~/Library/Logs/DiagnosticReports`, and a process the system ends (a watchdog, memory)
leaves nothing; either way the script waits out the full ten minutes of a macOS runner before failing with "no word in
ten minutes", which also misnames what happened.

Android's script handles this (`start_android_release_build.sh`, commits 9919ce955 and 18ff227c7): it waits, bounded,
for the process to exist first, since right after the previous one ended the start may not have made one yet and its
absence then means nothing, and only then treats the process's absence as the tour's end, reading the log once more
because the tour ends its process right after its word:

```sh
for _ in $(seq 30); do
  adb shell pidof "$PACKAGE" > /dev/null && break
  sleep 1
done
for _ in $(seq 600); do
  TOUR=$(adb logcat -d -s System.out | grep -m 1 -e "Screen tour passed" -e "Screen tour failed")
  [ -n "$TOUR" ] && break
  if ! adb shell pidof "$PACKAGE" > /dev/null; then
    TOUR=$(adb logcat -d -s System.out | grep -m 1 -e "Screen tour passed" -e "Screen tour failed")
    break
  fi
  sleep 1
done
```

The iOS tour ends its process too (`screenTourViewController`: `exitProcess(...)` in `onFinished`), right after
printing its word.

## Fix

Mirror Android's shape with the script's own `pid()` helper (launchctl inside the simulator, asked twice a second
apart when it names none). Since each `pid()` takes a second or more on a runner, bound the wait by elapsed time
(`SECONDS`, which bash 3.2 has) rather than by a count of iterations:

```sh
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
```

Notes for the implementer:

- `TOURS` counts both words; the last check must compare `Screen tour passed` with it as well (`-gt "$TOURS"` holds
  for a first tour, where `TOURS` is 0, which is the only tour this script starts). Keep the existing order of the
  failure checks so a tour that failed says where.
- `fail` already prints `campfire.crash`, the crash reports newer than `$MARKER`, the app's log, and the simulator's
  own log of the last three minutes, which shows whether the process crashed or was killed.
- The word can be lost after all: the app's stdout reaches `campfire.log` through a non-blocking pipe drained by a
  thread of its own (`ProcessLog.ios.kt`), and `exitProcess` follows the word at once, so a word still in the pipe dies
  with the process. Today's script would wait out the ten minutes for it and fail too; this one fails at once and says
  so. The tour passes in every run today, so it does not happen in practice; if it ever does, the fix is the app's
  (drain the pipe before `exitProcess`), not a longer wait here.
- `TOUR_START` is set before the first wait, so the ten minutes count from the launch, as today's bound does.
- A process that ends before `pid()` first sees it (a crash in the first second) ends the first wait after a minute
  with "no process in a minute", unless its word arrived: bounded at one minute instead of ten, and `fail`'s
  simulator log says whether it started and how it ended.
- The `.github/CLAUDE.md` sentence ("Each script waits, bounded, for the tour's 'passed' or 'failed' line") stays true;
  add "or for its process to end" only if the implementer finds the sentence now misleads.

## Tests

None can be written for the script (no test harness for the shell scripts). The next `tests.yml` run's `ios-release`
proves the passing path: the tour still passes, and the log shows "Survived: the screen tour."
