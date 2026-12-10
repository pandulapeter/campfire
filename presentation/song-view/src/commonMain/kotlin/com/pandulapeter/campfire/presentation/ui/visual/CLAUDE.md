<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation — ui/visual

The song of the song editor's Visual pane, drawn as it is sung and edited in place (`VisualSong`); the workbench's
`VisualSongHost` wires it to the draft. Words are typed in place, as on Text; Preview stays read only.

- **The parts are the song's blocks in the order the text writes them** (`ChordProSongBlocks`, `ui/chart`'s `SongPart`):
  a block of grids is drawn as the chord lane's sections, any other (an empty lyric environment too) as a head (its
  title; with grids "Sung over Intro" or "No backing", its times and groove) over its lines. A block holding a grid and
  lyrics is drawn as its grids, its words left to Text.
- **Every part moves whole**: dragged by its head's handle or a long press on its name (the lane's drag), or Move up /
  Move down in its sheet. The `{tempo}` and `{time}` lines before a part go with it.
- **A part's sheet** (`VisualSectionSheet`, nothing to save): its name (the kinds' chips, written as the environment with
  no label so the song view names it in the reader's language, and Other, a label of the player's own; a recall none),
  Duplicate, Repeat for a chorus, Move up, Move down; for a lyric section Add section below, Merge with the one above
  (where `withBlockMerged` can), and Use chords of… (other lyric sections holding chords, its own kind first;
  `withChordsCopied`), each closing the sheet; then what plays under it (`ui/chart`'s `SungSectionContent`), Remove in
  the header while another part is left. A part removed is drawn as it was until the sheet has slid out, inert.
- **Add section** stands at the song's end whatever the Backing tracks say (`AddPartButtons`): the kinds, Other…, and
  Repeat chorus where a chorus is written out (`LyricSectionKindMenu`), an empty lyric section (`withSectionInserted`)
  typed into at once; with the backing, **Add bars** beside it adds a grid (`ui/chart`'s `AddSectionButton`). A section
  added from a sheet is typed into once the sheet has slid out; after a menu the editor takes the focus back only where
  nothing in it holds it.
- **Lines are drawn as the song view draws them** (`SongLineWithChords`, in the song's direction), the chords in the
  reader's notation, the chord heard over a sung syllable lit. A line with no chord keeps a chord row's room. A line the
  text continues over several is drawn alone; a chord row's marks are typed on Text.
- **A line's words selected are typed into in place** (`VisualLineEditing`, one line at a time): the line becomes
  `SongLineWithChords`' field, laid out as drawn, the caret at the character selected, kept above the touch keyboard
  (`rememberKeptAboveKeyboard`). Each chord stays over its letters (`ChordProLyricWords`); brackets and a zero width
  space typed are left out. Enter splits the line; Backspace at the start (a zero width space before the words,
  `VisualLineFieldState`) joins it to the lyric line above in its part, or takes out the stanza gap above
  (`joinedLineOf`); a forward Delete there joins nothing. Under a written line typed into stand its actions
  (`TypedLineActions`, the part sheet's pills, taking no focus, counted as the line for a press and the keyboard): Chord
  at the caret (also Ctrl / Cmd + K; typing goes on there once its sheet closes), Delete line (typing going on above,
  else below, `typedAfterDeletionOf`), and New section from here (`withBlockSplit`, not on a part's first line). No
  right-click menu: a line pressed shows them.
- **An empty line exists only on the screen** (`VisualLineEditing.pending`): a blank line would end a paragraph, and the
  text never holds one the player did not ask for. Add line, Enter at the end of a line's words (at their start: before
  it), and a part with no line ("Type the words", `EmptyPartLine`) start one; its first character writes it
  (`withLinesAdded`), typing going on as one run. Enter on it, or typing ending, drops it; Backspace goes to the line
  above. A line emptied of words and chords leaves the text (`withLineRemoved`) and is pending at its place; a
  paragraph's only line takes the paragraph, and typing ends. Typing ends at a press outside the line, Escape, or the
  touch keyboard put away, the focus going back to the editor (`LocalTypingEndFocus`) so its keys are heard. The field
  draws the line as typed until the draft catches up; a change from elsewhere is followed, and one that moves the
  text's lines ends the typing, since a line is named by its index (`OutsideLineMoves`).
- **Lines pasted** into a line (two with words or more; fewer are typed) are read as Text reads a paste, one undo step,
  typing ending (`workbench/PastedLyrics.kt`; ChordPro kept as written, its chords kept): sections or directives of
  its own go after the part, an empty part going; else the stanzas, the first after the line, each further one a verse after the part. A song with no line at all offers
  **Paste lyrics** under its first empty part (`pasteTargetOf`), the clipboard read at the press.
- **A line's gestures are one detector** (`lyricLineGestures`): a tap and a drag never both take a press, and a press
  moved more up or down than sideways is the page's scroll. Where they landed is read from the drawing
  (`LyricLinePlacement`, never in composition), mapped back to the written words (`writtenPositionOf`).
  - **A chord selected** opens its sheet (`LyricChordSheet`: `ui/chart`'s `ChordPicker`, Remove); a pick is written at
    once. Its line is kept above the sheet where the pane can scroll that far (`PickedChordPlace`; the pane gains room
    under its content as tall as the sheet), and a place a chord is being added at is marked with a "+".
  - **A place on the chord row selected** opens Add chord over the character under it; the first pick writes the chord
    before that character, after any chord already there (`ChordProLyricChords`).
  - **A chord dragged sideways** follows the finger on a chip and is dropped where its first character then stands, so
    it keeps its column over the syllable it lands on. An annotation or a chord row's mark is neither picked nor dragged.
- **Every edit is one undo step of the editor's field** keeping the caret, written into the draft's text as it is when
  it runs; a part is named by its place among the blocks, a chord by its line and bracket. A draft moved from outside
  the pane (`BackingSession.moves`, which no write of the pane's own counts) closes the part's and the chord's sheets
  (`OpenedLyricSheets`), since their block or line may now name another. A run of typing is one step (`TypingRun`).
- **With the Backing tracks off** (`isBackingShown`) the song's own editing stays; gone are the suggestions, Add bars,
  every head's groove, timing, and what it is sung over, a part sheet's backing, and a grid sheet's tempo, time
  signature, Groove, and Show in the song. A grid hidden from the song is not drawn (`shownSectionsOf`,
  `shownBlocksOf`): a part dragged or moved over one passes it (`blockOffsetOf`), so the text keeps the order shown.
- Breadcrumbs, never words or chord names: `Visual section renamed` / `duplicated` / `repeated` / `moved` / `dragged` /
  `removed` / `added` / `inserted` / `merged`, `Visual chorus repeated`, `Visual chords copied`, `Visual chord picked` /
  `added` (each `: suggested`, `: typed`) / `moved` / `removed`, `Visual line added`, `Visual line edited` (once per
  line typed into) / `split`, `Visual line removed` (`: emptied` by typing), `Visual section split`, `Visual lines joined`, `Visual lyrics pasted`
  (`: converted`, `: ChordPro`) / `not pasted: nothing to paste` / `refused`.
