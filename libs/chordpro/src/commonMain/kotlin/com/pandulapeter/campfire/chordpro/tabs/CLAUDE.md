<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# chordpro/tabs

- `ChordProTabTransposer` moves frets, not the tuning: a run moves as a whole, **by octaves if a fret would leave the
  neck**, and one that fits no octave is left alone rather than half moved. Only staff lines are fretted.
- A line that is not a staff line is a chord row when every word on it is a chord name or a marker, the rule the viewer
  draws rows by; a row of chords and lone dashes, one per beat (`D - - - A - - - x2`, its markers but a bare number
  too), is such a row, never a staff, unless its one chord is a bare note (`B - - - -`, a spaced-out staff's fretless
  string); the transposition, the chord list, and the editor's colours all read it so. The viewer asks it in the
  reader's notation (`isChordLine`): a step is a chord name only in its own numbering, so a count (`1 & 2 &`) and
  `Sa Re Ga Ma` are words in any other; a Latin name is one in every notation, since a file may be typed in it.
- `ChordProTabColumns`: a column widens or narrows on every line by exactly what its widest fret gained or lost, never
  borrowing a neighbouring dash, so **transposing up and back gives back the same text**, and an author's padding stays.
- **A tab's selector is a condition like any other** (`ChordProConditionals.resolved`): one for another instrument is
  left out whole, nothing in its place, and so is a delegated environment's (`{start_of_abc-piano}`); one that holds
  keeps its selector, the staff's instrument. `ChordProTabs` only writes the notices.
- **A staff's string names are its tuning**; an unnamed staff is in the standard tuning `TabPlayer.assumedTuning` picks.
  Retuning happens in the same move as the transposition, so one octave decision covers both. A run that cannot be
  moved is shown as written, transposition only. **Text transposition and notation conversion never retune.**
- `TabNotice` records only judgment calls (octave move, another instrument, failure); a `hidesTabs` instrument
  (keyboard, violin) gets a notice in place of every tab.
- `ChordProTabWrapper` cuts a run into rows (**nothing scrolls sideways**: songs are read with an up/down pedal), every
  line at the same columns, never inside a cluster (`Graphemes`). A bar cut prefers one no chord name or word
  crosses, in the row's second half only (else the last bar that fits). `wrapLines` marks every piece of a staff
  line as one, since a short piece (`--|`) no longer passes `isStaffLine` by itself.

## Playing a tab

- `ChordProTabPlayback.tabsOf` reads the song as parsed, never moved for a reader: a tab is heard as written, on its own
  instrument, in its system's tuning (`ChordProTabRetuner.systemsOf`, the one reading the retuning uses). Its rules are
  the object's KDoc; **a bar the columns do not settle (`TabBarLattice`) plays no notes** but keeps its length and chords,
  so a sloppy tab is silent rather than wrong. Why is `TabSilence`, the one source of every explanation; the Text pane
  marks only tabs that play (`TabProblems`), the Visual pane's chip explains every one, and song details none.
- **Fret numbers sharing a column are one moment heard** (`10` over `-8`), but as many as they start at in `TabDrawnBars`:
  the strokes in song files are numbered by those, and a move may part them, so never merge them there.
- `{x_campfire_tab: play="false"}` and a style line inside a tab are read into every line of it
  (`ChordProLine.Tab.isPlayed`, `style`) wherever they stand in it, never into the metadata; one outside a tab, or in a
  tab holding no line, says nothing. **A tab plays at its place by default**; `play="false"` leaves it a demonstration,
  played only from its chip, and `play="true"` says what nothing says.
- `PlayableTab.plainRepeats` says where a repeat sign is read as a plain bar line (an unpaired `|:` or `:|`, a volta's
  number such as `1.` over the staff), for the editor's problems; `TabEnvironmentSpan` finds a tab's lines in the text
  by the parser's count, for its writers and problems.
- A bar and a moment are named by the source columns as written and the staff lines' indices among the environment's
  lines (blank ones not counted), which the drawing's moves and wraps keep in order: the drawing finds them again by
  reading its own lines the same way (`TabDrawnBars`, bar *k* of system *s*, column *i* of its moments), and `wrapLines`' rows
  say the run's line and columns each was cut from (`TabRowLine.columnOf`).
- **A played tab is a play** (`ChordProPlays.playsOf`, `PlayedTab`): at its first line, only where a bar of it sounds
  (`hasReadableBar`, so a sketch takes no time in the order), only where its selector holds for the reader
  (`ChordProConditionals.holds`), read only when a `TabPlayer` is given; every caller whose plays are matched to
  another's passes the same one (song details and the song editor the reader's, every writer and the chord lane's edits none). Its
  bars are its chords, `GridPlayedBar.isTab`, which the backing never shortens; a play's environment counts its own kind, so a play is named by
  kind and number. A section whose `{x_campfire_over}` names no grid is sung over a tab of that label (`grid/`'s rule):
  its notes under the lyrics, its chords lit over them. `UNTUNED_TAB_READER` reads a tab's bars and chords with no notes.
