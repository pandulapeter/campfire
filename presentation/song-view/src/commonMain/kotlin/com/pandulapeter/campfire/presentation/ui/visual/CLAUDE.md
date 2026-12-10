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

- **The parts are the song's blocks in the order the text writes them** (`:libs:chordpro`'s `ChordProSongBlocks`,
  `ui/chart`'s `SongPart`): a block of grids is drawn as the chord lane's sections (bars, sheets, lights, as `ui/chart`
  says), any other (an empty lyric environment too, a new song's verse) as a head like a grid's (its title; on a song with grids "Sung over Intro" or "No backing", its times
  and groove) over its lines. A block holding a grid and lyrics is drawn as its grids, its words left to Text.
- **Every part moves whole**: dragged by its head's handle or a long press on its name (the lane's drag, haptics
  included), or Move up / Move down in its sheet; a grid's Move moves the part holding it. The `{tempo}` and `{time}`
  lines before a part go with it, every other part keeping what it played in.
- **A part's sheet** (`VisualSectionSheet`, nothing to save): its name (the kinds' chips, written as the environment
  with no label so the song view names it in the reader's language, and Other, a label of the player's own in the kind
  picked, else the one it is, else a verse; a recall none), Duplicate, Repeat for a chorus (a `{chorus}` after it), Move
  up, Move down, for a lyric section Add section below, Merge with the one above (where `withBlockMerged` can), and Use
  chords of… (the other lyric sections holding chords, its own kind first; `withChordsCopied`), each closing the sheet,
  then what plays under it (`ui/chart`'s `SungSectionContent`), Remove in the header while another part
  is left. A part removed is drawn as it was until the sheet has slid out, its controls inert.
- **Add section** stands at the song's end whatever the Backing tracks say (`AddPartButtons`): a popup of the kinds,
  Other…, and Repeat chorus where a chorus is written out (`LyricSectionKindMenu`), adding an empty lyric section
  (`withSectionInserted`) typed into at once; with the backing, **Add bars** beside it adds a grid (`ui/chart`'s
  `AddSectionButton`). A section added below from a sheet is typed into once the sheet has slid out, so its focus is
  not the closing sheet's; the editor takes the focus back after a menu only where nothing in it holds it.
- **Lines are drawn as the song view draws them** (`SongLineWithChords`, padding and all, in the song's direction), the
  chords in the reader's notation, the chord heard over a sung syllable lit. A line with no chord keeps a chord row's
  room over each row of its words. A line the text continues over several is drawn alone, and a chord row's marks are
  typed on Text.
- **A line's words selected are typed into in place** (`VisualLineEditing`, one line at a time): the line becomes
  `SongLineWithChords`' field, laid out as drawn (the padding an output transformation), the caret at the character
  selected, the line scrolled above the touch keyboard as it rises (`rememberKeptAboveKeyboard`, the keyboard's room
  being the editor's content padding). Each chord stays over its letters (`ChordProLyricWords`); brackets and a zero
  width space typed are left out, a no-break space written as a space. Enter splits the line, the caret going to the new
  one; Backspace at the start (heard through a zero width space before the words, `VisualLineFieldState`) joins it to
  the lyric line right above in its part, or takes out the stanza gap right above (`joinedLineOf`); a forward Delete
  there joins nothing.
- **An empty line exists only on the screen** (`VisualLineEditing.pending`, a place among a block's lines): a blank
  line would end a paragraph, and the text never holds one the player did not ask for. Add line, Enter at the end of a
  line's words (at their start: before it), and a part with no line yet ("Type the words", `EmptyPartLine`) start one;
  its first character writes it (`ChordProBlockLines.withLinesAdded`), typing going on in the line written as one run.
  Enter on it, or typing ending, drops it; Backspace goes to the end of the lyric line above. A line whose every word is
  taken and that has no chord leaves the text (`withLineRemoved`, with the run's undo step) and is pending at its place;
  a paragraph's only line takes the paragraph, and typing ends. Typing ends at a press
  outside the line, Escape, or the touch keyboard put away, the focus going back to the editor (`LocalTypingEndFocus`)
  so its keys (Undo) are heard. The field draws the line as typed until the draft catches up, so nothing typed is put
  back; a change from elsewhere (an undo) is followed, and one that moves the text's lines (an undo of a split) ends the
  typing, since a line is named by its index (`OutsideLineMoves`).
- **A line's gestures are one detector** (`lyricLineGestures`), so a tap and a drag never both take a press, and a
  press moved more up or down than sideways is the page's scroll. It hears a press before a field does, so a typed
  line's chord row stays its own, its words the field's. Where they landed is read from the drawing (`songView`'s
  `LyricLinePlacement`, never in composition), a place in the padded words mapped back to the written ones by the
  chords' places (`writtenPositionOf`).
  - **A chord selected** opens its sheet (`LyricChordSheet`: `ui/chart`'s `ChordPicker`, with no Previous chord, the
    chord before being a suggestion like any other, and Remove). A pick is written at once. While a chord's sheet is
    open its line is kept above the sheet where the pane can scroll that far (`PickedChordPlace`, from the sheet's
    `onTopMoved`; the pane gains room under its content as tall as the sheet, taken back gliding as it closes, so the
    song's last line can rise too), and a place a chord
    is being added at is marked with a "+" where the chord will hang.
  - **A place on the chord row selected** opens Add chord over the character under it; the first pick writes the chord, the sheet then picking
    for it. A chord is set before the character there, after any chord already standing at it (`ChordProLyricChords`).
  - **A chord dragged sideways** leaves its place (`liftedChord`, its room kept) and follows the finger on a chip,
    dropped where its first character then stands, so it keeps its column over the syllable it lands on (the
    chords-keep-their-columns rule). An annotation or a chord row's mark is neither picked nor dragged.
- **Every edit is one undo step of the editor's field** keeping the caret, written into the draft's text as it is when
  it runs; a part is named by its place among the blocks, a chord by its line and bracket. A draft moved from outside the
  pane (a sync the editor follows, an undo of its field: `BackingSession.moves`, which no write of the pane's own counts,
  a groove picked in a sheet included) closes the part's and the chord's sheets (`OpenedLyricSheets`), since their block
  or line may now name another. A keystroke is written at
  once, a run of typing one step (`TypingRun`, grouped as the Text field groups its own).
- **With the Backing tracks off** (`isBackingShown`, the editor's) the song's own editing stays: a part renamed,
  duplicated, repeated, moved, dragged, and removed; chords picked, added, dragged, and removed; Add line; a grid's
  name, Times (its repeat signs, drawn in the song), bars, and chords. Gone: the suggestions, Add bars, every head's groove, timing, and what it is sung over ("Nothing is sung over it" too), a part sheet's
  backing (`SungSectionContent`), and a grid sheet's tempo, time signature, Groove, and Show in the song. Grids are
  still drawn as the song's sections, but not one hidden from the song, which only the backing plays
  (`shownSectionsOf`, `shownBlocksOf`): a part dragged or moved over one passes it, its place counted by block
  (`blockOffsetOf`), so the text keeps the order the pane shows.
- Breadcrumbs, never words or chord names: `Visual section renamed` / `duplicated` / `repeated` / `moved` / `dragged` /
  `removed` / `added` / `inserted` / `merged`, `Visual chorus repeated`, `Visual chords copied`, `Visual chord picked` / `added` (each `: suggested`, `: typed`) / `moved` / `removed`, `Visual line
  added` (a pending line's first words), `Visual line edited` (once per line typed into) / `split`, `Visual line removed:
  emptied`, `Visual lines joined`.
