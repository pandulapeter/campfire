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

- **A main screen among the tools** (route `backing`), gone with Settings → Features' Backing tracks. Its state is the
  draft (`ui/backing`'s "The draft"), kept on the device; only the menu's saves write into the library.
- **Pinned**: the Visual / Text choice, then at the end the list screens' layout: a `FloatingPill` of Undo, Redo, the
  click, and the menu on the search pill's spot, play and stop on the New button's (M on a keyboard,
  `toggleMetronomeByKey`); neither moves for the choice. Nothing else is pinned (the 360 × 640 dp budget).
- **The style and time signature pills** (`BackingSettingsRow`, wrapping, the swing going to a line of its own first)
  head the Style part, under its name and at the step grid's margins, scrolling with the page. Text has none: it is the
  whole draft, `{time}` and the style's lines included, and leaves with the Visual page, unfaded as the choice is.
- **Visual or Text**, one choice for the page (`VisualTextToggle`, the song editor's pane choice too; the device's,
  `UserPreferences.isBackingTextShown`, apart from the editor's), switched unfaded: the names alone where the row holds
  both whole (measured, `viewToggleSegmentWidth`, never a breakpoint), else 56 dp icons named by tooltips; the two forms
  grow into each other. Breadcrumbs: the view picked.
- **Visual: one page, all in sight** (the owner's, over tabs): **Style** (the step grid) and **Chart** (the key, the
  tempo, and the chord lane), each a part headed by its name (`BackingPart`), scrolling together under the pinned
  controls; none scrolls by itself. A tap on the bar scrolls the page to the top.
- **Text: the whole draft in two areas** (the owner's: the key, tempo, and meter belong to the progression, not the
  style), **Style** over **Chart**, each headed by its name (`BackingPart`), the style's part on a tinted band
  (`surfaceContainerLow`, edge to edge, the field's fades into it), the chart's on the page, and a field scrolling by
  itself both ways, sharing the height; the stored draft stays one text (`BackingDraftAreas`, `ui/backing`'s "The
  draft"). While the keyboard is up only the field holding the caret is shown, the other folded to its heading, a press
  on which moves the caret there (the 360 × 640 dp budget).
- **Text is edited as the song editor's Text pane edits a song**, with the editor's own parts (`BackingTextPane`, never
  copies): its fields (`ChordProTextField`: the highlighting, the chord sheet paste, the lines set closer while typing
  in a short window), its Shortcuts rows over them (the backing's set, `EditorShortcuts.BACKING`: Key, Key change,
  Tempo, Time signature, Grid, Backing; Chord and Chord shape on a plain line; every caret context; no formatting keys;
  `ui/chordProToolbar`, following the caret, folded as the editor's are: on a phone at first, and once the keyboard
  comes up), its Find and Find and replace (`ui/chordProSearch`), and its keys while the caret is in a field: Ctrl / Cmd
  + F and R, F3, and Undo and Redo. The rows act on the whole draft (`BackingWholeDraft`), each write landing in the
  field it belongs to, the caret following it; Find and Find and replace search the whole draft too, each field marking
  the matches it holds. Left to right in every language, and in standard notation, a file's.
- **Not the editor's**: the rows have no Image or Attachment (a draft is no library file, so it has no shelf for one).
  The draft is the one history: each field's own is emptied after every change, and the Undo and Redo keys step the
  draft's from either. While typing the fields are the truth, the draft their join, so a line never moves between them
  as it is typed; only a draft moved without them (an undo, a redo, a pick, Start over) is split into them again
  (`SyncAreasWithDraft`). The playhead and the problems, read in the settled draft, are drawn in the field holding each.
  What is typed, written by a Shortcuts button, or replaced is read and heard once typing rests, the loop never
  stopping; a run of it is one undo step (`BackingDraft.type`). Problems in the settled text are marked and named
  (`rememberChordProProblems`). Breadcrumbs: the search opened (which), the Shortcuts shown or hidden.
- **Replace…** at the end of the Chart heading (capped at the start edge on a wide window, `ui/workbench`), on Visual
  and on Text (`ChartReplaceButton`, never on a song's own pane): a sheet (`ChartPickerSheet`) of two tabs pinned at its
  bottom, as the style picker's are, opening on **Progressions** (the ones Campfire ships, `BuiltInCharts`, moved to the
  draft's tonic, a minor one keeping its mode: `chartSongInKeyOf`, tested) beside **From songs** (the library's songs
  holding a grid, `ChartSong`, `Song.backingChart`, read by the scan). Each lists the charts whose every grid is in the
  edited style's meter, by title, then the others disabled, each naming its meter (a song mixing meters never, as
  nothing makes it fit: `chartSongRowsOf`, tested); a line says where none is, or says to change the time signature
  where none fits. A row names its artist, or a progression its first chords in the reader's notation, and the tempo
  taking it sets. The style picker's search field and line (`CampfireListItem` rows), one search kept across the tabs
  (a title or an artist), the caret left out of it.
- **Taking a chart**: a pick of a chart of one section, or Take after a checklist of its sections
  (`ChartSectionPickerSheet`, stacked over the list as its local state, all checked, each named as the lane names it
  with its bars and first chords; back returns to the list with its search; Take closes both), replaces the draft's
  chart with those sections as a copy (`chartWithSectionsOf`, the lane's Remove; `BackingDraftText.withChart`, tested:
  its key, else the one inferred, tempo, meter, and grids as written, every grid shown and on the draft's style; no
  lyric or style of the song's), one undo step, never confirmed, heard from the next beat; the style stays (a pick never
  changes the time signature or the style), a style only the replaced sections played goes. The tempo set shows right
  under the button. Breadcrumbs: the picker opened, closed without a pick, the checklist closed without taking, a chart
  taken (a progression by its id, a song's sections taken of how many).
- **A tab swap carries the pill over** as the search pill part (`TabChromeContent.CLICK`), fading only beside a tab
  without one; play and stop is the New button part, as the Metronome's.
- **The menu** (`BackingMenu`, the pill's three-dot dropdown, every entry kept in it): on Text first Find, Find and
  replace, and Show or Hide shortcuts (the editor's chevron, which the pinned row has no room for beside the choice at
  360 dp; `BackingTextEditing`), then Save (Ctrl / Cmd + S, `saveBackingByKey`, under Undo's rules; in the menu only for
  a library style, pressable while its `*` shows, `styleSaveEnabledOf`, the owner's: else it would only repeat Save as
  new…, which its key still opens), Save as new… (Ctrl / Cmd + Shift + S, `saveBackingAsNewByKey`, not on the web, whose
  browsers take the keys; Save refuses Shift), Save as song…, New style, Start over (the whole starting draft, one undo
  step, the mix cleared), and Preferences (`ic_tune`), whose sheet (`PreferencesContext.BACKING`) opens on the Backing
  page. Read only mode hides the three saves and leaves their keys unconsumed (`BackingStyles.isLibraryReadOnly`); New
  style and Start over change only the draft, the device's.
- **Saving** (`BackingStyles`, `StyleSavingHost`): Save writes over the library style the draft came from, only where
  its file still holds the text it was taken with (else it asks: Save over it, Save as new…, or Cancel); a built-in's, a
  song's style's, or one whose file sync deleted or renamed is Save as new… instead. Save as new… asks a name
  (`StyleNameSheet`; the style's own offered, numbered apart from the library's: "Folk 2"), and on a name a style has (`LibraryFiles.isSameLibraryName`) Replace, Another name, or Cancel;
  the draft's style takes the name, one undo step. Save as song… asks a title and opens the song written
  (`BackingDraftText.asSong`); the draft stays. A snackbar says a style was saved. Breadcrumbs: each save by its kind,
  each question asked, New style, and Start over.
- **New style** (`rememberNewStyle`, `BackingSession.newStyle`), in the menu and in the style picker's header (an
  icon across from its close button, there on every tab and taking no pinned height): a style of no track in the grid's
  meter, named "My style" in the app's language (numbered apart from the library's, `freeLibraryStyleName`), in place
  of the draft's; the chart, the tempo, the key, and the time signature kept. No origin, so Save asks a name.
  One undo step, never confirmed, the mix cleared. It plays silence (a style of the meter is never the automatic one),
  and the step grid shows only its footer, Add track first. Start over, unlike it, puts back the whole starting draft.
- **A style per section** (`ui/backing`'s "The draft"): the style part edits the style of the section whose sheet was
  last opened, or the one picked on a chip row over the step grid (`BackingStyleChips`: the chart's styles, the song's
  first, shown only while there are two, the one heard marked); the style pill, New style, the saves, the track sheet,
  and the step grid act on it, and the grid lights only bars playing it. A section's sheet picks its style
  (`SectionStylePicker`: "Song's style" first, no New style). Breadcrumbs: a section's style picked (its tab) or
  cleared, the style edited switched (song's or section's).
- **The style's name** heads the Style part ("Style · Folk"), `*` beside it while the style differs from the version
  picked or saved (`isStyleEdited`, normalized), none for a song's style, which has no saved version.
- **The time signature** pill opens the shared `TimeSignaturePicker` in a sheet; a pick rewrites `{time}` and refits the
  draft's styles by beats (`ui/backing`'s "The draft"). Picks in one opening of the sheet refit the styles it opened
  on, so a meter browsed and put back loses no step.
- **The tempo and the key are the song's**, not the style's: they head the Chart part (the owner's: they belong to the
  progression, so Replace… sets them under it), one wrapping row (`BackingChartPart`) of the editor's text transposition
  stepper (`TextTranspositionControls`), which moves the draft's grids and `{key}` a semitone at a time, as the editor
  moves a file, never relabels (one width for every key), and the song's tempo pill (`TempoStepper`: steps, Tap, and a
  typed value; no slider or marking, the 360 × 640 dp budget); a run of steps is one undo step. A tempo per section is
  set in the section's sheet. A draft naming no key is in the key a song naming none is read in everywhere
  (`inferredKeyOf`); `?` only where none can be told.
- **Every sheet the screen hosts counts itself in as an overlay** (`CountAsOverlay`), so Escape and the browser's back
  close the sheet, never the screen behind it. A sheet's Remove is the trash icon (`SheetRemoveButton`).
- **Play shows the wait for the first beat** (a spinner, the count-in's beat number, then Stop; `BackingPlayMark`).
- **Every edit is written into the draft's text and handed to the player** (`BackingPlayer.update`), from the next beat,
  the loop keeping its place.
- **The click** under a backing is the backing's own (`BackingPlayer.toggleClick`), always available: while the backing
  plays it sounds or silences the clicks on the running clock, while stopped it chooses whether they sound under the
  next one, never remembered past it: every backing ends with its clicks silent. It never starts a click alone, which would count the Metronome tab's tempo, not the
  draft's. Its mark, never the navigation's, moves with the beats while the clicks sound. On the pill it is primary
  while sounding or chosen and the pill's quiet color otherwise.
- **The style picker** is a sheet (`StylePickerSheet`) of three tabs, each listing only the grid's meter: Built-in
  (each named by its file's English `label`), Yours (the library's styles by name, namesakes told apart by their file
  names), and From songs (the distinct styles songs define, by the first title, but those equal to a built-in or one of
  yours; read at scan time, `Song.backingStyles`). The tabs are pinned at the sheet's bottom, as the Preferences' page
  buttons are (`SheetFooterFrame`), the list scrolling above them. It opens on the tab the draft's style came from. A
  pick loads a copy, never a link, and sets the draft's origin (none for a song's). A row is marked only while the draft
  plays it unchanged and from there: an edited or refitted copy marks none, and picking it again is the reset. A tab
  with none of the meter says so in a line, once the built-ins are read; none is refitted. A search field over the list
  narrows the open tab by name or by what tells a row apart (a song's title, a file name), kept across tabs, empty on
  each opening. It is the tag sheet's field in look, but the sheet opens for browsing, the caret left out of it, and
  keeps its tallest height, so that no search or tab moves it. A Yours row's menu renames or deletes that library style
  (`ui/stylePicker`). Breadcrumb: the tab picked from.
- **Undo and Redo** (the pill's buttons, each disabled with nothing to do, and Ctrl / Cmd + Z, Shift + Z, or Y,
  `undoBackingByKey`, never while a value is typed) step through the draft's history (`ui/backing`'s "The draft"), heard
  from the next beat; no snackbar, no confirmation.
- **A song's backing** is edited on the song editor's Visual pane (`ui/screens/songEditor`), the same workbench
  (`BackingWorkbench`) over the editor's text, and the retired Edit backing's route `song/…/backing` opens the editor
  there, a song's styles alone in its style sheet (`ui/songBacking`).
