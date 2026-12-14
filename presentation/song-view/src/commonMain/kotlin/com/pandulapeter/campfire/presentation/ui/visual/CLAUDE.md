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

The song editor's Visual pane: the song drawn as sung and edited in place, wired to the draft by the workbench's
`VisualSongHost`.

## Parts and what they hold

- **The parts are the song's blocks in the order written**; a section's own sung-over and style lines are its head's,
  never shown as other content. A head's title is a section's name, else its place ("Section 2", never its first
  words). A part, grid, or comment written for an instrument is named for it ("Verse 1 · Guitar"); a negated or unknown
  selector names nothing.
- A tab's or tune's selector names the instrument its music is written for, so it is typed as written (its start line
  is in the field), never picked on its row. Two tabs written back to back for different instruments are two rows.
- **Tabs, `abc` tunes, and pictures are drawn under their row** by song details' own song view, for the reader's
  instrument as song details keeps them; nothing on the pane is transposed. A tab's row has song details' chips and
  its drawing lit as heard: the chart's row of a tab, never its bars again in lane form, since no note is edited on a
  staff. LilyPond, SVG, and grids among the words stay rows; so does all of it on the Backing screen, which provides
  no drawing.
- **A part holding a grid draws its bars first, then all else it holds as a lyric part draws its own** (its lines typed
  into, notes, tabs, pictures, lines as written), whatever their order in the file: a line is never written inside a
  grid, the part is never cut above one, and its only line taken out leaves the grid.
- **A part that is one item** (a tab, a tune, a picture, a text block, a recall) **is its head alone with the item under
  it**: the head names it (a tab's instrument, a tune's name) and holds a tab's or tune's chips, and no row names it
  again; what has no drawing shows its lines as written.
- **Every part moves whole**, the `{tempo}` and `{time}` before it too.
- **The pane's rhythm is the song view's** (`SECTION_GAP` before a head, `HEADER_GAP` after it, as `SectionHead` lays
  it out).

## Backing on the pane

