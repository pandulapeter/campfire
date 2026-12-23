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
  another page than the app's, which has none of them.
- **It is never cut short.** A page too long for the audience's screen is set smaller, never clipped or paged: the
  performer has nothing to steer it with.
- The page is laid out on the thread that draws the performer's on most platforms, so it is measured once, fitted by
  arithmetic, and set in pieces of a few milliseconds a frame. A text laid out inside the size search would be felt.
- One text size per song and mode where it nearly fits (`KEPT_SIZE_RATING`), and no motion on a screen just connected.
- **Strokes drawn on a song are not shown**, whatever the Drawings switch says: they are the player's notes to themselves,
  placed on a page laid out otherwise.
- **It never holds the user**: a filled screen can always be left the system's own ways (switching apps, the menu bar), and
  no window of it stands on top of the screen the app is on. On macOS it is the system's full screen, never a window
  raised over the menu bar and the Dock.
- A platform offers only a route proven on it, and one with none (iOS before 27, a browser on a touch-only device) leaves
  the controller's targets null, which takes the menu entry, the key, and the switch in Settings away.
