<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# grid

A grid's bars, as written and as heard. **`ChordProGridBars` is the one reading of where a bar begins and ends**: the
song view's `GridBars` (`:presentation:song-view`) draws from it and `ChordProGridPlayback` plays from it, so drawing and
playing never disagree about a bar, its bar lines, its volta, or what a `%%` covers.

## Playing order

ChordPro says what the signs are, not how a chart is played; these are Campfire's answers:

- A cell is a beat. A chord starts on its cell; `.`, `/`, and a `%` among other cells lengthen the chord before (`/`
  re-strikes nothing: the style decides what is struck); cells before a bar's first chord, and an empty bar, hold the
  chord before. `C~G` splits its beat evenly. `N.C.` and anything before the first chord is silence, and a grid where
  nothing sounds plays nothing.
- An empty bar, and one of a `%` or a `%%`, lasts the run's most common bar length. `%` plays the last heard bar
  again, `%%` the last two (the empty bar after it on its line being the second); both are lit where the sign is.
- `:|` goes back to the last `|:`, else to just after the last repeat, else to the start, and repeats once. An ending
  (`|1`, `:|2`) runs to the bar closing the repeat, where one does before the next volta or `|:`; a last ending, which
  closes nothing, is its own bar, and the repeat is over after it, so an outer repeat's ending can follow an inner one's
  last. A repeat followed by endings goes round until its highest one has played. `>` is layout only.
- A trailing count (`x3`, `3x`, `(x3)`) repeats a line without repeat signs that many times, and sets the passes of a
  line's last `:|` otherwise; counts are capped at 16 and a grid at 4,096 heard bars.
- A strum row (`|S`) gives its strokes to the bars of the chord line directly above it, bar by bar; a bar a sign repeats
  keeps the strokes it was heard with unless its own row has some. A strum row with no chord line above plays nothing.