- **Which parts share a grid's bars is said in words, never by color** ("Played over the bars of Verse", "Heard under
  Verse 1, Verse 2"). **Each name is a link to that part**: it moves the page as a pedal's step does until the part's
  head is at the top (which the backing follow takes as the reader's own scroll), and the part flashes a faint tint on
  arrival so the eye finds where it landed; the app has no reduced motion setting to follow. A hidden grid is drawn
  whenever a link to it is (both need the backing), so a link never has to reveal one.
- **Every part the backing plays has song details' controls on its pencil's own line** (never after the head's widest
  line), drawn into the pencil's touch target, whose room past the icon would read as a gap between two groups. The
  style chip, outlined alike whether the part names its style or plays the song's, opens the sheet of the song's styles (`ui/songBacking`), **the one place a part's style is picked**: no
  grey style line on the pane's heads and no style pill in a part's sheet. A hidden grid has the play button alone.
  Under 600 dp they take a line of their own, so the name is not cut short. It all stops with the pane.
- **What a lyric section is played over is a note under its head**, while the play and style chips say only how it
  plays, so the bars and their style never stand in each other's place. **Add backing** stands in the note's place on
  a lyric section holding chords that plays nothing (no recall, which plays its chorus's), with no "No backing" beside
  it. It is one undo step: over bars already holding the part's chords, else a new hidden grid (named first, numbered
  where the name would bind another), which every other part of the same chords playing nothing is played over too.
  One matching set of bars is taken at once; otherwise a dropdown offers matching bars, New bars only where none match
  (it would play the matching bars anyway), then similar ones. So a part reuses the bars the song plays it over rather
  than copying them or taking an intro a few chords off. No sheet opens, nothing plays, and the part holds still on the
  screen as the grid comes in above it.
- **The backing is followed as song details follows it**, however it was started. The page keeps the part heard in
  view, suspended by the reader's own scroll until another part is heard, and never while a line is typed into. A part
  played over a grid is followed by its lines alone: the grid's bars, written elsewhere, never pull the page to them; a
  grid is followed only where it plays at its own place (`ChordLane.isFollowedAt`).
- **With the Backing tracks off** only the song's own editing stays: no suggestions, Add bars, styles, a grid's
  timing, or backing on heads and sheets; a lyric part's sheet keeps its tempo and time signature, which the dock and
  the metronome read without the backing too. A grid hidden from the song is not drawn, and a part moved over one
  passes it, so the text keeps the order shown.

## Sheets and adding

- **A part's sheet has nothing to save.** Its kinds' chips clear a label that only repeats a kind, so the song view
  names it in the reader's language; every part keeps what it plays. Who it’s for only where its own start line takes a
  selector. A part removed or merged is drawn as it was, inert, until the sheet has slid out.
- **Add bars** has a menu of names of its own, so it stays a button beside Add.
- In the editor a section, grid, or note the pane adds is written for the Shortcuts' **Who it’s for** instrument where
  its start takes a selector; a split, a recall, and Add backing are not.
- A note's look chips keep a short name short, and a `{highlight}` stays as written until one is picked.
- **An annotation is a chord made of words**: typed behind the chord sheet's Words chip, written `[*…]`, pressed and
  dragged as a chord. **A chord row's marks** are offered under the picker only at a place on a row of no words, and a
  mark opens on them alone, with Remove. Each is a token of the row (`ChordProRowTokens`): a chord or mark added or
  dragged lands between two, so a marked row is never typed into nor made a lyric line. Words or a mark added close the
  sheet; a chord added stays picked for.

## Typed as written

- **A tab, a tune, a text block, and lines the pane has no drawing for are typed as written** (`VisualSourceField`): a
  press makes their own lines, start and end line included, one field over them alone at their place
  (`ChordProLinesField`: the Text pane's letters, highlighting, and problems), never wrapping. Nothing on the pane sends
  the player to Text.
- A tab or a tune stays drawn under its field, drawn again once typing rests, never per letter.
- One typing at a time with the lines' (`VisualLineEditing.source`); it ends as a line's does, and once no item starts
  at its first line any more (typed into a directive or words). A change from outside within its lines is followed; one
  past them that moves lines ends it (`OutsideLineMoves`).
- Each edit is written as the stretch that changed over the lines as typed over, a run of typing one undo step; nothing
  where those lines are no longer at their place. Every letter taken takes the item out, never leaving a blank line.
- **Move up, Move down, and Remove stand beside the field** (a note's are in its sheet): an item walks past one line or
  item at a time, across parts, as a note does, typing going on in it; a tab or tune never lands inside a section,
  passing one whole.
- Only where the editor draws (`LocalVisualDrawnContents`): the Backing screen types nothing as written.

## Typing into a line

- **A line's words are typed into in place**, one line at a time, laid out as drawn, the backdrop moving nothing. Each
  chord stays over its letters; brackets and a zero width space typed are left out. Joining is the part sheet's Merge;
  no right-click menu.
- **Every line can be selected**: a press anywhere but on a chord or mark. A chord row holding marks is selected with no
  caret (never typed into), the place pressed where its Chord adds one; Up and Down pass through it.
- **The selected line's actions are one row, never wrapping** (a wrapped row takes the height a phone's keyboard
  leaves): Chord, Add, Move up, Move down, More, Chord's and Add's names dropped for their icons where the row has no
  room. More is a dropdown, never a sheet, and takes every action of the line the row has no place for. Nothing in the
  row or its menus takes the focus; moving and cutting go on typing at the caret. Add adds a note after the line, and a
  tab or tune after its part, which no section can hold.
- **A line written over several** (`\` at a line's end) is typed into, picked, dragged, and moved as it reads, and
  written on one line by its first edit, in that edit's undo step: every writer edits one written line. A line only
  looked at keeps its breaks.
- A line not typed into is one screen reader node, its chords' changes its actions. A press that only stops the page's
  fling does nothing.
- **An empty line exists only on the screen** (`VisualLineEditing.pending`): a blank line would end a paragraph. Its
  first character writes it; Enter on it, or typing ending, drops it. A line emptied leaves the text and is pending at
  its place; a paragraph's only line takes the paragraph.
- **The pending line and the line it is written as are one field in one place of the composition** (`PartRows`, keyed
  by the typing session), so the text input session goes on and a touch keyboard keeps the word it is composing.
- A change from elsewhere that moves the text's lines, or puts another line where the one typed into was, ends the
  typing, since a line is named by its index (`OutsideLineMoves`); a change to that line's words alone it follows.
- **Lines pasted** are read as Text reads a paste, one undo step, typing ending, ChordPro kept as written; a paste is
  first cropped to its song by the page model, so it lands a moment after it is made.
- **A line's gestures are one detector**: a tap and a drag never both take a press, and a press moved more up or down
  than sideways is the page's scroll.
- **Every edit is one undo step of the editor's field**, written into the draft's text as it is when it runs; a part is
  named by its place among the blocks, a chord by its line and bracket. A draft moved from outside the pane closes the
  part's, chord's, and note's sheets. A run of typing is one step.
- Breadcrumbs name kinds, never words or chord names.
