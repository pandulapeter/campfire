<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Android

Touch and gesture behaviour can only be trusted on a real touch pipeline, so anything touch or gesture related is
checked on the emulator; the desktop is enough for layout. Insets are non-zero here, which edge-to-edge and keyboard
work needs.

## Booting beside the owner's emulator

- The owner often has their own emulator running (e.g. `Resizable_Experimental` with a 1344 × 2992, density 480
  override, usually `emulator-5554`); `adb` then refuses with "more than one device". **Run `adb devices` before
  booting**: a wait on a plain `adb shell getprop sys.boot_completed` returns at once on theirs, and later commands
  land on their device.
- Start ours with `~/Library/Android/sdk/emulator/emulator -avd <name> -no-snapshot-load -no-boot-anim -read-only &`
  (read only, so it runs beside other instances and nothing persists; add `-no-window -port 5580` to run headless),
  find its serial (`adb -s <serial> emu avd name`), `export ANDROID_SERIAL=<serial>` in every command, and wait on
  `adb -s <serial> shell getprop sys.boot_completed`. Shut it down with `adb -s <serial> emu kill`; leave theirs alone.
- The AVDs (`emulator -list-avds`): `Medium_Phone` (API 30, a Play image, starting with an older install and its
  grants, so uninstall first for a fresh state) and `Resizable_Experimental` (API 37.1). If the owner's own emulator is
  `Medium_Phone` itself (not read only), it blocks a second one: boot `Resizable_Experimental -read-only -no-window`.
- Another session's `./gradlew installDebug` installs on *every* attached device and kills a run mid-test; if a build
  appears from nowhere (`dumpsys package … lastUpdateTime`), ask that session to install with `-s`.

## The smallest supported screen

360 × 640 dp, which leaves about 330 dp above the keyboard: every sheet, dialog, and anything with a text field must fit
it with the keyboard up (`presentation/CLAUDE.md`, the pinned height budget). Boot `Medium_Phone` (or any AVD other
than the owner's) as above, then `adb shell wm size 720x1280` and `adb shell wm density 320` (2 px per dp, so
screenshot coordinates are tap coordinates). Reset `wm size` and `wm density` before handing the emulator back.

## The app

- The debug build has the `.debug` suffix: install `app/android/build/outputs/apk/debug/android-debug.apk`, launch
  `com.pandulapeter.campfire.debug` (`adb shell monkey -p <id> -c android.intent.category.LAUNCHER 1`).
- Jump to a screen with its app link: `am start -a android.intent.action.VIEW -d campfire://tuner <id>` (the paths are
  `BrowserRoutes`').
- **Read the screen as text before taking a screenshot**: `adb exec-out uiautomator dump /dev/tty | python3 -I
  .claude/skills/platform-verification/scripts/uisnap.py` prints one line per node with text or an action
  (`View tap @403,2232`, `TextView "Setlists"`), with centres in device pixels to tap; the songs list's 46 KB of XML
  becomes under 2 KB. A dump takes about 4.5 s.
- Screenshots: `adb exec-out screencap -p` can fail (several displays); use `adb shell screencap -p /sdcard/x.png` and
  `adb pull`. Check `adb shell wm size` before converting coordinates from a scaled-down screenshot.
- `println` in shared code shows in `adb logcat` under `System.out` (too lossy for frame-by-frame logging).

## Input

- `adb shell input swipe x1 y1 x2 y2 ms` is a real touch gesture; run it in the background and screencap mid-gesture.
  A fast downward swipe at the top of a sheet's list dismisses the sheet: swipe slowly.
- **Long-press drags** (`longPressDraggableHandle`, setlist reorder, launcher icons) need `input motionevent` as a
  script pushed to `/data/local/tmp` and run with `sh`: `DOWN x y`, `sleep 1`, a loop of `MOVE x y` in about 40 px
  steps, `sleep 1`, `UP x y` (each `input` process takes about 200 ms, which paces the moves). `input swipe` moves
  before the press is recognised.
- **Pinch**: `adb root`, then `sendevent` on `/dev/input/event1` ("virtio_input_multi_touch_1"), protocol B,
  coordinates 0 to 32767: per finger `3 47 <slot>`, `3 57 <trackingId>`, `3 53 <x>`, `3 54 <y>`, `3 58 60`,
  `1 330 1`, then `0 0 0`; moves are slot and `3 54 y` pairs, then `0 0 0`; release with `3 57 -1` per slot and
  `1 330 0`. Push it as one shell script; `adb unroot` afterwards.

## Seeding the library

- `run-as … sh -c 'cat > file'` is denied even for the debug build. With root: `adb root`, `adb shell cp
  /data/local/tmp/x /data/data/<id>/files/library/...`, `adb shell chown <uid>:<gid> <file>` (the uid from `stat -c
  '%u:%g'` on the parent), `adb unroot`. Reading back with `run-as … cat` works without root; quote the whole remote
  command when a name has spaces. `pm enable` and `pm disable` on the app's own components need `adb root` too.
- On a Google Play image `adb root` is refused: `adb push x /data/local/tmp/`, then `run-as <id> cp /data/local/tmp/x
  files/...` (`cp` works where `sh -c 'cat >'` does not).
- The system photo picker is translucent: "Don't keep activities" destroys the activity under it only once the task
  goes to the background (Home, then back from Recents). API 30 Play images are too old for the photo picker backport.

## Profiling on a real device

Use the owner's Lenovo tablet (YT-K606F, Android 13) over USB, not their phone. It may sit behind its lock screen:
never unlock it; measure in the app through adb. Its Play release and `.debug` builds are the owner's: never
overwrite either.

- **A profileable copy**: temporarily give `release` `isProfileable = true` and `applicationIdSuffix = ".perf"`, and
  `-dontobfuscate` in `proguard-rules.pro` (reverted before committing); install it as Play does with `adb
  install-multiple -r android-release.apk baselineProfiles/1/android-release.dm` (`reason=install-dm`). Uninstall
  `.perf` afterwards.
- **simpleperf** is on the device: `simpleperf record --app <id> -g -f 2000 --duration N`, then `simpleperf
  report-sample --show-callchain` pulled to the host and aggregated in Python. Frames in `base.apk` are interpreted,
  in `base.odex` compiled ahead of time.
- **Perfetto**: `setprop persist.traced.enable 1` (reset to 0 after); the config goes on stdin (`perfetto --txt -c - -o
  /data/misc/perfetto-traces/t.pftrace`), a file in `/data/local/tmp` is denied. The trace processor is cached in
  `~/.local/share/perfetto/prebuilts`. The debug build emits Compose sections; R8 strips them from release.
- **Driving pitfalls**: a fresh install asks the layout and the capo chord-name questions over a song until Confirmed,
  and Back only dismisses them; answer both first or every other Back stays on the song. gfxinfo's histogram is too
  coarse for an A/B comparison: compare `Choreographer#doFrame` durations from interleaved Perfetto runs. A device
  slows as it warms over a long session, so only interleaved runs compare.
- Debuggable builds are never compiled ahead of time there (`compile -m speed` gives `quicken`): debug stutter is
  expected.
