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

A song's backing played from its page (`SongBackingControls`, `rememberGridBacking`: song details and the song editor's
Preview, which only play it) and the sheets its grooves are picked and edited in (`SongGrooveSheets`), which only the
song editor's Visual pane opens (`LocalSongGrooveOpener`, from a part's groove chip, its Grooves row, and a part's
sheet), writing into the editor's field, one undo step each (`SongGrooveWrites`, `EditorGrooveWrites`); only Save writes
the file. Nothing is named under the sheets' titles: the editor is about one song, named in its bar.

The song's file is where its grooves live, and the sheets say so by what they offer, not by a line of text. **In a
song's context a groove is the song's own and what the picker's tabs list are starting points**: no sheet here calls one
a style or a groove of the library.

## The song's grooves

- **A groove chip opens this song's grooves** (`SongGroovesHost`, rows by `songGrooveRowsOf`, tested), titled by the
  part's label in the text ("Groove for Riff", `sectionLabelOf`): "Song's groove" first (what it plays beneath), or for
  a lyric section "Groove of its bars" (its grid's, `SongGroovePick.gridGroove`: the grid's own, else the song's), which
  takes the section's own away, then the file's other grooves of the section's meter by name (`songGroovesOf`; a
  built-in named by id under its copy's name, `builtInCopiesOf`), the one played marked. A row picked is named on the
  section, written at once (`SongGrooveWrites.pick`), nothing copied. Each row's Edit groove opens the groove sheet on
  it; on the automatic style, which has nothing to edit, the song's row offers Choose in its place (`SongsGrooveChoice`,
  a dropdown of the grooves the file holds of the song's meter, a built-in its sections name by id by its name,
  `SongGrooveRows.songChoices`): the one picked is written as the song's own groove line (`SongGrooveWrites.pickSongs`).
  New groove, always last, the Starting point picker (`SongGrooveStartHost`, `GrooveStartSheet`: From scratch first on
  every tab, then the starting points, none marked, browsed with no caret in the search); a start picked opens the
  groove sheet on a copy that is the song's own (below). Both are disabled, not left out, until the built-ins are read.
- **Opening the groove sheet stops whatever plays** (`SongBackingControls.openGrooveSheet`: the Visual pane's transport,
  a click), whose controls it covers. In a wide window the Visual pane edits the groove in its side panel instead, which
  plays on (`SongBackingControls.inPlace`, `ui/workbench`'s `SongGroovePanel`). Breadcrumbs: `Song grooves sheet opened`
  (grid or lyric section), `Song groove sheet opened` (`… on a new groove`), `Song groove edited in place` /
  `made in place`.

## The groove sheet

- **Only the song's groove(s), over its own grids** (`SongGrooveSheet`, `ui/workbench`), titled by the groove's name
  alone (no `*`, no starting point named; "Song's groove" on the automatic style): pinned, the workbench's transport
  (play and stop with the wait and the count-in, the click, Undo, and Redo of a history of its own); scrolling, the
  groove part alone, with no heading of its own: the Reset pill (a starting point poured into the groove, From scratch
  emptying it, its name kept, one undo step, `BackingSession.pour`, tested; on the automatic style it gives the song a
  groove) beside the swing, the chips of every groove the song holds of its meter, played or not (always shown), ending
  in New groove, the step grid, a track's sheet. A groove no section plays loops over the section the sheet was opened
  for. Remove, in the header (`SheetRemoveButton`, the sheet left open, as the removal is one undo step of its own; none
  on the automatic style), takes the groove edited out of the song: nothing else does, since the song keeps every groove
  it holds (`ui/backing`). No meter, tempo, key, chart, or saves to the library.
- **A new groove is made in the sheet's draft** (`SongGrooveEditing.create`, tested), as its history's first step: a
  copy of the start, made the groove of the section it was started for, or the song's where the song plays the automatic
  style and the section with it, and named for the section as the song labels it ("Chorus groove", `groove_of_section`;
  a section with no label, and a groove that becomes the song's, take the starting point's name, "New groove" from
  scratch), apart from the song's grooves (`numberedGrooveName`: "Chorus groove 2"). The name sheet then opens over the
  groove sheet (`naming`, `named`), that name offered selected so a key typed replaces it, Done or a dismissal keeping
  it; the creation and that first name are one undo step. A pour names nothing.
- **The title renames the groove** (`CampfireBottomSheet`'s `titleEdit`; none for the automatic style): Rename groove
  (`GrooveNameSheet`, counted as an overlay), whose Done is disabled while the name is blank or another groove's of the
  song (`isGrooveNameFree`). Done renames it wherever the song names it (`SongGrooveEditing.rename`,
  `withGrooveRenamed`, tested; a built-in named by id becomes a block of the song's own), one undo step. Breadcrumb:
  `Backing groove renamed`.
- **It loops only the plays of the groove edited** (`SongGrooveEditing`, `ui/backing`), in song order, at the song's
  pitch and per-device tempo, the session's track mix heard; another groove picked on its chips moves the loop there
  from the next beat, and every edit is heard from the next beat. Space plays and stops the sheet's loop.
- **Nothing is written while it is open.** However it closes (its close button, a swipe, Escape, back, the screen
  leaving) its loop stops and, only where the grooves changed, they are written once, as Save would write them
  (`SongGrooveWrites.writeEdited`, `songGrooveWriteOf`); where the song no longer holds the text the sheet opened on in
  a line it changed, nothing is written.
