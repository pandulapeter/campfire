<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation:feature-audience

The audience screen's page (`ui/screens/audience`) and the sheet that chooses where it is shown (`ui/dialogs/audience`).
What it shows and its state are `:presentation:state`'s `ui/audience`, written by song details
(`ui/screens/songDetails/audience`).

- **The page draws an `AudienceFrame` and nothing else**: no preference, no library, no ChordPro. On the web it is
  another page than the app's, which has none of them. What the Preferences leave out is left out by the sender.
- **Black outside a song and in a blackout, on a light page too**: a blackout is there to darken the room. The background
  follows no theme, light or dark, which can change by itself in the middle of a song.
- **It is never cut short.** A page too long for the audience's screen is set smaller, never
  clipped or paged: the performer has nothing to steer it with.
- **A tab or a staff is never drawn, only the chords written over it, as a grid, and only with the chords on**: one with
  none keeps its heading alone, never chords guessed from its notes or frets.
- **It shows the performer's whole page and nothing smaller** (the owner's): a section or a line shown alone follows the
  song only while something plays it, and whoever plays without a backing had to keep telling the screen where they are.
- **The section played stands out only while a backing plays it, never by a guess**: the others dim, nothing moves or
  changes its size, and with nothing of the page played the whole of it is bright. A frame that differs in its played
  sections alone must not set the page again.
- The page is laid out on the thread that draws the performer's on most platforms, so it is measured once, fitted by
  arithmetic, and set in pieces of a few milliseconds a frame. A text laid out inside the size search would be felt.
- One text size per song, with its chords or without, where it nearly fits (`KEPT_SIZE_RATING`), but for a page whose headings or title were
  just switched on or off, which would seem to do nothing; and no motion on a screen just connected.
- **Strokes drawn on a song are not shown**, whatever the Drawings switch says: they are the player's notes to themselves,
  placed on a page laid out otherwise.
- **It never holds the user, and its window is the system's to manage**: one like any other, listed, focused, and switched
  to (Cmd+`, Alt+Tab), never kept on top nor made unable to take the focus so that the pedal goes on working: the keys
  pressed over it are handed to the app instead. **Escape is one of them** (desktop): the performer cannot see which window
  has the focus, so a press meant for the song must not change the audience's window. It leaves that window's full screen
  only where that hides the app (over the app's own screen, or the app minimized), who presses it there being stuck
  otherwise, and on Wayland, where no window knows its screen. Elsewhere it is left by a double click, the system's own
  control, and the app: the sheet's New window, and the pill's Stop. On macOS it fills a screen by the system's full screen, never raised over
  the menu bar and the Dock. macOS switches neither to a window in full screen nor from it, so there Cmd+` is the app's to
  answer; picking the target it is on already raises it, on every desktop.
- A platform offers only a route proven on it, and one with none (iOS before 27, a browser on a touch-only device) leaves
  the controller's targets null, which takes the menu entry, the key, and the switch in Settings away.
