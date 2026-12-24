<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/songBacking

A song's backing played from its page (`SongBackingControls`, `rememberGridBacking`: song details, which only plays it) and the sheets its styles are picked and edited in (`SongStyleSheets`), which only the
song editor's Visual pane opens (`LocalSongStyleOpener`, from a part's style chip, its Styles row, and a part's
sheet), writing into the editor's field, one undo step each (`SongStyleWrites`, `EditorStyleWrites`); only Save writes
the file. Nothing is named under the sheets' titles: the editor is about one song, named in its bar.

The song's file is where its styles live, and the sheets say so by what they offer, not by a line of text. **In a
song's context a style is the song's own and what the picker's tabs list are starting points**: no sheet here calls one
a style or a style of the library.

## The song's styles

- **A style chip opens this song's styles** (`SongStylesHost`, rows by `songStyleRowsOf`, tested), titled by the
  part's label in the text ("Style for Riff", `sectionLabelOf`): "Default style" first (what it plays beneath), or for
  a lyric section "Same as its bars" (its grid's, `SongStylePick.gridStyle`: the grid's own, else the song's), which
  takes the section's own away, then the file's other styles of the section's meter by name (`songStylesOf`; a
  built-in named by id under its copy's name, `builtInCopiesOf`), the one played marked. A row picked is named on the
  section, written at once (`SongStyleWrites.pick`), nothing copied. Each row's Edit style opens the style sheet on
  it; the song's row offers Choose too (`SongsStyleChoice`, a dropdown of the other styles the file holds of the
  song's meter, a built-in its sections name by id by its name, `SongStyleRows.songChoices`; none where the row is a
  grid's own style): the one picked is written as the song's own style line (`SongStyleWrites.pickSongs`), never
  confirmed, since the style the song had stays in it and parts with a style of their own keep it.
  New style, always last, the Starting point picker (`SongStyleStartHost`, `StyleStartSheet`: From scratch first on
  every tab, then the starting points, none marked, browsed with no caret in the search); a start picked opens the
  style sheet on a copy that is the song's own (below). Both are disabled, not left out, until the built-ins are read.
  A tab's sheet lists the song's style first, as a grid's does (a tab naming none plays it, as a tune does), its header
  saying whether the song plays the tab (`TabPlayedChoice`, `SongStyleWrites.playTab`, `withTabPlayed`); its New style
  is the tab's own, never the song's. A tune's header names what plays its melody (`TuneInstrumentChoice`).
- **Opening the style sheet stops whatever plays** (`SongBackingControls.openStyleSheet`: the Visual pane's transport,
  a click), whose controls it covers. In a wide window the Visual pane edits the style in its side panel instead, which
  plays on (`SongBackingControls.inPlace`, `ui/workbench`'s `SongStylePanel`). Breadcrumbs: `Song styles sheet opened`
  (grid or lyric section), `Song style sheet opened` (`… on a new style`), `Song style edited in place` /
  `made in place`.

## The style sheet

- **Only the song's style(s), over its own grids** (`SongStyleSheet`, `ui/workbench`), titled by the style's name
  alone (no `*`, no starting point named; "Default style" on the automatic style): pinned, the workbench's transport
  (play and stop with the wait and the count-in, Undo, and Redo of a history of its own; no click, as nowhere in the
  song editor); scrolling, the
  style part alone, with no heading of its own: the Replace… pill (a starting point poured into the style, From scratch
  emptying it, its name kept, one undo step, `BackingSession.pour`, tested; named for what it does to the style, its
  sheet naming that style; New style on the automatic style, where it replaces nothing and gives the song a
  style) beside the swing, Default style for the song, a checkbox with its label on every style (never a chip, whose check moves its label, nor a button that leaves the song's own style: unchecked, the song
  has none; one undo step), greyed out with its reason under it, never left out, on a style of another meter than the
  song's (`defaultStyleFitOf`), the
  parts that play it named (`stylePlaysNoteOf`, unlinked, the page being covered; then the built-in the style is the same as, read off the
  styles and never stored, gone once a step is edited), the chips of every style the song holds, played or not, whatever its meter (always shown), ending
  in New style, the step grid, a track's sheet. A style no section plays loops over the section the sheet was opened
  for. Remove, in the header (`SheetRemoveButton`, the sheet left open, as the removal is one undo step of its own; none
  on the automatic style), takes the style edited out of the song: nothing else does, since the song keeps every style
  it holds (`ui/backing`). No tempo, key, chart, or song meter: the meter pill is the style's own
  (`StyleTimeSignaturePill`), refitting it bar by bar (`refitted`), the parts' meters untouched; the picks of one opening
  of its sheet are one undo step, each made from the style as opened, so a meter browsed and put back loses no step.
- **A new style is made in the sheet's draft** (`SongStyleEditing.create`, tested), as its history's first step: a
  copy of the start, made the style of the section it was started for, or the song's where the song plays the automatic
  style and the section with it, and named (`NewStyleNames`, tested): one that becomes the song's "Main style"; else for
  the section as the song labels it ("Chorus style", `style_of_section`); else the starting point's name, "Extra style"
  from scratch; apart from the song's styles (`numberedStyleName`: "Chorus style 2"). The name sheet then opens over the
  style sheet (`naming`, `named`), that name offered selected so a key typed replaces it, Done or a dismissal keeping
  it; the creation and that first name are one undo step. A pour names nothing.
- **Duplicate style** (the header, the side panel's actions) copies into the draft, no Save first: played by no part,
  named on from the original, then named as a new style is, one undo step. Duplicate song's icon is its; Save to your
  styles takes another. Not on the Backing screen, whose Save as new style… is its copy.
- **The title renames the style** (`CampfireBottomSheet`'s `titleEdit`; none for the automatic style): Rename style
  (`StyleNameSheet`, counted as an overlay), whose Done is disabled while the name is blank or another style's of the
  song (`isStyleNameFree`). Done renames it wherever the song names it (`SongStyleEditing.rename`,
  `withStyleRenamed`, tested; a built-in named by id becomes a block of the song's own), one undo step. Breadcrumb:
  `Backing style renamed`.
- **It loops only the plays of the style edited** (`SongStyleEditing`, `ui/backing`), in song order, at the song's
  pitch and overridden tempo, the session's track mix heard; another style picked on its chips moves the loop there
  from the next beat, and every edit is heard from the next beat. Space plays and stops the sheet's loop.
- **Nothing is written while it is open.** However it closes (its close button, a swipe, Escape, back, the screen
  leaving) its loop stops and, only where the styles changed, they are written once, as Save would write them
  (`SongStyleWrites.writeEdited`, `songStyleWriteOf`); where the song no longer holds the text the sheet opened on in
  a line it changed, nothing is written.
