<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a song's fullscreen mode filling the screen on Windows

The mode hides Campfire's own bars on Windows, but the window does not fill the screen: `ComposeWindow.fullscreen()`
(`WindowFullscreen.kt` in `:app:desktop`) answers null there. To be done on a Windows machine.

`WindowPlacement.Fullscreen` is no way to do it: it is AWT's exclusive full screen on Windows, which throws as it is left on
a screen unplugged. The app's window has to stay the same window, since it holds the view model, the title bar's hooks, and
the input's listeners.

## Ways to try, in this order

1. **By bounds alone**, with no native code: the window's bounds set to its screen's and its invisible resize borders
   beyond them, the JetBrains Runtime's window buttons hidden by the custom title bar's `controls.visible` property, and
   the title bar's strip gone (`TitleBarInsets`). To find out: whether Windows takes that for a full screen window and puts
   the taskbar behind it, or needs `isAlwaysOnTop` while it has the focus.
2. **Its frame taken off by the system**: `WS_OVERLAPPEDWINDOW` removed and put back around `SetWindowPos`, in a small
   native library built as the web view helper is, against the custom title bar's own handling of the frame.
3. **Another window**, the view model's store and the saved state held above it.

## What has to hold

- The song, the page, the scroll, and a playing backing or click are kept.
- The taskbar is covered, and the window goes back to the same bounds, maximized or not.
- Its screen unplugged does no harm.
- The saved place of the window is left alone: `rememberPlacedWindowState` takes `isScreenFilled` for that.

`SongFullscreenWindowTest` (`./gradlew :app:desktop:audienceWindowTest`, also in CI's Windows job) checks the window's part
as soon as `fullscreen()` answers something. Run the app at 150 % scaling and with a second screen too, with a library of
its own (the `platform-verification` skill's `desktop.md`: on Windows that takes `APPDATA` and `LOCALAPPDATA`).
