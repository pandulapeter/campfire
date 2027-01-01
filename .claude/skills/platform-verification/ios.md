<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# The iOS simulator

`simctl` has no verb for touches or rotation, and the obvious workarounds leak input into the owner's apps.

## Building and launching

- `xcodebuild -derivedDataPath` needs a scheme and the project ships none, so build with `-target iosApp` and
  `SYMROOT` / `OBJROOT` overrides (the line in `app/ios/CLAUDE.md`), then `xcrun simctl install` and `launch`;
  `xcrun simctl get_app_container <udid> <bundle id> data` gives the app's files. A full rebuild takes about 2.5 minutes.
- Since Xcode 27 there is no `Simulator.app`: the window belongs to
  `/Applications/Xcode.app/Contents/Applications/DeviceHub.app` (process name "DeviceHub"; "Device Hub", with a space,
  as the CGWindowList owner name), so every lookup or AppleScript targets it.

## Input

- **Touches go through SimulatorKit's HID client, never CGEvents** (CGEvents go to whatever window is under the cursor
  and once clicked into the owner's IDE). Build the helper with `xcrun clang -fobjc-arc -framework Foundation -framework
  CoreGraphics -o <scratchpad>/simtouch .claude/skills/platform-verification/scripts/simtouch.m`; then `simtouch <udid>
  tap x y | longpress x y [ms] | swipe x1 y1 x2 y2 [ms] | drag x1 y1 x2 y2 holdMs moveMs | pinch x y r1 r2 [ms]`, in
  portrait points, with no window needing to be open. A touch starting within 6 pt of a border is an edge touch (left
  is a back swipe, bottom the home gesture). Verified on Xcode 27.2 and iOS 27.2: tap, scroll, edge back, home swipe,
  long-press menu, icon drag, pinch; no landscape mapping. It uses a private API: if Xcode breaks it, re-check `nm -gU
  …/SharedFrameworks/SimulatorKit.framework/SimulatorKit | grep -i indigo`.
- Rotate with AppleScript against the simulator's own Device menu (`click menu item "Rotate Left" …`), not a synthetic
  keystroke: it targets one app and fails loudly.
- On Xcode 27.3 touches are accepted but never arrive while DeviceHub runs, and quitting it shuts the simulator down:
  boot the same one again without it. The Device menu is then gone, so rotate by sending the orientation through the HID
  client too.
- The web build runs in the simulator's Safari too: serve `productionExecutable` on localhost (`.wasm` as
  `application/wasm`) and `simctl openurl`.

## Capturing

- The screen sits inside the bezel, so window fractions are not screen fractions; find the screen's rectangle from the
  bounding box of the app's background pixels in a window capture. `xcrun simctl io booted screenshot` gives the
  unrotated framebuffer (rotate with `sips -r`).
- Store-quality shots: a Release build (`-configuration Release`), iPhone 17 Pro Max (1320 × 2868, the 6.9" size),
  `xcrun simctl status_bar <udid> override --time 9:41 --batteryState discharging --batteryLevel 100 --operatorName ""`
  (again after every reboot). If 9:41 shows as "09:41", the simulator's region is the cause: `simctl spawn <udid>
  defaults write -g AppleLocale en_US`, then shut it down and boot it.

## Widgets

Use a throwaway simulator (`simctl create`, deleted after), so no other session's is touched. Home swipe from y = 872,
long-press empty space, the top-left button, Add Widget (a keyboard tip may pop up first: Continue), Campfire, swipe the
gallery sideways to the kind and size, Add Widget, then the top-right check. The home swipe after a reinstall lands on
page 1, so swipe to the widget's page. `sips` crops centred whatever `--cropOffset` says: read full shots. A
`.disabled` `Button(intent:)` in a widget passes its tap to the widget's link.

## The iPhone Duo

- It needs the iOS 27.1 runtime, which the Xcode 27.1 beta (`/Applications/Xcode Beta.app`) does not ship:
  `DEVELOPER_DIR=".../Xcode Beta.app/Contents/Developer" xcodebuild -downloadPlatform iOS -buildVersion 27.1` (7.85 GB).
  The default Xcode's runtime cannot run the Duo. Find the device with `xcrun simctl list devices | grep -i duo`.
- Build with the beta toolchain (the recipe above with `DEVELOPER_DIR` set; it produces a Release `.app`).
- It has two displays, the cover (1398 × 2034) and the inner one (2007 × 2853); capture the inner one with `simctl io
  <udid> screenshot --display=<its id>` (`A0F52D59-E4B5-490C-B378-52EEF7154573` on the owner's machine).
- It boots folded; unfolding and rotating are only in Device Hub's UI, which exposes no menus to AppleScript, so ask
  the owner to do it.
- Landscape and unfolded it has insets of 16 pt at the top, 34 pt at the bottom, and 84 pt on the right, and draws no
  home indicator; `SystemChrome.IPhoneDuo` matches this.
