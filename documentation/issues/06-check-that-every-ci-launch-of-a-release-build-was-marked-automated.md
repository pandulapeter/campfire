# Check in CI that every process of a release build the scripts start turned its update check off

**Kind:** CI · **Severity:** low · **Platforms:** Android, iOS (CI only)
**Files:** `.github/scripts/marked_launches.py` (new), `.github/scripts/test_marked_launches.py` (new),
`.github/scripts/start_android_release_build.sh`, `.github/scripts/run_android_flows.sh`,
`.github/scripts/start_ios_release_build.sh`, `.github/scripts/run_ios_flows.sh`, `.github/CLAUDE.md`,
`presentation/feature-settings/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/update/CLAUDE.md`

**Challenged:** amended — Maestro's iOS `arguments` settled from its source (2.13.0 passes `-CampfireNoUpdateCheck YES`
to `simctl launch`), so the fallback is a contingency only; the Android parser's input pinned down (`\r`, logcat's
`--------- beginning of` lines, lines of other processes); `logcat -G` made fatal, since a wrapped buffer is a false
failure by PID; the rule a launch must reach the composed app before a script ends it written down; landed by a
session that watches the next `main` run.

## Problem

Every launch of a release build in CI is marked as automated, so the daily update check (one request a day, counted by
the website as an active device) sends nothing from a runner (`ui/update/CLAUDE.md`, "Automation is never counted"):
`--ez com.pandulapeter.campfire.NO_UPDATE_CHECK true` on Android, `-CampfireNoUpdateCheck YES` on iOS,
`CAMPFIRE_NO_UPDATE_CHECK=1` on the desktop, and in the Maestro flows' `launchApp`:

```yaml
- launchApp:
    arguments:
      com.pandulapeter.campfire.NO_UPDATE_CHECK: true
      CampfireNoUpdateCheck: "YES"
```

Nothing checks that a mark took. The screen tour's launch missed it until this review bound an offline
`UpdateCheckRepository` in `app/di/.../OfflineDefinitions.kt`, and whether Maestro hands iOS `arguments` to the app so
that `NSUserDefaults.standardUserDefaults.boolForKey("CampfireNoUpdateCheck")`
(`UpdateCheckLaunchMarker.ios.kt`) reads YES was never seen in a run. (Maestro 2.13.0, the pinned one, launches an iOS app
with `xcrun simctl launch` and turns each non-boolean argument into `-<key> <value>`, `IOSLaunchArguments.kt` and
`SimctlIOSDevice.kt` at `cli-2.13.0`, so `CampfireNoUpdateCheck: "YES"` arrives as `-CampfireNoUpdateCheck YES`, the
argument domain `boolForKey` reads; the boolean `com.pandulapeter.campfire.NO_UPDATE_CHECK: true` arrives as a bare
`com.pandulapeter.campfire.NO_UPDATE_CHECK true` pair, harmless. The check proves it.) A launch that slips through counts a runner as a user's
device in the stats once a day.

What the app logs, checked:

- `UpdateChecker.turnOffForThisRun()` prints `Update check: off for this launch` once per process (it returns early
  once `isOffForThisRun`), called from the composition of `AppUpdateGate` (`CheckForUpdateInForeground`) whenever
  `isLaunchMarkedWithoutUpdateCheck()` is true. `AppUpdateGate` wraps the whole app in `CampfireApp` once the
  preferences are read, so every launch that composes the app, the onboarding included, prints it if marked.
- `logBreadcrumbs` (`presentation/state/.../ui/state/Breadcrumbs.kt`) prints `Campfire <version> (<build>) started` for
  every view model, so at least once per process (on Android again for a new activity in the same process, after Back
  closed the onboarding's, while the update checker, one per process, prints its line only once).
- `AppUpdateGate` is composed only once the preferences are read and the fonts are in (`CampfireApp`), after the view
  model printed its start line: a process ended within its first second or two can log the start line without the
  marker. Every launch in the scripts is waited on for seconds (`check`'s sleep, a link's "App link opened", a whole
  Maestro flow) before anything ends it, so none is; a script that ends a launch sooner must wait for the composed app
  first, which the docs below say.
- On iOS the screen tour's process prints its start line before `Screen tour started.` (the driver is handed the view
  model), so a split at start lines puts the tour's word in the tour's own session.
- The screen tour's start is unmarked on both platforms (`am start -W -n "$ACTIVITY"` after `setprop`,
  `simctl launch … -CampfireScreenTour YES`) and offline by its definitions (`loadOfflineDefinitions`); its process
  prints `Screen tour started.` (`ScreenTour`).
- Where the lines land: Android's `println` is logcat's `System.out` (the start script already reads it with
  `adb logcat -d -s System.out`; no `-assumenosideeffects` strips it); iOS's is `Library/Caches/campfire.log` in the
  app's container (`ProcessLog.ios.kt` points stdout at it), which the scripts already grep, rotated to
  `campfire.log.1` at 256 KiB (`PROCESS_LOG_MAX_BYTES`, about three thousand lines).

## Fix

Options:

