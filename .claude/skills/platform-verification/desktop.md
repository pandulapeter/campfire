<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# The desktop app (macOS)

Synthetic input on macOS is unreliable and captures can leak the owner's screen, so: an in-app driver for anything that
has to be activated (and for timing-sensitive checks such as interrupted transitions), CGEvent scroll for getting down
a list, window-only captures for visual checks, and the files the app wrote as the final proof. For pictures without a
window at all, render offscreen (`tools/screenshots/CLAUDE.md`).

## Launching

- `./gradlew :app:desktop:run --quiet > log 2>&1` in the background. Isolate the library with
  `jvmArgs += "-Duser.home=<scratch dir>"` in `app/desktop/build.gradle.kts`'s `application` block (on macOS everything
  derives from `user.home`); never touch the real library. **On Windows `user.home` isolates nothing**: the data folder
  is under `%APPDATA%` (a Store package's under `%LOCALAPPDATA%`, `DesktopDataDirectory.kt`), so set both `APPDATA` and
  `LOCALAPPDATA` in the launching process to folders under the scratch home, as `RecordClassDataArchive.kt` does (on
  Linux, `XDG_DATA_HOME`), and check the data folder appeared there before driving the app; an agent following
  `user.home` alone opened the owner's real library. Without editing tracked files, an init script works only if it
  appends the argument in the `run` task's `doFirst`: set at configuration time, the Compose plugin overrides it and
  the app opens the real `Campfire Debug` folder. Confirm the pid's command line with `ps` before driving it.
- **The owner may run their own Campfire** (same main class `CampfireDesktopApplicationKt`, real library): pick the pid
  whose command line holds the isolated `-Duser.home`, `kill` only that pid, never `pkill -f` the main class. Wait
  about 3 s after a kill before relaunching.
- Window size: pass `state = rememberWindowState(size = DpSize(w.dp, h.dp))` to `Window` in `app/desktop`'s main, read
  from an env var (`CF_W=1400 ./gradlew :app:desktop:run`); `window.setSize` from a `LaunchedEffect` does not take.
  The default is 800 × 600 at 48,81. The display is 1512 pt wide, so wider windows are clamped: a layout gated above
  that can only be shot by temporarily lowering its threshold.
- The app's own classes missing at run time (`NoClassDefFoundError`, `ClassNotFoundException`, or `ZipException:
  invalid LOC header` from `JvmResourceReader`) means Gradle rebuilt a jar under it, not a code bug: kill the app
  before rebuilding.
- Keep a driven run well under a minute and kill the app at the end.

## Capturing

- Window id via `CGWindowListCopyWindowInfo` from a tiny Swift helper (owner pid, layer 0, name "Campfire"), then
  `screencapture -x -o -l <id> out.png`. **Activate the app immediately before every capture** (`osascript` "set
  frontmost of (first process whose unix id is <pid>) to true", about 1.2 s, then restore the previous app): a window
  not in front fails outright or returns a stale frame.
- **Never capture the full screen or use `screencapture -R <rect>` as a fallback**: it photographs whatever is on top
  (once the owner's IDE). The one exception is recording a startup animation as video: `screencapture -v -V<s> -x
  -R<window rect> out.mov`, poll for the file, `ffmpeg -i out.mov -vsync 0 -vf scale=… f%04d.png`, diff consecutive
  frames with PIL `ImageChops.difference` (a long ramp is an animation, isolated spikes are relayouts), then delete the
  video.
- A capture is twice the logical size and includes the 28 pt title bar: logical y = (image y − 56) / 2.
- Short transitions (about 300 ms) are never caught (a capture takes about a second): temporarily raise the duration
  constant (e.g. `TAB_FADE_*_DURATION` in `TabFadeSpecs.kt`), loop captures, md5 the frames, revert.
- Everything silently stops when the display sleeps or the screen is locked ("could not create image"): check
  `ioreg -c IOHIDSystem` HIDIdleTime before assuming a bug.
- When a picture disagrees with the code, check state from outside (the isolated home's library and
  `preferences.json`) before believing the picture.

## Input

- **Do not trust synthetic clicks to land where the arithmetic says** (`osascript click at` and CGEvent both missed
  repeatedly); `key code 53` (Escape) and cursor warps work. CGEvent drags register rarely: verify drags on the
  Android emulator.
- CGEvent **scroll wheel** works: warp the cursor over the window and post
  `CGEvent(scrollWheelEvent2Source:units:.line:wheelCount:1:wheel1:-3…)` to `.cghidEventTap` in a loop. To reproduce a
  trackpad scroll-timing bug, post `.pixel` events with `kCGScrollWheelEventIsContinuous = 1`, `scrollPhase`
  began (1), changed (2), ended (4), and a decaying `momentumPhase` tail (1, 2, 3); wheel ticks and adb flings do not.
- **In-app driver** (the reliable way): a temporary `LaunchedEffect` in `app/desktop`'s main drives the view model
  (`selectTopLevelDestination`, the `navigator`'s `navigateBack`, its holders, …) with `delay`s and logs state. The
  JVM cannot run `screencapture` itself: have it create a marker file per step and wait for it to disappear while a
  shell loop (`ls dir/capture_* 2>/dev/null`; zsh glob qualifiers are disabled in the tool shell) captures and
  deletes the marker. Read the written `.cho` and `preferences.json` back: that proves the whole write path.
- **Navigation transitions**: the owner presses Escape about 450 ms after opening a song, inside the expressive spring,
  so interruptions are the common path. Test back during a push, open during a pop, and reopening the same song with
  the driver; `transition.isRunning` stays true about 400 ms after the motion looks finished. A back gesture started
  mid-push is checked on a real Android device as well (the desktop test missed the original glitch).
- **A touchscreen on the Mac**: the JetBrains Runtime turns a finger into `MouseWheelEvent`s with scrollType 2 (down),
  3 (move, rotation = pixel delta), and 4 (up), then a MOVED, PRESSED, RELEASED, and CLICKED burst for a tap; post them
  from the driver with `systemEventQueue.postEvent(MouseWheelEvent(deepestComponentAt, MOUSE_WHEEL, now, 0, x, y, 0, 0,
  0, false, type, 1, delta))`. The first run's welcome sheet covers everything, so run twice with the same home.

## Measuring

- Read pixels from captures with PIL.
- For a lazy list item's real position, log `onGloballyPositioned { it.positionInRoot().y }` from three items at
  different depths and read stdout (`animateItem` deltas show up there; desktop stdout is dense enough to follow a
  spring frame by frame).

## A sandboxed Mac App Store build, locally

A store-signed build only runs from TestFlight. Build the store configuration (`createReleaseDistributable`, or
`packageReleasePkg -x packageReleasePkg` so the configuration a `.pkg` turns on applies), re-sign it ad hoc with
`--options runtime` and the entitlements minus the two App ID keys, give it a bundle id of its own (e.g.
`com.pandulapeter.campfire.mictest`) so it gets its own container and TCC entry beside the owner's installed store
copy, and put it in `~/Applications`: from the scratchpad LaunchServices does not register it, so System Settings and
`tccutil` cannot see it.
