---
name: platform-verification
description: How to launch, drive, capture, and measure Campfire on each platform from a Claude Code session to see a change working — the desktop app, the Android emulator (and the smallest supported screen), a real Android device for profiling, the iOS simulator (iPhone Duo and widgets too), the web build in Chrome and mobile Chrome, a Linux VM, and live sync tests — with the pitfalls that each cost a session once. Invoke this skill WHENEVER you are about to run, start, drive, screenshot, profile, or test the app on a platform (or ask the built-in run skill to), or to test sync end to end. Not for the store images (store-screenshots), the website images (website-screenshots), or the offscreen UI tests (tools/screenshots/CLAUDE.md).
---

<!--
 This file is part of Campfire.
 Copyright (c) Pandula Péter 2017-2026.
 https://github.com/pandulapeter/campfire

 This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 If a copy of the MPL was not distributed with this file, You can obtain one at
 https://mozilla.org/MPL/2.0/.
-->

# Seeing a change on a platform

First decide whether to look at all: while a look is being iterated on, only compile and hand it over; the owner looks
faster than a session can (`.claude/working-style.md`, Verifying). When a run is worth it, pick the platform by what is
being checked:

- **Layout and most behaviour**: render offscreen (`tools/screenshots/CLAUDE.md`: a UI test, or `:tools:screenshots:run`
  with `--semantics true` to read a screen as text), or the desktop app ([desktop.md](desktop.md)).
- **Touch and gestures** (swipes, long-press drags, pinch, insets, the keyboard): the Android emulator
  ([android.md](android.md)); synthetic desktop drags are unreliable. Sheets and anything with a text field are checked
  on the smallest supported screen with the keyboard up (same file).
- **Real-device performance**: [android.md](android.md), Profiling.
- **iOS**: the simulator, driven by SimulatorKit's HID path, never CGEvents ([ios.md](ios.md)).
- **The web build**: [web.md](web.md), including mobile Chrome with a real soft keyboard.
- **Linux** (WebKitGTK, X11 clipboard): [linux.md](linux.md).
- **Sync, shared links, synced preferences end to end**: [sync.md](sync.md), on the dedicated test accounts only.

## Rules for every platform

- **Never touch the owner's own instances or data**: their running Campfire (desktop, emulator, simulator), their real
  library, their accounts. Isolate the app's home, boot a second emulator or a throwaway simulator, and stop only the
  processes you started, by pid or serial.
- **Never two iOS simulators at once**, across every agent of the session: shut one down before booting the next.
- **Mark every launch of a release build as automated**, or it is counted as an active device in the owner's usage
  figures: `CAMPFIRE_NO_UPDATE_CHECK=1` in the environment on the desktop, `--ez
  com.pandulapeter.campfire.NO_UPDATE_CHECK true` on Android, `-CampfireNoUpdateCheck YES` on iOS. The log then says
  `Update check: off for this launch`. Debug builds never check.
- **Never capture the whole screen**: capture one window, one device, or one page. Never send input that could land
  in another app (CGEvents on the Mac move the real cursor and click whatever is under it).
- **Read state before trusting a picture**: a screen read as text (semantics, `uiautomator`, the web's accessibility
  mirror), the files the app wrote, or `println` lines in the log are cheaper than a screenshot and prove more.
- **No Gradle beside a running app or render**: a jar rebuilt under a running JVM loses the classes not yet loaded
  (`NoClassDefFoundError`, `ClassNotFoundException`, `ZipException: invalid LOC header`), and an offscreen render
  still reports every image written; check `git log` for a concurrent session before a long run, grep the log for
  `Exception`, and look at every image.
- **Temporary hooks** (a driver `LaunchedEffect`, a window size from an env var, a raised animation duration) are
  reverted with `git checkout` before committing; they never land.
- Keep driven runs short and kill what you started at the end: the owner may be at the keyboard.
- Images the owner should see go into a named folder on `~/Desktop`, never a scratchpad path.
- The helpers are in `scripts/` here: `uisnap.py` (an Android screen as text) and `simtouch.m` (iOS simulator touches).
