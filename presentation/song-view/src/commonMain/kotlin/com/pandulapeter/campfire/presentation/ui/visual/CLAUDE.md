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

The song editor's Visual pane, wired to the draft by the workbench's `VisualSongHost`. Nothing on it sends the player
to Text or is transposed.

## Parts

- **The parts are the song's blocks in the order written**, each moving whole with what stands before it. A head's
  title is a section's name, else its place ("Section 2", never its first words). A tab's or tune's selector is typed
  as written, never picked.
- **Tabs, tunes, and pictures are drawn by song details' song view**; LilyPond, an SVG not drawn where it stands (one
  named by its `id`, one that cannot be drawn), and grids among the words stay rows, as all of it does on the Backing
  screen, which provides no drawing. A tab's row is the chart's row of a tab, never its bars again in lane form, since
  no note is edited on a staff.
- **Only parts near the viewport, focused, typed into, or heard are composed** (`PartWindow`), and of a long part only
  such rows (`WindowedRows`); the page stays a `Column` in the scroll the Backing screen's chart shares, not a lazy list.
- **A song past the reader's `LayoutBudget` is not drawn**: the pane says so and Text edits it. Never cut short here, as
  nothing past the cut could be edited.
- **A part holding a grid draws its bars first, then all else as a lyric part**: no line is written inside a grid, no
  part cut above one. A part that is one item is its head alone with the item under it.

## Backing

- **Which parts share bars is said in words, never by color**, each name a link stepping the page to that part as a
  pedal does (the app has no reduced motion setting to follow). A hidden grid is drawn whenever a link to it is (both
  need the backing), so a link never has to reveal one. A part's style is picked only in the song's styles sheet
  (`ui/songBacking`), never on heads or in sheets.
- **Add backing** (a lyric section of chords playing nothing) is one undo step, reusing bars holding its chords, else a
  new hidden grid every like part is played over too. Nothing plays, and the part holds still as the grid comes in.
- **New bars from this part's chords**, in the part's sheet in Add backing's place once it plays something, gives that
  part alone a new hidden grid of its chords, one undo step; the bars it played stay a choice.
- **The backing is followed as song details follows it**, suspended by the reader's scroll, while typing, and while a sheet is open; a part
  played over a grid by its own lines, a grid only where it plays at its place (`ChordLane.isFollowedAt`).
- **With the Backing tracks off** only the song's editing stays: no suggestions, styles, or backing. Bars are
  the song's, read on its page with nothing playing, so Add offers them and they are edited whatever the switch says;
  every part keeps its tempo and time signature on its head and in its sheet, which the dock and metronome read anyway.
  A hidden grid is not drawn, and a part moved passes it, so the text keeps the order shown.

## Sheets and adding

- **A part's sheet has nothing to save.** Kind chips clear a label that only repeats a kind; a part removed or merged
  is drawn inert until the sheet has slid out.
- **Add is one menu wherever it stands** (`AddMenu`: a selected line's, a part sheet's, an empty part's, a gap's over
  a part or after the last, the chart's line with a plus, `ui/chart`): a note and a picture go after the line (an empty part's after its start), all else after the part, and what
  is added is selected at once (a note's sheet, a tab or tune typed as written; a picture lands once the editor keeps
  it, so it is not). It takes **Who it’s for** where its start line
  takes a selector; a split, a recall, and Add backing do not.
- **A part added flashes** (`PartJumps.flash`, no other entrance), the page held still while it is typed into. A note, a
  picture, and a change never flash: the tint would stand behind the whole part holding them.
- A note's `{highlight}` stays as written until a look is picked.
- **Each `{image}` is an item and opens its sheet**, never typed as written (an SVG is): only what the song view honours
  (`width` as a share of the column, `align`), written over what it replaces and keeping every other attribute. Pictures
  come only through the editor's pick (`LocalVisualPicturePick`, none in read only mode or on the Backing screen),
  written at a draft line the editor maps onto its field's and found again by what that line held when it arrives (the
  picture replaced, the line added after), since the field can be edited meanwhile; a replaced picture gone by then is
  not written. Replace and Download hand over and close the sheet.
- **A change is a chip where it takes effect**, before a part too, whose head never says it again (one the app reads;
  any other is typed as written), its sheet the app's
  control for the value. Add offers changes under a line and between two parts, never at the song's end,
  where one changes nothing. **A tempo or time signature added between parts holds from there on**; a part's sheet sets
  that part's alone.
- **An annotation is a chord of words** (`[*…]`); **a chord row's marks** are tokens of a row of no words
  (`ChordProRowTokens`), so a marked row is never typed into nor made a lyric line; a line that becomes one while typed
  into (`[G] -`) keeps its field until typing ends.
- **A chord's shape stays Text's** (Chord shape): `ui/chords` holds no fingering picker to reuse whole.

## Typed as written

- **A tab, a tune, a text block, and lines with no drawing are typed as written** (`VisualSourceField`), start and end
  lines included, never wrapping; a drawing follows once typing rests, never per letter.
- One typing at a time, lines' included (`VisualLineEditing.source`); it ends as a line's does, once no item starts at
  its first line, or when a change past it moves lines (`OutsideLineMoves`).
- Every letter taken takes the item out, never leaving a blank line. Move up, Move down, and Remove stand beside the
  field (a note's and a picture's in its sheet); a tab or tune never lands inside a section.

## Typing into a line

- **Words are typed in place**, one line at a time, the backdrop moving nothing; chords stay with their letters, over
  them or among them as the reader has them. Inline, typing goes on the side of a chord the caret is on, and Backspace
  passes a chord, never takes it (its sheet does). A chord's name typed in brackets becomes the chord as the
  pair is closed, or as the caret leaves one whose inside was typed into, never while it is in it (`[A]` may be on its way
  to `[Am7]`), nor under a press or a pick, which name what they act on by where it stands; until then, and around anything else, brackets are words: what is typed is always seen. No right-click menu.
- **A change of the field is one change of its line** (`ChordProTypedEdit`, made of the line drawn and of the line written
  alike), never applied bracket by bracket: a step in between can be an empty line, which leaves the text.
- **A field's drawing changes only with its edits**: the words are padded from the line its own edit wrote, never from a
  recomposition, or a keyboard writing by offsets lands them where the padding moved them.
- **On a line of chords alone, words are typed by a press anywhere but on a chord**, and go after the chord pressed
  beside: it has no words row to press, and its Chord adds another chord.
- **Every line can be selected**; a row of marks with no caret. **Its actions are one row, never wrapping** (a phone's
  keyboard leaves no height): Chord, Add, Move up, Move down, More (a dropdown, never a sheet). Nothing in it takes
  the focus.
- **A continued line** (`\`) is written on one line by its first edit, in that undo step; one only looked at keeps its
  breaks.
- **An empty line exists only on the screen** (`VisualLineEditing.pending`), since a blank line ends a paragraph. It and
  its written line are one field in one place of the composition (`PartRows`), so a touch keyboard keeps its word.
- **What is typed into keeps its height until the press that ended the typing is over** (`SongPress`: a line with its
  actions, an item typed as written, an empty line): the typing, its focus, and the keyboard end at the press, but a page
  moved then loses the click.
- A change from elsewhere moving the lines ends the typing, a line being named by its index.
- **A line's gestures are one detector**: a tap and a drag never share a press; one moved more up than sideways scrolls.
- **Every edit is one undo step** (a run of typing one), written into the text as it runs; a draft moved from outside
  closes the sheets.
- Breadcrumbs name kinds, never words or chord names.
