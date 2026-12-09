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
`VisualSongHost` wires it to the draft. Preview stays read only; words are typed on Text.

- **The parts are the song's blocks in the order the text writes them** (`:libs:chordpro`'s `ChordProSongBlocks`,
  `ui/chart`'s `SongPart`): a block of grids is drawn as the chord lane's sections (bars, sheets, lights, as `ui/chart`
  says), any other as a head like a grid's (its title; on a song with grids "Sung over Intro" or "No backing", its times
  and groove) over its lines. A block holding a grid and lyrics is drawn as its grids, its words left to Text.
- **Every part moves whole**: dragged by its head's handle or a long press on its name (the lane's drag, haptics
  included), or Move up / Move down in its sheet; a grid's Move moves the part holding it. The `{tempo}` and `{time}`
  lines before a part go with it, every other part keeping what it played in.
- **A part's sheet** (`VisualSectionSheet`, nothing to save): its name (the kinds' chips, written as the environment
  with no label so the song view names it in the reader's language, and Other, a label of the player's own in the kind
  picked, else the one it is, else a verse; a recall none), Duplicate, Repeat for a chorus (a `{chorus}` after it), Move
  up, Move down, then what plays under it (`ui/chart`'s `SungSectionContent`), Remove in the header while another part
  is left. A part removed is drawn as it was until the sheet has slid out, its controls inert.
- **Lines are drawn as the song view draws them** (`SongLineWithChords`, padding and all, in the song's direction), the
  chords in the reader's notation, the chord heard over a sung syllable lit. A line with no chord keeps a chord row's
  room over its words. A line the text continues over several is drawn alone.
- **A line's gestures are one detector** (`lyricLineGestures`), so a tap and a drag never both take a press, and a
  press moved more up or down than sideways is the page's scroll. Where they landed is read from the drawing
  (`songView`'s `LyricLinePlacement`, never in composition), a place in the padded words mapped back to the written
  ones by the chords' places (`writtenPositionOf`).
  - **A chord selected** opens its sheet (`LyricChordSheet`: `ui/chart`'s `BarChordPicker` with Previous chord, the last
    chord written before it, and Remove). A pick is written at once.
  - **A place between letters selected** opens Add chord there; the first pick writes the chord, the sheet then picking
    for it. A chord is set before the character there, after any chord already standing at it (`ChordProLyricChords`).
  - **A chord dragged sideways** leaves its place (`liftedChord`, its room kept) and follows the finger on a chip,
    dropped where its first character then stands, so it keeps its column over the syllable it lands on (the
    chords-keep-their-columns rule). An annotation or a chord row's mark is neither picked nor dragged.
- **Add line** under a section (never a recall) asks for the line's words (`AddLineSheet`) and writes them after its
  last lyric line.
- **Every edit is one undo step of the editor's field** keeping the caret, written into the draft's text as it is when
  it runs; a part is named by its place among the blocks, a chord by its line and bracket.
- **With the Backing tracks off** (`isBackingShown`, the editor's) the song's own editing stays: a part renamed,
  duplicated, repeated, moved, dragged, and removed; chords picked, added, dragged, and removed; Add line; a grid's
  name, Times (its repeat signs, drawn in the song), bars, and chords. Gone: the suggestions, Add section (a new section
  is a grid), every head's groove, timing, and what it is sung over ("Nothing is sung over it" too), a part sheet's
  backing (`SungSectionContent`), and a grid sheet's tempo, time signature, Groove, and Show in the song. Grids are
  still drawn as the song's sections, but not one hidden from the song, which only the backing plays
  (`shownSectionsOf`, `shownBlocksOf`): a part dragged or moved over one passes it, its place counted by block
  (`blockOffsetOf`), so the text keeps the order the pane shows.
- Breadcrumbs, never words or chord names: `Visual section renamed` / `duplicated` / `repeated` / `moved` / `dragged` /
  `removed`, `Visual chord picked` (`: previous`) / `added` / `moved` / `removed`, `Visual line added`.
