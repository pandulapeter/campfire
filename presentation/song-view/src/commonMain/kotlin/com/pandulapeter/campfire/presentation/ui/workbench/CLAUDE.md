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

The Backing screen's workbench (`BackingWorkbench`) and its parts: the step grid and its tracks, the tempo, and the
chart part wiring `ui/chart`'s controls to a draft and the player. Kept here rather than in `ui/screens/backing` so
that the song editor's Visual pane shows them too (`isSong`: no Text view and nothing pinned, neither the transport
nor its pill and menu, play and stop the editor's floating button at the song column's bottom end, `BackingPlayFab`
beside the side panel, `songColumnEndRoom`, the editor's bar holding the text's history; no key pill, the editor's own stepper above the pane
being the song's key; no groove
part or step grid either, a song's grooves being edited in their groove sheets, `SongGroovePart`, below;
`isBackingShown` false, the Backing tracks switched off: the chart part alone, no groove, tempo, or Chart
heading over the song's words, and nothing lit; with them on, the Chart heading only once the song holds a grid); the
screens' own rules are in `ui/screens/backing/CLAUDE.md` and `ui/screens/songEditor/CLAUDE.md`. The Text view is the
song editor's field, Shortcuts rows, and search (`ui/chordProField`, `ui/chordProToolbar`, `ui/chordProSearch`) over the
draft's two areas (a `BackingTextArea` each, `EditorShortcuts.BACKING`), whose state (`BackingTextEditing`) the
workbench holds and hands the menu while Text is shown. The rows read and write the whole draft (`BackingWholeDraft`: an unshown
field of the two joined, with the active field's caret), whatever they write split back into the fields, the caret
going to the field holding it, so a header line or a groove lands where it belongs; one search runs over it too
(`BackingWholeDraft.search`, its matches drawn in the field holding each, `highlightsIn`).

- **A song's groove sheet** (`SongGrooveSheet`, its rules in `ui/songBacking/CLAUDE.md`) is built of the
  same parts, never of flags on `BackingWorkbench`: the transport (`BackingTopControls`, no menu and no view toggle) and
  the groove part with its track sheet (`BackingEditedGroove`, whose slots the sheet fills: no heading, the Reset pill
  (`GrooveResetControls`) beside the swing pouring a starting point in in place of `BackingStyleControls`, the chips always shown and ending
  in New groove, none where the sheet was opened on the song's groove and the song has one: no section would take it),
  over a session of its own, its title renaming the groove. A song's grooves (`isSongs`) carry no `*`, and its starting
  points mark no row of the picker; a pick pours into the groove, keeping its name, and From scratch empties it
  (`BackingSession.pour`). A song keeps every groove it holds (`LaneEdits.keepsGrooves`), so its chips list the grooves
  nothing plays too. Space plays and stops it (the sheet's `keyShortcut`); its Undo and Redo keys are not heard, the
  sheet taking one key of its own.

- **A song's groove is edited in one way, on the song editor's Visual pane alone** (song details only plays it): the
  pane opens the song's groove sheets (`ui/songBacking`'s `SongGrooveSheets`, through `LocalSongGrooveOpener`, the editor's) rather than editing a groove on
  the page. The key, capo, tempo, and time signature are the About the song sheet's Song defaults (the editor's title
  opens it), so the page has no Tempo part or time signature pill of its own. At the page's top, always shown whole
  (nothing folds), the Grooves part (`SongGroovePart`): a row of the song's grooves scrolling sideways
  (`SongGroovesRow`, each end fading out while grooves lie past it), each by its full name in the chip the parts' heads name a groove by (`songView`'s
  `GrooveNameChip`; the song's first, "Song's groove · Automatic" where it names none), opening the groove sheet on it, then New
  groove. From `WindowSize.EXPANDED`, with the backing shown, the Grooves part is a pinned side panel's at the end edge
  (`SongGroovePanel`; `SongVisualLayout`: `SlidingSidePanel`, about a third of the window, scrolling on its own) from
  the top: the same row, a radio group here, the groove the panel edits filled in the accent (the song's at
  first), the others outlined as the heads' chips are, and under it the groove sheet's editor on the pane's own session (`BackingEditedGroove`, no chips of its
  own): Reset, the swing, the groove's Rename, Save groove as new… (`SaveGrooveAsNewButton`, as in the editor's groove
  sheet's header, `SongGrooveSheet`), and Remove in one wrapping row, which parts play it, each a link to the
  part as the heads' notes are (`groovePlaysNoteOf`: named as the page heads them, the section holding an unlabelled
  grid, a part played over a grid by its own title, each once; one `PartJumps` for the panel and the song), and the
  step grid. The automatic style picked has no editor (`SongAutomaticGroove`): it says the song has no groove of its
  own, so its parts naming none play a simple accompaniment, and offers Choose (`ui/songBacking`'s `SongsGrooveChoice`:
  a groove the song holds of its meter made its own, `BackingSession.nameSongGroove`, one undo step) and New groove
  (a starting point made the song's), over which parts play it. The groove heard is shown while the backing plays
  until the panel is touched. **Under the row, "Loop this groove only"** (`GrooveLoopSwitch`, a switch chip, a check when
  on, never a gesture on a groove's chip, so no press meant for something else limits the backing): the backing plays
  the groove the panel shows alone, following another picked; while it is on, a note beside the play button names it
  ("Only “Shuffle” plays", `GrooveLoopNote`) with a button ending it. A part's play button ends it too, playing the song
  from there; the panel leaving ends it, as does Remove. In every width, the chip of the groove heard (the row's, the
  panel's) shows a dot in the accent in its groove mark's place, "Playing" to a screen reader (`GrooveNameChip.isHeard`,
  `rememberHeardGroove`); the parts' chips do not, their play buttons showing which plays. The song scrolls beside it
  from the top, its sections' drag scrolling the song alone; crossing the width
  travels in stages (`SongPanelMotion`). A song's part picks its groove from the groove chip on its head alone, its
  sheet offering none; the Backing screen's section sheet has a groove pill opening the library's picker
  (`SectionGroovePicker`).

- **One place names the groove**: the Backing screen's groove part is headed Groove alone, its style pill naming the
  groove (`*` beside it while it differs from the version picked or saved); the groove sheet's title names it, no
  heading under it. Every pill that picks a groove (the style pill, a section's groove pill) is a `GroovePill`
  (`ui/groovePicker`), led by the groove mark the parts' groove chips carry; Reset, acting on the groove already open, is a
  plain `PickerChip`.

## The step grid

- **A sequencer in every language**: the rows, heads included, and the chord lane's bars run from the left even in
  Hebrew (`LayoutDirection.Ltr` around each row and the lane's `FlowRow`), as the playhead, the chord names, and the
  file read; the value strip, the heads' names, the cells' dropdowns, the locked line, Add bar's tooltip, the footer, menus, and sheets
  keep the app's direction.
- **All of a pattern's bars in one sideways row** (`rowOf`), a bar line between each two. A row per track, its head
  pinned; a cell is at least 33 dp (a bar of eight whole beside the head at 360 dp at the default text size), the rows scrolling sideways together, never paged and with no overscroll (which would pull one row out of
  line), each row's cells fading out beside its head and at the end while steps lie past them (the masked
  `fadingHorizontalEdges`: the grid stands on the Backing screen, a sheet, and the side panel alike). Cells show the style's tokens, an accent `X`, a rest `·`;
  a screen reader hears the track, the step's number, and the dropdown's word for it (`stepWordOf`).
- **One resolution for the whole style** (`BackingStyle.resolution`): quarters, eighths, triplets, or sixteenths of a
  quarter note, the coarsest the most tracks it can edit divide into, so a pick sticks (quarters only where a bar is written in them, so Boom-chuck
  shows as written). A coarser track is spread over it (`spreadBars`: holds after a melodic step, rests after a hit)
  and written back as it was until it is edited; an edit writes that track at the grid's resolution, every other line
  as it was.
- **Steps per beat** (a pill beside the pattern's length, `StepsPerBeatPicker`, named by the note a step is) offers
  what the meter allows (`stepResolutionsOf`; the pill fades and folds away where it allows one). A pick writes every track the grid edits at
  that resolution (`BackingStyle.atResolution`), so the choice is the style's: a step keeps its time where the new grid
  has one, the steps between are filled as a coarser track is spread, and one whose time the new grid lacks is
  dropped. One undo step, never confirmed; the dropdown says under a choice that it would drop a sounding step.
- **A track the grid cannot edit says so** ("not editable here") and plays as written: one on the strum row, one of an
  instrument Campfire does not play, one whose steps do not divide into the resolution, or one holding a step this
  version cannot read. Pattern bars leaves such a track as written.
- **A tap writes the track's current value**, and a tap on a cell already holding it rests it (`stampedStep`), so a run
  of steps is a tap each. The value strip (`StepValueStrip`, a `SegmentedChoice` over the rows, segments at most 48 dp
  and padded 1 dp, each naming itself in words on hover and to a screen reader, the strip named for its track to a screen reader alone,
  the track head's highlight naming it on screen) shows the
  tokens of the selected track and sets each track's current value (`StepStamps`: per track by its key, so a fill
  inserted shifts nothing, and per groove; never written, the defaults a hit, a bass's root, and the whole chord). A
  long press, right click, or Shift + F10 opens the dropdown on every track (`stepChoicesOf`, an `OverflowMenu`, the
  cell's choice marked): a rest, `R 2 3 4 5 6 7 8`, the whole chord, the held chord, and a hold, each a word and its
  token, a strummed track's (guitar, ukulele, mandolin, banjo) with an upstroke and a muted stroke after the whole
  chord, a drum's a rest, a hit, and an accent. A pick there writes that step alone and selects its track, the current
  value staying the strip's, so a value used once never turns later taps into it. A screen reader hears "Set to …" as
  the click label and has every choice as an action.
- **The playhead** is worked out from the last beat heard and the tempo (`rememberHeardStep`), woken a step at a time
  and idle on the beat's last step (a frame loop never lets a UI test idle); nothing per step from the audio thread,
  none in the count-in. The grid lights the pattern's bar the loop plays (`BackingLoop.barsIntoSection`) round the
  longest pattern; **Text** the grid's bar and each track's step behind the letters (`TextPlayhead`, ranges of the
  settled text read once off the main thread, mapped into the area holding each, `heardHighlightsIn`), none while
  typing is unsettled. Read only where drawn: a step
  recomposes and lays out nothing. Nothing scrolls after it, away from an edit. An edit recomposes only what it changed:
  the grid's classes are `@Immutable` and the lit step and the lane's lit bar are keyed without the loop (new on every
  edit), so a cell tap recomposes its own row, and the grid's other rows and the lane's sections skip.

## The tracks

- **A head is the track's name** (`trackNameOf`, the sheet's title too): the instrument, then the file's own track name
  ("Guitar · rhythm"), else its number among the tracks of its instrument from the second on ("Guitar 2"). 64 dp wide at
  the default text size, wider with a larger one (at most 112 dp, `trackHeadWidthOf`), two lines at most, broken only
  between words: a word wider than the head puts the name on one line, cut short; a row grows taller at a large text
  size. **The selected track** (the strip's: the first editable one at first) has its head filled and bold. A tap on
  another editable track's head selects it (`StepStamps.headSelects`), as a cell tapped or set from its list does; a tap
  on the selected head, or on one the grid cannot edit, opens the track's sheet; a screen reader hears the head selected
  and has the other of the two as an action, and a keyboard reaches both by Enter. The sheet
  (`BackingTrackSheet`, nothing to save): Volume (mute, solo, a Level slider), Steps (`TrackStepActions`: the track's
  current value, the strip's, on every step or, where a beat is several steps, on every beat with rests between, and
  Clear, each one undo step closing the sheet; breadcrumbs `Backing track steps filled: every step` / `every beat`,
  `Backing track steps cleared`), the instrument, and Remove while another track is left.
- **Mute, solo, and volume are the session's** (`BackingPlayer.trackMix`), never written: the format has no per-track
  level, and the mix kept is the per-device one by kind. Heard from the next beat; a head the mix silences is faded, and
  a screen reader hears it muted, soloed, or not heard.
  Kept per groove; picking a style clears the replaced groove's; removing a track drops its place, the rest keeping theirs.
- **The instrument, Add track, and Remove are written** into the style (`StepGridTrackEdits.kt`, tested): a track added
  is a silent row at the grid's resolution, disabled at eight tracks (`canAddTrack`; the screen's limit, not the
  format's: a style with more plays as written); a melodic track moved onto a drum strikes where it struck and rests where
  it held, a drum moved onto a melodic instrument keeps its hits as chords struck.
- **A fill** (`{x_campfire_fill: kick: …}`) is a row of one bar right after its track, under the grid's first bar,
  headed "Kick fill" (`trackNameOf`). A track's sheet switches it on (a copy of its first bar to start from,
  `withFill`) and off; a fill's sheet has no instrument (its track's) and its Remove. Removing a track or moving it to
  another instrument takes its fills along; the pattern's length leaves a fill one bar. A track of an instrument
  Campfire does not play is headed by its header as written (`kick fill`, a track named `kick` of the unknown instrument
  `fill`), and its sheet keeps the instrument choices, so it stays fixable. Its mix place is a track's: the places after it move with it.
  The playhead lights a fill's row only in a bar that plays the fills (`BackingLoop.fillBars`, `LitStep.lights`), and
  the track it fills not there; the Text view's highlights alike.
- **Swing** (`SwingStepper`, the shared `Stepper`, beside the time signature pill, the first to wrap to a line of its
  own where the row is narrow): "Swing 60%", a tenth a press
  (`swingStepped`), reset to straight, written into the groove edited (`BackingStyle.swing`); a run of presses one undo
  step (`SwingSteps`). Always shown where a groove is edited, so that it is found there; disabled where the groove
  cannot swing (`canSwing`: the automatic style, or a resolution with no off-beats), nothing coming or going.
- **No strum track is offered**: the chord lane does not show or edit a grid's strum row (step 10 left it so), and a
  strum is written in steps with `u` and `m`, so Add track offers no `strum` track; one written by hand plays the strum
  row and is "not editable here".
- **A pattern is 1, 2, 4, or 8 bars** (a pill beside Add track, under the rows, its dropdown offering those; the pill
  names any length a style holds): a longer pattern plays the bars it has again until the new ones are edited, a shorter
  one keeps its first bars. The footer's pills keep to the end of Add track's line, wrapping each whole to a line of
  its own where the row is narrow, never cut to nothing (`StepGridFooter`, a `FlowRow` with a weighted spacer).
- **On a wide window the rows of controls are capped at the start edge**, by the content they act on: the step grid's
  footer and the parts' headings with their action (From a song…) at `PART_HEAD_MAX_WIDTH`, the tempo's marking and
  stepper at the slider's width. The step grid's rows and the chord lane keep the whole width.
- Breadcrumbs: a style picked (by its tab), a cell edited, the time signature, the groovebox's tempo (once a run of
  steps, `BackingDraft.continues`), a key move, a track added (its instrument), removed, re-instrumented, muted, or
  soloed, `Backing track selected` (its head), a fill added or removed, the swing set (its value), the steps per beat,
  the pattern's length, `Backing step value picked` (the strip), and `Backing step picked from the list`, never what a
  cell holds; no volume.

## The chord lane

- **The chart part** (`BackingChordLaneHost`) wires `ui/chart`'s controls (their rules there) to the draft and the
  player: every edit is written into the draft's text (`LaneEdits`), the bar lit is the beat's. A song is
  `VisualSongHost` instead (`ui/visual`'s song and sheets: `VisualSectionSheetHost`, `LyricChordSheetHost`, Add line,
  and the grids' sheets, a grid's Move moving the part holding it), its lyric sections' backing `SungSectionBacking`
  (its times; its groove is the head's chip's); its Add backing moves the open sheet one part on, past a grid
  it wrote (`LaneEdits.backingAdded`, `AddedBacking.kt`, the head's chip's write too). The song follows the backing as song details does, through a `LocalGridBacking` read off the draft
  (`visualGridBackingOf`, `ui/visual`'s rules).
- **A section's meter is its own** (`BackingDraftReading.timeSignatureOf`): its groove picker and a sung section's (its
  grid's meter) offer that meter's grooves; the style pill's picker and New groove take the edited groove's meter; the
  meter pill is the song's, refitting only the grooves of the song's meter. A section's new meter takes away a groove
  it names that is not of it (`ChordLane.withTimeSignature`), so its head names what plays; the picks of one opening of
  its sheet are one undo step, each worked out from the draft it opened on (`SectionTimeSignatureOpening`), so a meter
  picked and picked back takes nothing away. A run of one section's tempo steps is one undo step (`SectionTempoEdit`).
  The lit step counts the bar heard by the beat's own meter (`rememberHeardStep`).
  Breadcrumbs: `Backing section tempo set` / `reset`, `Backing section time signature set: <meter>`.
