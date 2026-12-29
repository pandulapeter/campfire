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

`WindowPlacement.Fullscreen` is no way to do it: it is AWT's exclusive full screen on Windows, which throws as it is
left on a screen unplugged. The app's window has to stay the same window, since it holds the view model, the title bar's
hooks, and the input's listeners.

## Steps

1. **Make the test able to fail.** `SongFullscreenWindowTest.withFullscreen` returns early on Windows, so every test in
   it passes there, in CI's Windows job too, without checking anything. Take the return out, have `isFillingScreen` ask
   on Windows for the screen's whole bounds (it accepts nine tenths of the height, which a taskbar leaves), and open its
   window with `extendContentIntoTitleBar()`, as the app's. They are seen failing on Windows, and land with step 3, never red.
2. **One answer for whether the window fills the screen**: `TitleBarInsets` (through `rememberIsFullscreen`) and the
   title bar's mouse listener (`TitleBar.kt`) ask `WindowState.placement`, which stays floating for a window filled by
   its bounds, so the strip would stay and a press on the song's own strip would drag the window. Both take the
   `isScreenFilled` that `SongFullscreenEffect` reports.
3. **By bounds alone**, with no native code: the window's bounds set to its screen's with its invisible resize borders
   beyond them, and the JetBrains Runtime's window buttons hidden by the title bar's `controls.visible` property. To
   find out: whether Windows takes a window with a frame for a full screen one, and puts the taskbar behind it, as it
   does the audience's frameless `CoveredScreen` (`AudienceWindow.kt`). Never `isAlwaysOnTop`: it would cover other
   programs, and `bringForward` changes it.
4. **Only if the taskbar stays**: the frame taken off by the system, `WS_OVERLAPPEDWINDOW` removed and put back around
   `SetWindowPos`, in a small native library built as the web view helper is, against the custom title bar's own
   handling of the frame. If that fails too, the mode stays as it is on Windows, and this plan is closed with the reason
   in `app/desktop/CLAUDE.md`.

`WindowFullscreen.listen` has no event of the system's to go by here: it judges the window's bounds against its screen's
on the window's component and state events, as `X11WindowFullscreen` does from its resizes.

A song filling the screen is laid out once, for the window's new size and the bars' rest together, and glides there in
one move (`ResizedAsWindowLands`). That needs nothing for Windows but its `WindowFullscreen`, provided that `listen`
answers in the event that brings the new bounds, never a timer's while later: until it has, the bars are staged as the
window is resized, and the song sets off for one place and then another.

## What has to hold

The song, the page, the scroll, and a playing backing or click are kept. The window's saved place is left alone
(`rememberPlacedWindowState` takes `isScreenFilled` for that).

| Situation | Behaviour |
|---|---|
| Entered from a maximized window | Restored, then filled; maximized again on leaving |
| The audience screen shown on another screen | Fills all the same, which it does not today: `SongFullscreenEffect` asks `canFillMacScreen` everywhere but on Linux, and is to ask it on macOS alone |
| Win + Down, Win + an arrow, or a drag out of it | Leaves the mode, as macOS's green button does |
| Minimized, Win + D, or Alt + Tab | The mode stays, and the screen is filled again on return |
| Its screen unplugged, or its resolution or scaling changed | Filled again on the screen it is on now |
| The app closed while it fills the screen | Opens next at the bounds from before |
| Another screen of the app over the song | Lets go of the full screen until it is gone |

Run the app at 100 % and 150 % scaling and with a second screen too, with a library of its own (the
`platform-verification` skill's `desktop.md`: on Windows that takes `APPDATA` and `LOCALAPPDATA`).
