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
  Settings → Features. Its state is the draft (`ui/backing`'s "The draft"), kept on the device; only the menu's saves
  write into the library (`BackingGrooves`, below).
- **Pinned**: the Visual / Text choice, then at the end the list screens' layout: a `FloatingPill` of Undo, Redo, the
  click, and the menu on the search pill's spot, play and stop on the New button's (M on a keyboard,
  `toggleMetronomeByKey`); neither moves for the choice. Nothing else is pinned (the 360 × 640 dp budget).
- **The style and time signature pills** (`BackingSettingsRow`, the style's giving up its width first) head the Groove
  part, under its name and at the step grid's margins, scrolling with the page. Text has none: it is the whole draft,
  `{time}` and the style's lines included, and leaves with the Visual page, unfaded as the choice is.
- **Visual or Text**, one choice for the page (`BackingViewToggle`; the device's, `UserPreferences.isBackingTextShown`),
  switched unfaded: two segments of an icon and its name where the row's room holds both names whole (measured,
  `viewToggleSegmentWidth`, never a breakpoint), else 56 dp icons named by tooltips, all the pill and play leave at
  360 dp, where "Visual" fits few languages; the two forms grow into each other. Breadcrumbs: the view picked.
- **Visual: one page, all in sight** (the owner's, over tabs): **Groove** (the step grid), **Tempo**, and **Chart**
  (the key and the chord lane), each a part headed by its name (`BackingPart`), scrolling together under
  the pinned controls; none scrolls by itself. A tap on the bar scrolls the page to the top.
- **Text: the whole draft** in the song editor's field (`BackingTextPane`, `ChordProTextField`: its highlighting and
  its chord sheet paste; no search; left to right in every language). The draft is the one history: the field's own is
  emptied after every change, and its Undo and Redo keys step the draft's. What is typed is read and heard once
  typing rests, the loop never stopping; a run of typing is one undo step (`BackingDraft.type`). Problems in the settled text are marked and named (`rememberChordProProblems`).
- **A tab swap carries the pill over** as the search pill part (`TabChromeContent.CLICK`): it morphs into a list
  screen's search pill or the Tuner's reference pitch, and only fades beside a tab without one (the Metronome, Chords,
  Scales); play and stop is the New button part, as the Metronome's.
- **The menu** (`BackingMenu`, the pill's three-dot dropdown, every entry kept in it): Save (Ctrl / Cmd + S,
  `saveBackingByKey`, under Undo's rules; in the menu only for a library groove, pressable while its `*` shows,
  `grooveSaveEnabledOf`, the owner's: else it would only repeat Save as new…, which its key still opens), Save as new… (Ctrl / Cmd + Shift + S, `saveBackingAsNewByKey`, not on the
  web, whose browsers take the keys; Save refuses Shift), Save as song…, New groove, Start over (the whole starting
  draft, one undo step, the mix cleared), and Preferences (`ic_tune`, song details' entry's icon and name), whose sheet
  (`PreferencesContext.BACKING`: General, Metronome, and Backing) opens on the Backing page, where the count-in and mix
  are.
- **Saving** (`BackingGrooves`, `GrooveSavingHost`): Save writes over the library groove the draft came from, only where
  its file still holds the text it was taken with (else it asks: Save over it, Save as new…, or Cancel); a built-in's,
  a song's style's, or one whose file sync deleted or renamed is Save as new… instead. Save as new… asks a name
  (`GrooveNameSheet`), and on a name a groove has (`LibraryFiles.isSameLibraryName`) Replace, Another name, or Cancel;
  the draft's style takes the name, one undo step. Save as song… asks a title and opens the song written
  (`BackingDraftText.asSong`); the draft stays. A snackbar says a groove was saved. Breadcrumbs: each save by its kind,
  each question asked, New groove, and Start over.
- **New groove** (`rememberNewGroove`, `BackingSession.newGroove`), in the menu and in the groove picker's header (an
  icon across from its close button, there on every tab and taking no pinned height): a style of no track in the grid's
  meter, named "New groove" in the app's language, in place of the draft's; the chart, the tempo, the key, and the time
  signature kept. No origin, so Save asks a name (a built-in's or a library groove's name is fine, asked about as any).
  One undo step, never confirmed, the mix cleared. It plays silence (a style of the meter is never the automatic one),
  and the step grid shows only its footer, Add track first. Start over, unlike it, puts back the whole starting draft.
- **A groove per section** (`ui/backing`'s "The draft"): the groove part edits the groove of the section whose sheet
  was last opened, or the one picked on a chip row over the step grid (`BackingGrooveChips`: the chart's grooves, the
  song's first, shown only while there are two, the one heard marked); the style pill, New groove, the saves, the track
  sheet, and the step grid act on it, and the grid lights only bars playing it. A section's sheet picks its groove
  (`SectionGroovePicker`: "Song's groove" first, no New groove). Breadcrumbs: a section's groove picked (its tab) or
  cleared, the groove edited switched (song's or section's).
- **The groove's name** heads the Groove part ("Groove · Folk"), `*` beside it while the style differs from the version
  picked or saved (`isGrooveEdited`, normalized), none for a song's style, which has no saved version.
- **The time signature** pill opens the shared `TimeSignaturePicker` in a sheet; a pick rewrites `{time}` and refits the
  draft's grooves by beats (`ui/backing`'s "The draft"). Picks in one opening of the sheet refit the grooves it opened on, so a
  meter browsed and put back loses no step.
- **The tempo and the key are the song's**, not the style's. The tempo is a part of its own (`BackingTempoPart`, the
  owner's: it belongs to no section today, and a tempo per section is set there later): the Metronome tab's layout, the
  Italian marking beside the song's tempo pill (Tap and a typed value) and the slider under them, a run of steps or a
  drag one undo step. The key heads the chart: the editor's text transposition stepper (`TextTranspositionControls`),
  which moves the draft's grids and `{key}` a semitone at a time, as the editor moves a file, never relabels; one
  width for every key. A draft naming no key is in
  the key a song naming none is read in everywhere (`inferredKeyOf`); `?` only where none can be told.
- **Every sheet the screen hosts counts itself in as an overlay** (`CountAsOverlay`), so Escape and the browser's back
  close the sheet, never the screen behind it. A sheet's Remove is a plain text button (`SheetRemoveButton`).
- **Play shows the wait for the first beat** (a spinner while the loop is arranged and rendered, then the count-in's
  beat number, then Stop; `BackingPlayMark`, shared with a song's grids).
- **Every edit is written into the draft's text and handed to the player** (`BackingPlayer.update`), from the next beat,
  the loop keeping its place.
- **The click** under a backing is the backing's own (`BackingPlayer.toggleClick`), always available: while the backing
  plays it sounds or silences the clicks on the running clock, while stopped it chooses whether they sound under the
  next one (the session's choice). It never starts a click alone, which would count the Metronome tab's tempo, not the
  draft's. Its mark, never the navigation's, moves with the beats while the clicks sound. On the pill it is primary
  while sounding or chosen and the pill's quiet color otherwise.
- **The style picker** is a sheet (`GroovePickerSheet`) of three tabs, each listing only the grid's meter: Built-in
  (each named by its file's English `name`), Yours (the library's grooves by name, namesakes told apart by their file
  names), and From songs (the distinct styles songs define, by the first title, but those equal to a built-in or one of
  yours; read at scan time, `Song.backingStyles`). The tabs are pinned at the sheet's bottom, as the Preferences' page
  buttons are (`SheetFooterFrame`), the list scrolling above them. It opens on the tab the draft's groove came from. A pick loads a
  copy, never a link, and sets the draft's origin (none for a song's). A row is marked only while the draft plays it
  unchanged and from there: an edited or refitted copy marks none, and picking it again is the reset. A tab with none
  of the meter says so in a line, once the built-ins are read; none is refitted. Breadcrumb: the tab picked from.
- **Undo and Redo** (the pill's buttons, the editor's icons and names, each disabled with nothing to do, and Ctrl / Cmd
  + Z, Shift + Z, or Y, `undoBackingByKey`, never while a value is typed) step through the draft's history
  (`ui/backing`'s "The draft"), heard from the next beat; no snackbar and no confirmation of a style pick.
- **Edit backing** (`EditBackingScreen`, route `song/…/backing`, from the song's menu) is the same workbench
  (`BackingWorkbench`) on a song: its title in a bar with back and Save, its menu Save as new… (the song's style as a
  groove, the song untouched), New groove, and Preferences, the key shown, the sections unmoved, the tempo the song's
  override (`ui/backing`, `SongBacking`). Save asks first where the file changed (Save over it, or Cancel); back with
  changes asks Save, Discard, or Cancel. A song with chords but no grid opens on **Chart from chords**
  (`ChartFromChordsSheet`): its sung sections, recalls included, each a switch, each line's chords with a bars stepper
  (1 to 8) from bars per chord (1, 2, or 4); Create writes a chart above the first section into the working text,
  dismissing keeps the empty Verse. Breadcrumbs: opened, the sheet offered, created, or skipped, saved, discarded, and
  each question's answer.

## The step grid

- **A sequencer in every language**: the rows, heads included, and the chord lane's bars run from the left even in
  Hebrew (`LayoutDirection.Ltr` around each row and the lane's `FlowRow`), as the playhead, the chord names, and the
  file read; the heads' names, the cells' dropdowns, the locked line, Add bar's tooltip, the footer, menus, and sheets
  keep the app's direction.
- **All of a pattern's bars in one sideways row** (`rowOf`), a bar line between each two. A row per track, its head pinned; a cell is at least 33 dp (a bar of eight whole beside the head at
  360 dp), the rows scrolling sideways together, never paged. Cells show the style's tokens, an accent `X`, a rest `·`;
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
- **A cell opens a dropdown** (`stepChoicesOf`, an `OverflowMenu`, the current choice marked): a rest, `R 3 5 7 8`, the
  whole chord, the held chord, and a hold, each a word and its token. A drum's tap toggles a hit and a rest instead, its
  long press, right click, or Shift + F10 opening the dropdown (a rest, a hit, an accent), which a screen reader also
  offers as actions.
- **The playhead** is worked out from the last beat heard and the tempo (`rememberHeardStep`), woken a step at a time
  and idle on the beat's last step (a frame loop never lets a UI test idle); nothing per step from the audio thread,
  none in the count-in. The grid lights the pattern's bar the loop plays (`BackingLoop.barsIntoSection`) round the
  longest pattern; **Text** the grid's bar and each track's step behind the letters (`TextPlayhead`, ranges of the
  settled text read once off the main thread), none while typing is unsettled. Read only where drawn: a step
  recomposes and lays out nothing. Nothing scrolls after it, away from an edit.

## The tracks

- **A head is the track's name** (`trackNameOf`, the sheet's title too): the instrument, then the file's own track name
  ("Guitar · rhythm"), else its number among the tracks of its instrument from the second on ("Guitar 2"). 64 dp wide,
  two lines at most, a row growing taller at a large text size. It opens the track's sheet (`BackingTrackSheet`,
  nothing to save): Volume (mute, solo, a Level slider), the instrument, and Remove while another track is left.
- **Mute, solo, and volume are the session's** (`BackingPlayer.trackMix`), never written: the format has no per-track
  level, and the mix kept is the per-device one by kind. Heard from the next beat; a head the mix silences is faded, and
  a screen reader hears it muted, soloed, or not heard.
  Kept per groove; picking a style clears the replaced groove's; removing a track drops its place, the rest keeping theirs.
- **The instrument, Add track, and Remove are written** into the style (`StepGridTrackEdits.kt`, tested): a track added
  is a silent row at the grid's resolution, disabled at eight tracks (`canAddTrack`; the screen's limit, not the
  format's: a style with more plays as written); a melodic track moved onto a drum strikes where it struck and rests where
  it held, a drum moved onto a melodic instrument keeps its hits as chords struck.
- **A pattern is 1, 2, 4, or 8 bars** (a pill beside Add track, under the rows, its dropdown offering those; the pill
  names any length a style holds): a longer pattern plays the bars it has again until the new ones are edited, a shorter
  one keeps its first bars.
- Breadcrumbs: a style picked (by its tab), a cell edited, the time signature, a key move, a track added (its
  instrument), removed, re-instrumented, muted, or soloed, the steps per beat, and the pattern's length, never what a
  cell holds; no volume.

## The chord lane

- **The chart part** (`BackingChordLaneHost`) wires the chart's controls, `:presentation:song-view`'s `ui/chart` (the
  lane, its section and bar sheets, and their rules), to the draft and the player: every edit is written into the
  draft's text, and the bar lit is the beat's.
