<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/workbench

The Backing screen's workbench and its parts (the step grid and its tracks, the chart part), shared with the song
editor's Visual pane and a song's style sheet; the screens' own rules are in `ui/screens/backing/CLAUDE.md` and
`ui/screens/songEditor/CLAUDE.md`.

On the Visual pane only the song's own values are pinned: play and stop are the editor's floating button, the editor's bar holds the text's
history, and the editor's own stepper is the song's key. With the Backing tracks off: the chart part alone, nothing
lit, no style, tempo, or Chart heading.

## Styles of a song

- **A song's style sheet is built of the same parts, never of flags on `BackingWorkbench`.** A song's styles carry no
  `*`, and its starting points mark no row of the picker; a pick pours into the style, keeping its name. A song keeps
  every style it holds (`LaneEdits.keepsStyles`), so its chips list the styles nothing plays too. The sheet's Undo and
  Redo keys are not heard, the sheet taking one key of its own.
- **A song's style is edited in one way, on the song editor's Visual pane alone** (song details only plays it): the
  pane opens the song's style sheets rather than editing a style on the page. The capo, tempo, and time signature are
  the pane's pinned row (`SongValuesRow`), so the page has no Tempo part or time signature pill of its own. The
  Styles part is always shown whole (nothing folds).
- **From `WindowSize.EXPANDED`, with the backing shown**, or for a song opened with no backing only where
  its own half is no phone's width (backing made since gets the panel as the pane is next shown, never under the
  player's hand), the Styles part is a pinned side panel at the end edge, the song scrolling beside it on its own;
  crossing the width travels in stages (`SongPanelMotion`). A style sheet open as the panel arrives closes itself, its
  edits written, and the panel shows its style: never one style in both. A song's part picks its style from the style
  chip on its head alone, its sheet offering none.
- **The automatic style picked has no editor**: it says the song has no style of its own and offers Choose and New
  style.
- **"Play this style on repeat"** plays the style alone (from the next beat where the song plays). Any stop ends it, so the
  floating button always starts the whole song; a part's play button, the panel leaving, and Remove end it too.
- The chip of the style heard shows a dot in its style mark's place; the parts' chips do not, their play buttons
  showing which plays.
- **One place names the style**: the Backing screen's style part is headed Style alone, its pill naming the style
  (`*` while it differs from the version picked or saved); the style sheet's title names it, no heading under it.

## The step grid

- **A sequencer in every language**: the rows, heads included, and the chord lane's bars run from the left even in
  Hebrew, as the playhead, the chord names, and the file read; the value strip, the heads' names, the dropdowns, the
  footer, menus, and sheets keep the app's direction.
- **All of a pattern's bars in one sideways row**, a row per track, its head pinned; a cell is at least 33 dp (a bar of
  eight beside the head at 360 dp at the default text size). The rows scroll sideways together, never paged and with
  no overscroll (which would pull one row out of line). A strummed track's cells show the song page's strokes, display
  only: the file keeps `x u m`. The grid spans the tracks' least common multiple (each loops by its own), a shorter
  track drawn repeated; editing a repeat writes the track out that long, only the bar touched differing (the owner's).
  A fill is the exception: the file holds one bar of it, so editing any copy edits that bar.
- **One resolution for the whole style**, the coarsest the most tracks it can edit divide into, so a pick sticks. A
  coarser track is spread over it and written back as it was until it is edited; an edit writes that track at the
  grid's resolution, every other line as it was.
- **Steps per beat** writes every track the grid edits at that resolution, so the choice is the style's; a step whose
  time the new grid lacks is dropped. One undo step, never confirmed; the dropdown says under a choice that it would
  drop a sounding step.
- **A track the grid cannot edit says so** ("Not editable here") and plays as written; the pattern's length leaves it
  as written.
- **A tap writes the track's current value**, and a tap on a cell already holding it rests it, so a run of steps is a
  tap each. The current values are per track by its key (so a fill inserted shifts nothing) and per style, never
  written. A pick from a cell's dropdown writes that step alone, the current value staying the strip's, so a value used
  once never turns later taps into it.
- **The playhead** is worked out from the last beat heard and the tempo, woken a step at a time and idle on the beat's
  last step (a frame loop never lets a UI test idle); nothing per step from the audio thread, none in the count-in.
  Read only where drawn: a step recomposes and lays out nothing. Nothing scrolls after it, away from an edit. The editor's
  Text pane's highlights are read off the main thread from the settled text, none while typing is unsettled; they light the steps
  of whichever style of the text the bar plays (a section's too, never only the song's), counted finely enough for all.
- **An edit recomposes only what it changed**: the grid's classes are `@Immutable` and the lit step and the lane's lit
  bar are keyed without the loop (new on every edit), so a cell tap recomposes its own row alone.

## The tracks

- **A head's name** is the instrument, then the file's own track name, else its number among its instrument's tracks
  from the second on; broken only between words.
- **Mute, solo, and volume are never written into a style**: the format has no per-track level. The Backing screen's
  volumes are kept with its draft, its mutes and solos only for the session. Kept per style; picking a style clears the replaced style's.
- **What is lit is heard**: a track the mix silences (muted, or left out of a solo) is faded whole, its cells with its
  head, and the playhead never lights it; its cells stay editable.
- **The instrument, Add track, Move up, Move down, and Remove are written** into the style: Add track is disabled at eight tracks (the
  screen's limit, not the format's: a style with more plays as written); a melodic track moved onto a drum strikes
  where it struck and rests where it held, a drum moved onto a melodic instrument keeps its hits as chords struck.
- **A fill** is a row right after its track, its one bar drawn under every bar of the grid. Removing a track, moving it among the others, or moving it to
  another instrument takes its fills along, so a fill is never moved by itself; the pattern's length leaves a fill one bar. A track of an instrument Campfire does not play is headed by
  its header as written, and its sheet keeps the instrument choices, so it stays fixable.
- **Swing** is shown only where the style can swing (not the automatic style, nor a resolution with no off-beats); a
  run of presses is one undo step.
- **No strum track is offered**: the chord lane does not show or edit a grid's strum row, and a strum is written in
  steps with `u` and `m`; one written by hand plays the strum row and is "not editable here".
- **A pattern is any number of bars**, stepped a bar at a time up to 16 (one written longer by hand is drawn whole and
  shortened here), never typed: a digit on the way would cut the pattern. A longer one goes on as it played (its
  shortest run of bars coming round) until the new bars are edited, a shorter one keeps its first bars; a run of
  presses is one undo step. The footer's pills wrap each whole to a line of their own, never cut to nothing.
- **On a wide window the rows of controls are capped at the start edge** (`PART_HEAD_MAX_WIDTH`); the step grid's rows
  and the chord lane keep the whole width.
- Breadcrumbs never say what a cell holds; no volume.

## The chord lane

- **Every edit is written into the draft's text** (`LaneEdits`); the bar lit is the beat's. A song's ABC tunes are
  performed from the draft, which the editor's typing reaches once it rests, so a tune is performed again only then.
- **A song's section's meter is its own** (none on the Backing screen): its style pickers offer that meter's styles; the
  meter pill is the song's, refitting only the styles of the song's meter. A section's new meter takes away a style it
  names that is not of it, so its head names what plays; the picks of one opening of its sheet are one undo step, each
  worked out from the draft it opened on, so a meter picked and picked back takes nothing away. A run of one section's
  tempo steps is one undo step. The lit step counts the bar by the beat's own meter.