1. **After each launch, assert the marker line appeared for it.** Simple for a cold `simctl launch`, but on Android
   most `am start`s reach a process already running (every link after the first launch, the flows' file intents), which
   prints nothing new, and Maestro's `launchApp` starts processes inside a flow the script cannot see one by one. Every
   launch site would need to know whether it starts a process. Fragile.
2. **One count at the end: marker lines equal launches.** Same problem: the number of processes is not the number of
   launch commands.
3. **One invariant at the end, per process (recommended): every process that logged the app's start line also logged
   the marker, unless it was the screen tour's.** It needs no count of launches, so a link or a flow added later is
   covered with no change; a new script reads its log through the same check. One small Python script, unit-tested,
   which each shell script feeds its log to:

```
python3 .github/scripts/marked_launches.py [--by-pid] --at-least N < LOG
```

- Without `--by-pid` (iOS's `campfire.log`, one process after another): the log is split into sessions at each line
  matching `Campfire \S+ \(\w+\) started$` (searched, not anchored at the start, so a prefix the writer adds does not
  matter); lines before the first start line are ignored (the head a rotation dropped).
- With `--by-pid` (Android's logcat in `-v threadtime`: `MM-DD HH:MM:SS.mmm  PID  TID L Tag: message`): sessions are
  the PIDs, so a second view model in one process is one session. Lines are stripped of a trailing `\r` before
  matching, and a line that is not a threadtime line (logcat's `--------- beginning of main`) is skipped; PIDs that never
  logged the start line (Maestro's driver, the system's `System.out`) are no session. A PID reused within one dump would
  only merge two sessions, which can hide an unmarked one but never fail a marked one.
- A session holding `Screen tour started.` is the tour's and is skipped; every other must hold
  `Update check: off for this launch`. Each that does not is printed (its index or PID and its first lines) under one
  `::error::A release build's launch was not marked as automated: …` naming the platform's mark, and the exit status is 1.
- Out of scope: the Baseline Profile generator (by hand, never in CI), the web (no marker), and the desktop (below).
- `--at-least N` fails when fewer than N sessions were checked, so a renamed start line or an empty log cannot pass by
  finding nothing. Use 2 everywhere (every script starts at least a first and a second process); exact counts would
  need updating with every link added.

Wiring, each by the log the script already reads:

- `start_android_release_build.sh`: raise logcat's buffer before the first start (`adb logcat -G 16M || exit 1`, so the
  main buffer holds the whole check: by PID, a process whose first start line and marker scrolled out while a later
  activity's start line is still there would fail it, so a buffer that could not be raised fails the script loudly
  rather than flakily), then
  `adb logcat -d -v threadtime -s System.out | python3 "$(dirname "$0")/marked_launches.py" --by-pid --at-least 2 || exit 1`
  twice: just before the tour's `adb logcat -c` (which would erase the first and second launches) and at the end.
  After the tour's clear, the only non-tour process is the last one (`song/$SONG`, then `paste` and `new` into it), so
  the second call uses `--at-least 1`.
- `run_android_flows.sh`: the same raise at the start (the flows run on an emulator started again, whose logd has the
  default size) and one call at the end (`--at-least 2`: `first_launch` alone
  starts two processes).
- `start_ios_release_build.sh`: at the end, before the last `rm -f "$MARKER"`,
  `cat "$LOG.1" "$LOG" 2> /dev/null | python3 "$(dirname "$0")/marked_launches.py" --at-least 2 || fail "the update check's mark (above)"`
  (`$LOG.1` first, the older half; `fail` prints the log and the simulator's).
- `run_ios_flows.sh`: the same at the end, with its `"$DATA/Library/Caches/campfire.log"`.
- The desktop's `start_release_build.sh` is left out: `CAMPFIRE_NO_UPDATE_CHECK=1` is exported to every process it
  starts and read by `System.getenv` directly, with no tool between that could drop it, and its hand-over processes
  (which exit before composing) would need telling apart from the app's.

**If, against Maestro's source above, the first run shows the iOS flows' processes unmarked** (Maestro not passing `arguments` as launch arguments the
argument domain reads): mark the app's own defaults instead, for the whole flow run, before the first flow
(`xcrun simctl spawn "$DEVICE" defaults write com.pandulapeter.campfire CampfireNoUpdateCheck -bool YES`; `boolForKey`
reads the application domain too, and the reinstall at the next run's start clears it; where `defaults` inside the
simulator does not reach the app's container, write the key with `plutil` into
`"$DATA/Library/Preferences/com.pandulapeter.campfire.plist"` while the app is not running), keep the flows' `arguments`
for Android, and say in `ui/update/CLAUDE.md` that iOS's flows are marked that way. That is a finding of this check,
fixed in its own commit after it, not a reason to weaken the check.

Docs: `ui/update/CLAUDE.md`'s "Automation is never counted" gains a sentence: the Android and iOS scripts check at
their end that every process they started, but the tour's, logged `Update check: off for this launch`
(`marked_launches.py`), so a script or flow added later is held to it too, and a launch has to reach the composed app
(the marker is printed there) before a script ends it. `.github/CLAUDE.md`'s flows bullet ("every
launch marked as automated as the start checks' are") names the check.

## Tests

`.github/scripts/test_marked_launches.py` (`unittest`, beside the script, as the others; `tests.yml` runs them):
sessions split by the start line, each marked one passing; a timestamped prefix (`[2026-…Z] `, the process log's) and
a trailing `\r` before the start line or the marker; an unmarked one failing and named; the tour's session
skipped; lines before the first start line ignored; `--by-pid` grouping interleaved threadtime lines by PID, two start
lines of one PID with one marker passing, a `--------- beginning of main` line and another PID's lines without a start
line ignored; fewer sessions than `--at-least` failing; a start line with a prefix before
it still found.

The shell wiring has no tests of its own: the next `tests.yml` run on `android-release` and `ios-release` proves it
(a pass shows every process was marked; Maestro's iOS `arguments` are proven or refuted by `run_ios_flows.sh`'s call).
`.github/scripts` reach `ios_release_inputs.py`'s hash, so that run does start `ios-release`. Land it from an interactive
session that watches that run: a failure that is not a real unmarked launch (a parsing slip) is fixed in the next
commit at once, never left to turn every push red; a real one is the contingency above.
