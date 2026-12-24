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
- **It is never cut short.** A page, or a section shown alone, too long for the audience's screen is set smaller, never
  clipped or paged: the performer has nothing to steer it with.
- **Where the song is is known, never guessed by a timer**: from what is heard (a backing, a tab, a tune, the song
  scrolling by itself), else the first section of the page the performer stepped to, else the whole page. The sender
  decides which it is and the page draws what it is told, so that a receiver needs no rule of its own.
- **Only the preview over the performer's page moves the audience without it**, never a touch of that page, which turns it.
- By the section or by the line, the frame holds the whole song and the place in it, and the song is set once: a line is
  there the moment it is sung. A frame that differs in its place alone must not set the song again.
- The page is laid out on the thread that draws the performer's on most platforms, so it is measured once, fitted by
  arithmetic, and set in pieces of a few milliseconds a frame. A text laid out inside the size search would be felt.
- One text size per song and mode where it nearly fits (`KEPT_SIZE_RATING`), but for a page whose headings or title were
  just switched on or off, which would seem to do nothing, and for a section much longer than the rest, which would make
  all of them small; and no motion on a screen just connected.
- A line moves up only to one already on the screen, one movement at a time whatever it interrupts; any other place is a
  page turned, never scrolled to.
- **Strokes drawn on a song are not shown**, whatever the Drawings switch says: they are the player's notes to themselves,
  placed on a page laid out otherwise.
- **It never holds the user, and its window is the system's to manage**: one like any other, listed, focused, and switched
  to (Cmd+`, Alt+Tab), never kept on top nor made unable to take the focus so that the pedal goes on working: the keys
  pressed over it are handed to the app instead. On macOS it fills a screen by the system's full screen, never raised over
  the menu bar and the Dock. macOS switches neither to a window in full screen nor from it, so there Cmd+` is the app's to
  answer; picking the target it is on already raises it, on every desktop.
- A platform offers only a route proven on it, and one with none (iOS before 27, a browser on a touch-only device) leaves
  the controller's targets null, which takes the menu entry, the key, and the switch in Settings away.
