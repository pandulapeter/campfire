<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: fullscreen mode for song details

**Status:** started on 2026-12-28. Decided by the owner: entered from the app bar rather than the step buttons' column, a
slim strip in the app bar's place, the setlist's pager bar hidden, and a real full screen on every desktop, never a
maximized window.

## Goal

The song gets the whole screen: no app bar, no dock, no pager bar, and nothing of the system's where the platform lets the
app hide it.

## The mode

- **Entered** by an app bar button, which goes into the overflow menu as the bar narrows, and by F. Never in an import
  preview, nor while the song is drawn on; drawing is not offered in the mode, its tools needing the app bar.
- **A strip, about 28 dp, takes the app bar's place**: the title, the sounding key and the capo at its start, the way out
  at its end. In a setlist the song's place leads it ("3 / 12"), and the press that asks before the next song turns it
  into that song's name, as the pager bar does. It is the same for every song, so paging moves nothing.
- **The column (or row) of step buttons keeps everything it has**: steps, dots, auto scroll, the backing's play and stop.
  The way in is not there because a song that fits the screen has no column, and hiding the bars makes more songs fit.
- **A running click plays on.** M still starts and stops it.
- **Back and Escape**: what plays stops first, then the mode ends, then the song is left. `ScreenPlayback` holds one
  handler, so the mode needs a place of its own in that order (`Navigator.navigateBack`), and a back handler that keeps a
  predictive gesture from previewing the screen leaving.
- **It belongs to the screen it was started on**: kept through a setlist's songs, a rotation, and the activity created
  again; not a preference, and gone with the screen. While another screen covers the song the system's full screen is let
  go of, the mode kept.
- **The change is staged** as the dock's is: what leaves fades, the height glides, what arrives fades in, and the reading
  anchor keeps the reader's place.

## The system's full screen

**The app's mode is the one source of truth; the system's full screen follows it.** Each platform reports two things back:
that it filled the screen for the mode, and that the user has since left it, which ends the mode (the green button, the
browser's Escape). A window already in full screen is not the mode's, and is left as it was. The system's full screen
entered by itself (the green button, F11) never starts the mode, and one refused leaves the mode on without it.

| Platform | How | To watch |
|---|---|---|
| Android | Both system bars hidden, shown for a moment by a swipe | `CompactKeyboardEffect` also hides and shows the status bar; the bars may come back while a sheet is open, which is accepted |
| iOS | Status bar and home indicator hidden, edge gestures deferred | The Swift controllers around Compose's decide these |
| macOS | The system's full screen, as the audience window's | A toggle during its animation is ignored; with all screens in one space it would black out the audience's screen (`canFillWithSystemFullScreen`) |
| Linux | The window manager's full screen of the same window (`_NET_WM_STATE_FULLSCREEN`), asked by the call the JDK makes for the window's other states | The app is an X11 one in a Wayland session too |
| Web | The browser's, on the page's root element, asked for within the press | Opening another window or tab may end it; iPhones fill the screen with videos alone, so only Campfire's own bars go there |
| Windows | A window with no frame over the whole screen | Below |

### Windows

`WindowPlacement.Fullscreen` is AWT's exclusive full screen there, which the audience window avoids: it throws as it is left
on a screen unplugged. That window is closed and opened again with no frame instead, but the app's own holds the view
model, the title bar's hooks, and the touch, focus, and Escape listeners. So the same window is to fill the screen, behind
`WindowFullscreen` (`ComposeWindow.fullscreen()` answers null on Windows until then, the mode going on without it). In the
order to try:

1. **By bounds alone**, with no native code: the window's bounds set to its screen's and its invisible resize borders
   beyond them, the JetBrains Runtime's window buttons hidden by the custom title bar's `controls.visible` property, and
   the title bar's strip gone (`TitleBarInsets`). To find out: whether Windows takes the window for a full screen one and
   puts the taskbar behind it, and whether `isAlwaysOnTop` while it has the focus is needed for that.
2. **Its frame taken off by the system**: `WS_OVERLAPPEDWINDOW` removed and put back around `SetWindowPos`, in a small
   native library built as the web view helper is, against the custom title bar's own handling of the frame.
3. **Another window**, the view model's store and the saved state held above it.

It must keep the song, the page, the scroll, and a playing backing or click; cover the taskbar; return to the same bounds,
maximized or not; survive its screen unplugged; and leave the saved place (`rememberPlacedWindowState`) alone, which takes
`isScreenFilled` for that. `SongFullscreenWindowTest` states most of it and runs on Windows as soon as `fullscreen()`
answers something there (`./gradlew :app:desktop:audienceWindowTest`; `app/desktop/CLAUDE.md` and the
`platform-verification` skill's `desktop.md` say how to run the app with a library of its own, which takes `APPDATA` and
`LOCALAPPDATA`); a display scaled to 150 % and a second screen are worth a run each.

## Steps

1. Done: the mode on every platform, with no system full screen.
2. Done: Android, iOS, macOS, Linux, and the web.
3. **Windows**, by an agent on a Windows machine, as above.
