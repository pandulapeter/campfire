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

- **A played bar lasts one bar of the time signature, and its cells divide it evenly**: `| C G |` in 4/4 is two beats
  of each, `| C . . G |` three and one, two cells in 6/8 two dotted quarters. The module stays meter-free: a bar counts
  `cells`, a consumer scales by its bar length over them, or takes `chordSpans` and `strokeSpans` (fractions of the bar).
  The backing alone shortens a bar of a chart counted a cell to the beat (`| G . |` in 4/4: `ui/backing`'s `shortBarsOf`).
- A chord starts on its cell; `.`, `/`, and a `%` among other cells lengthen the chord before (`/` re-strikes nothing:
  the style decides what is struck); cells before a bar's first chord, and an empty bar, hold the chord before. `C~G`
  splits its cell evenly. `N.C.` and anything before the first chord is silence; a grid where no chord sounds plays its
  bars, silent (whoever plays them decides whether a text with no chord at all plays anything).
- An empty bar, and one of a `%` or a `%%`, counts the run's most common bar length in cells, which only the drawing's
  widths and a strum row's strokes under it go by. `%` plays the last heard bar again, `%%` the last two (the empty bar
  after it being the second, on its line or, where it ends one, the next chord line's first); both are lit where the
  sign is.
- `:|` goes back to the last `|:`, else to just after the last repeat, else to the start, and repeats once. An ending
  (`|1`, `:|2`) runs to the bar closing the repeat, where one does before the next volta or `|:`; a last ending, which
  closes nothing, is its own bar, and the repeat is over after it, so an outer repeat's ending can follow an inner one's
  last. A repeat followed by endings goes round until its highest one has played. `>` is layout only.
- A trailing count (`x3`, `3x`, `(x3)`) repeats a line without repeat signs that many times, and sets the passes of a
  line's last `:|` otherwise; counts are capped at 16 and a grid at 4,096 heard bars.
- A strum row (`|S`) gives its strokes to the bars of the chord line directly above it, bar by bar, cell for cell; a
  strum bar holding more cells than the bar above runs on into the next bars of the line (so does a `|s` row, which has
  no bar lines), the next strum bar starting where it stopped, and no stroke is past its bar or the line's last bar
  (`GridStrumRows`). A stroke lasts its share of its cell. A bar a sign repeats keeps the strokes it was heard with
  unless its own row has some, laid over the bar it plays. A strum row with no chord line above plays nothing.
- A volta is drawn as written (`|01` is `01.`); `|0` and a number past `Int` play as no volta.

## A song's grids

- **A grid is one `{start_of_grid}` … `{end_of_grid}` environment** (`ChordProGrids.gridsOf`, `PlayableGrid`): its lines
  are gathered whatever blank lines, comments, breaks, `{transpose}`, `{tempo}`, or `{time}` stand among them, though
  the song view cuts it into runs there, so a repeat across any of them plays as one. Two environments are two grids,
  one with no bar (a strum row alone, an empty one) is not offered, and a recalled chorus adds none.
- **One loop has one time signature and one tempo**: a grid plays at the `{tempo}` and `{time}` in force at its first
  line; one written inside it changes nothing heard.
- **A heard bar is matched to a drawn one** by `environment`, `line` (the parser's, over the environment, empty ones
  not counted), and `bar` (its index on the line); no cutting into runs changes them. A recalled chorus lights too.
- **Chord names are the given song's**, never transposed here. The song view reads each run's bars by itself, so a
  `%%` after a blank line, and an empty bar's width, are read per run there and per environment in playing.

## Sung over a grid, and hidden grids

- **`ChordProPlays.playsOf` is the one heard order** (the loop, the song's screen, the chord lane): each grid not hidden
  at its first line, each section's `SungOver` grid again at the section's first piece, a recall of a sung chorus once
  more. A play is named by its grid's `environment` and `sung` (the directive's ordinal, null at the grid's own place).
- **`{x_campfire_bars}`** (`SungOverDirectives`) belongs to the section running when read, else heads the next one
  opened (`SectionGroup`); the first readable one counts; ignored (no `SungOver`, no ordinal) in a section holding a
  grid line. Ordinals count the directives that took effect, in file order. A name is a grid's label, else for an
  unlabelled one its section's label, else its kind (`intro`); first match, any case, trimmed; none plays nothing.
- **`x_campfire_hidden="true"`** on a grid's start line (`GridSectionHiding`): any other value is shown.
- `ChordProSungBars` matches a section's chords to its grid's changes (neighbours of one name merged on both sides;
  silence inside the grid a change) for display alone.
- `ChordProSungSections` lists the lyric sections (no grid line) and writes directives, finding a section by the
  parser's own `SectionGroup`s, never by a second walk: a new one goes after the section's start line, or before an
  unnamed paragraph's first line. Relabelling a grid renames the directives that found it; removing it removes them; a
  groove renamed or removed reaches their `backing`, which counts as played.

## Writing: the chord lane

`ChordProGridWriter` reads and edits one grid of a text for the chord lane.

- **The lane is the written bars, never the heard ones**, named as `GridPlayedBar` names them, so the bar heard lights
  its lane bar. Repeats, voltas, counts, `%`, and `%%` stay as written, and an edit inside a repeat changes every pass.
- **Every other line and character is kept**; writing what was read, or anything twice, changes nothing.
- **A strum row (`|S`) keeps its strokes under their bars**: its bar goes and comes with the chord bar, and cells are
  spread over the strum bar's count where they divide it (`C G` over four strokes is `C . G .`). A `|s` row is left.
- The grid's last bar is never removed: a grid with no line would renumber the ones after it.

## Writing: sections

`ChordProGridSections` reads a text's grids as the named sections of a chart and edits them.

- **A section is a standard labelled grid** (`{start_of_grid: Chorus}`). A label is written as the plain argument where ChordPro's reader too reads it back
  as the label alone (`GridShapes.isPlainLabel`: no `"` or `=`, no space around it, nothing it takes for a shape, such
  as `4x2` or `2 Chorus`), else as `label="…"`. A start line holding attributes keeps them, the label among them, and
  a bare value's shape is made a `shape` attribute (`{start_of_grid: 2 Chorus}` relabelled `shape="2" label="Verse"`),
  so no relabelling or removed label drops a shape. A section's groove is an attribute of that line too (`backing/`).
- **Passes are the grid's own signs**: `|:` on its first bar, `:|` on its last, `x3` after it past two (a one-line grid
  counted without signs reads the same). A grid writing a repeat inside it, a volta, a count on another line, or other
  text after its last bar keeps its repeats as written: no number of passes says them, and a count followed by text is
  no count to the playback. Repeat signs replace the section's outer bar lines, so a final (`|.`) or double (`||`) one given a
  repeat is a plain bar line once the repeat is taken off.
- **A chart grows as a chart is written**: a bar appended ends the last row until it holds four bars (or the first
  row's number, where more), then starts a row inside the section's repeat.
- A section is moved by swapping it with its neighbour, whatever stands between them (a song's lyrics) staying put, one
  left open getting its `{end_of_grid}` so it takes no line in; a section removed takes one blank line with it; the
  last section is never removed.
- **A new section never lands inside a song's section** (`GridSectionPlaces`): one added after a grid inside a
  `{start_of_chorus}` goes after the chorus's end, and a chart inserted at a line (`withChartInserted`, above
  `chartLineOf`, a song's first section) goes before the start of the section or grid that line stands in.

## Writing: Chart from chords

`ChordProChartFromChords` reads a song's sections as they are sung (a recalled chorus again, under the recall's label
where it has one; the rest of a section a comment cut in two part of it; one with no chord left out) and the chords of
each lyric line, annotations and a chord row's marks dropped, and makes a section of a chart of each: a row per line
(`NewGridSection.rows`), each chord its bars, written in every one. A chord written again on the next line stays a bar of
its own. `sectionAt` finds the section at a caret (its environment, else its paragraph) for the editor.
