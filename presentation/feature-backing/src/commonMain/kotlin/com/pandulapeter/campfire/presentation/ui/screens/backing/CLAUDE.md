<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/screens/backing

- **A main screen among the tools**, beside the Metronome (route `backing`), gone with the Backing tracks switch in
  Settings → Features. Nothing on it writes into the library: its
  state is the draft (`ui/backing`'s "The draft"), kept on the device.
- **Pinned**: what the draft is played as, the style and time signature pills (`BackingSettingsRow`), the style's giving
  up its width first, then at the end the list screens' layout: a `FloatingPill` of Undo, Redo, the click, and
  Preferences on the search pill's spot, play and stop on the New button's (M on a keyboard, `toggleMetronomeByKey`).
  Under it the page, within the 360 × 640 dp budget (the pill is no taller than the play button).
- **Two things, one page, both in sight** (the owner's, over tabs): **Groove** (the step grid) over **Chart** (the
  tempo, the key, and the chord lane), each a part headed by its name (`BackingPart`), scrolling together under the
  pinned controls; neither scrolls by itself. A tap on the bar scrolls the page to the top.
- **Each part shows what it writes**: the editor's Edit / Preview / Split beside its name (`ui/components/panes`, Split
  only where the editor offers it), each part's own choice, starting on Edit. A preview is read only, selectable,
  monospace, never wrapped, left to right in every language (`BackingTextPreview`): the Chart's is the draft without
  its style (`chartPreviewOf`: header and labelled grids, as a song file holds them), the Groove's the style block alone
  (`groovePreviewOf`, `ChordProBacking.linesOf`). Breadcrumbs: a pane picked (by the part's id).
- **A tab swap carries the pill over** as the search pill part (`TabChromeContent.CLICK`): it morphs into a list
  screen's search pill or the Tuner's reference pitch, and only fades beside a tab without one (the Metronome, Chords,
  Scales); play and stop is the New button part, as the Metronome's.
- **Preferences** (`ic_tune`, song details' menu entry's icon and name) is a button of the pill, not a menu of one
  entry: the sheet (`PreferencesContext.BACKING`: General, Metronome, and Backing) opens on the Backing page, where the
  backing's count-in and mix are; the dialog breadcrumb names it.
- **The time signature** pill opens the shared `TimeSignaturePicker` in a sheet; a pick rewrites `{time}` and refits the
  style by beats (`ui/backing`'s "The draft"). Picks in one opening of the sheet refit the style it opened on, so a
  meter browsed and put back loses no step.
- **The tempo and the key are the song's**, not the style's, so they head the chart part
  (`BackingSongControls`): the song's tempo pill, which gives up its minus and plus where the row cannot hold it whole
  (360 dp), keeping its typed value and Tap, decided by the width the row leaves it (`tempoStepperWidth`); and the
  editor's text transposition stepper (`TextTranspositionControls`), which moves the draft's grids and `{key}` a
  semitone at a time, as the editor moves a file, never relabels; one width for every key. A draft naming no key is in
  the key a song naming none is read in everywhere (`inferredKeyOf`); `?` only where none can be told.
- **Every sheet the screen hosts counts itself in as an overlay** (`CountAsOverlay`), so Escape and the browser's back
  close the sheet, never the screen behind it. A sheet's Remove is a plain text button (`SheetRemoveButton`).
- **Every edit is written into the draft's text and handed to the player** (`BackingPlayer.update`), from the next beat,
  the loop keeping its place.
- **The click** under a backing is the backing's own (`BackingPlayer.toggleClick`), always available: while the backing
  plays it sounds or silences the clicks on the running clock, while stopped it chooses whether they sound under the
  next one (the session's choice). It never starts a click alone, which would count the Metronome tab's tempo, not the
  draft's. Its mark moves with the beats heard (`rememberMetronomeIconBeat`), silent ones too. On the pill it is primary
  while sounding or chosen and the pill's quiet color otherwise; the color animates.
- **The style picker** is a dropdown of the built-ins of the grid's meter, each named by its file's English
  `name`; picking one loads a copy, never a link. A built-in is marked only while the draft plays it unchanged
  (`normalized()`): an edited or refitted copy marks none, and picking that built-in again is the reset. Where no
  built-in is of the meter (2/4, 5/4, 12/8), the dropdown says so in a line, once the built-ins are read; none is
  refitted.
- **Undo and Redo** (the pill's buttons, the editor's icons and names, each disabled with nothing to do, and Ctrl / Cmd
  + Z, Shift + Z, or Y, `undoBackingByKey`, never while a value is typed) step through the draft's history
  (`ui/backing`'s "The draft"), heard from the next beat; no snackbar and no confirmation of a style pick.

## The step grid

- **A sequencer in every language**: the rows, heads included, and the chord lane's bars run from the left even in
  Hebrew (`LayoutDirection.Ltr` around each row and the lane's `FlowRow`), as the playhead, the chord names, and the
  file read; the heads' names, the cells' dropdowns, the locked line, Add bar's tooltip, the footer, menus, and sheets
  keep the app's direction.
- **All of a pattern's bars in one sideways row** (`rowOf`), a bar line between each two. A row per track, its head pinned; a cell is at least 33 dp (a bar of eight whole beside the head at
  360 dp), the rows scrolling sideways together, never paged. Cells show the style's tokens, an accent `X`, a rest `·`;
  a screen reader hears the track, the step's number, and the dropdown's word for it (`stepWordOf`).
- **One resolution for the whole style** (`gridResolutionOf`): eighths, triplets, or sixteenths of the beat, the coarsest
  the most tracks divide into. A coarser track is spread over it (`spreadBars`: holds after a melodic step, rests after
  a hit) and written back as it was until it is edited; an edit writes that track at the grid's resolution, every other
  line as it was.
- **A track the grid cannot edit says so** ("not editable here") and plays as written: one on the strum row, one of an
  instrument Campfire does not play, one whose steps do not divide into the resolution, or one holding a step this
  version cannot read. Pattern bars leaves such a track as written.
- **A cell opens a dropdown** (`stepChoicesOf`, an `OverflowMenu`, the current choice marked): a rest, `R 3 5 7 8`, the
  whole chord, the held chord, and a hold, each a word and its token. A drum's tap toggles a hit and a rest instead, its
  long press, right click, or Shift + F10 opening the dropdown (a rest, a hit, an accent), which a screen reader also
  offers as actions.
- **The playhead** is worked out from the last beat heard and the tempo (`litStepOf`), woken a step at a time and idle
  on the beat's last step (a loop per frame never lets a UI test idle); nothing per step comes from the audio thread.
  None in the count-in; the bar lit is the pattern's bar the loop plays (`BackingLoop.barsIntoSection`) round the
  longest pattern. The lit step is a state read only where the cells draw (their fill and their mark's colour), so a
  step recomposes nothing. The row never follows it, which would pull it away from a bar being edited.

## The tracks

- **A head is the track's name** (`trackNameOf`, the sheet's title too): the instrument, then the file's own track name
  ("Guitar · rhythm"), else its number among the tracks of its instrument from the second on ("Guitar 2"). 64 dp wide,
  two lines at most, a row growing taller at a large text size. It opens the track's sheet (`BackingTrackSheet`,
  nothing to save): mute, solo, volume, the instrument, and Remove while another track is left.
- **Mute, solo, and volume are the session's** (`BackingPlayer.trackMix`), never written: the format has no per-track
  level, and the mix kept is the per-device one by kind. Heard from the next beat; a head the mix silences is faded, and
  a screen reader hears it muted, soloed, or not heard.
  Picking a style clears the mix; removing a track drops its place, the rest keeping theirs.
- **The instrument, Add track, and Remove are written** into the style (`StepGridTrackEdits.kt`, tested): a track added
  is a silent row at the grid's resolution, disabled at eight tracks (`canAddTrack`; the screen's limit, not the
  format's: a style with more plays as written); a melodic track moved onto a drum strikes where it struck and rests where
  it held, a drum moved onto a melodic instrument keeps its hits as chords struck.
- **A pattern is 1, 2, 4, or 8 bars** (a pill beside Add track, under the rows, its dropdown offering those; the pill
  names any length a style holds): a longer pattern plays the bars it has again until the new ones are edited, a shorter
  one keeps its first bars. Undoable, as every edit.
- Breadcrumbs: a style picked (by its kind), a cell edited, the time signature, a key move, a track added (its
  instrument), removed, re-instrumented, muted, or soloed, and the pattern's length, never what a cell holds; no volume.

## The chord lane

- **The chart part** (`BackingChordLane`), a chart of the draft's sections, each a labelled grid
  (`ChordProGridSections`, `ChordLane`), played one after another: its name over its bars, a row per written line, a
  bar per cell, wrapping, then Add bar after its last (holding the chord the section ends on; a fifth bar starts a row,
  as a chart prints). Repeat signs are drawn on a bar's edges; `%` signs and voltas stay as written. Chords drawn in the
  reader's notation, written in the standard one.
- **A section's head** (its label, else "Section 2"; the times it plays, the pass heard while it plays; a pencil) opens
  its sheet (`BackingSectionSheet`, nothing to save): the section kinds as chips (`ui/sections`' `SectionKindChips`),
  the kind's name written as the label in the reader's language, since a label is the player's words, and Other, the
  shared picker (`SectionPickerSheet`) on a name of the player's own. **A grid has no kind**: its label is the name
  where one is typed, else the kind's, and a kind is read back from a label that is a kind's name, localized or
  English (`sectionKindOf`); the times it plays, 1 to 4 (its own where more),
  written as repeat signs, or a line where its repeats are written in its bars; Duplicate, Move up, Move down, and
  Remove while another section is left. The sheet follows a moved section. **A section is dragged** by the handle at
  its head's start or a long press on its name, while another is left, lifted as a setlist's row is, felt as it lifts,
  passes a section, and drops; the move is written on the drop, one edit, the sections passed each one place back.
  Held near the page's top or bottom, the page scrolls under it (the setlists' threshold and speed, `SectionDragScroll`),
  the section staying under the finger.
  **Add section** (under the last) is a
  dropdown of the kinds' names and Other (the same picker); a new section is four bars of the chord the lane ends on.
- Removing a section's last bar removes the section (never the lane's last bar).
- **A bar is as wide as its names** (`laneBarLayoutOf`): at least 72 dp, wider for parts, halves, and longer names;
  only one wider than a row shrinks its text (to ¾), then wraps it. A name is never ellipsized.
- **The bar lit is the one heard**: the beat's `accompanimentBar` round the heard bars of every section, matched by
  the grid, `line`, and `bar` (`litBarOf`), so a repeat lights its written bars on every pass; its section's head is lit
  with it (`litPassOf` counting a repeated section's pass).
- **A bar's sheet** (`BackingBarSheet`, nothing to save): the bar's parts (1 to 4), the part picked, its halves
  (`C~G`), its chord (`BarChordPicker`: Previous chord, the keys as the Chords tab spells them, its qualities), Repeat
  bar, and Remove while another bar is left. Only what a grid can say: a half never holds; slash chords are kept, not
  offered. More parts hold the chords where they started, fewer keep those starting a part (`ChordLaneEdits.kt`).
- Breadcrumbs: a bar added, repeated, removed, or divided, a part halved or joined, a chord picked or held; a section
  added, renamed, duplicated, moved, dragged, or removed, and the times it plays, never its name.
