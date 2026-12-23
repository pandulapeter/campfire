<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The drawing format

What is drawn on a song in Campfire is written into the song's own ChordPro file, as custom `x_campfire_mark` directives,
which every other ChordPro program ignores. This is version 1 of that format, the first released. Its files are frozen as
a test fixture (`libs/chordpro/src/commonTest/…/edit/DrawingFormatV1.kt`), which every later version must read and write
back unchanged.

```
{x_campfire_mark: tool="pen" color="red" at="6" path="0 -40 12 3 40 -8"}
{x_campfire_mark: tool="highlighter" color="yellow" at="0" to="11" span="560" path="0 -30 560 0"}
[Am]There is a [C]house

{x_campfire_mark: tool="pen" color="red" at="0" down="2" drop="840" path="-60 -90 -25 10 0 960 25 10"}
They [Am]call the [C]Rising Sun
And it's [Am]been the [C]ruin
Of [D]many a poor [F]boy

{x_campfire_mark: tool="pen" color="blue" note="2" path="-40 0 40 -40 40 40 -40 40 -40 -40"}
{start_of_tab}
e|-0---2---|
B|---1-----|
{end_of_tab}

{x_campfire_mark: tool="highlighter" color="green" bar="0" to="1" span="600" path="-150 0 900 0"}
{start_of_grid}
| C . . . | G . . . |
{end_of_grid}
```

A stroke hangs from something of the song (a character, a note, a bar), never from a place on a page. Text size, chords,
transposition, columns, the width of the screen, and the PDF all lay a song out differently, and a stroke goes with what it
was drawn on.

## Where a stroke stands

Each stroke is a directive of its own, on one written line of its own (never continued on the next with a backslash),
directly above what it is drawn on:

- **a line of lyrics**, or
- **the start directive of a whole tab, grid, or block of notation** (`{start_of_tab}`, `{start_of_grid}`,
  `{start_of_abc}`, `{start_of_ly}`, `{start_of_svg}`, and their short forms).

Several strokes on one thing stand one under the other, in the order they were drawn. Nothing else is written between them
and it, not even a blank line. A reader finds a stroke on lyrics that got separated from its line on the next line of lyrics
of the same section, past blank lines and other directives; one on a tab, a grid, or notation only right above it. A stroke
that is above neither belongs to nothing: it is not drawn, and it stays in the file.

## Attributes

| Attribute | | Value |
|---|---|---|
| `tool` | required | `pen` or `highlighter` |
| `color` | | `red`, `yellow`, `green`, or `blue`; red where it is missing or unknown |
| `at`, `note`, `bar`, or `line` | exactly one | what the stroke hangs from, a number counted from 0 |
| `to` and `span` | both or neither, but for a `to` with a `down` | where a stroke along several of them ends |
| `down` and `drop` | both or neither, with `at` alone | where a stroke over several lines of lyrics ends |
| `row` | with `at` alone | `chords` for a stroke on the name of the chord at that character, anything else as if left out |
| `path` | required | the points of the stroke |

Colours are names rather than values, since a program shows each as its own theme needs it to be read.

### What it hangs from

| Attribute | On | Counts | The path starts from |
|---|---|---|---|
| `at` | a line of lyrics | the characters of its words, without chords and tags | the character's start, on the baseline |
| `note` | a tab | its notes, frets starting in the same column being one | the middle of the topmost of its frets |
| `note` | an ABC tune | its notes as written, in every voice | the middle of the note |
| `bar` | a grid | its bars as written | the middle of the bar |
| `line` | any of these with no note or bar in it | its lines that are not blank | the start of the line (of its first word, where that is read from the right), halfway up it |

- **A tab's notes** are counted through the whole tab, staff after staff, each from left to right. A number of several digits
  is one fret, and columns are counted from where each string's music starts, after its name.
- **A tune's notes** are counted in the order of its text, whichever voice they are in. Notes in brackets (`[CEG]`) are one.
  Rests, grace notes, chord symbols, decorations, and header fields are not counted.
- **A grid's bars** are all counted, empty and repeated (`%`) ones too, and those of a strumming row.
- A number past the end is the last one there is. A note that is not shown (another part of a score) has its strokes hidden,
  not moved to another note.

### `path`

Pairs of whole numbers: the first point, then each point as a step from the one before. The unit is a hundredth of the
lyrics' font size, so a stroke grows with the text; *x* goes right and *y* goes down. One point alone is a dot. A path holds
at most 2,000 points.

### `to` and `span`

A stroke drawn along the words, around several words of a line, or over several notes or bars also says where it ends: `to` is the last one it is over,
counted as the first is, and `span` how far right of the first it stood as the stroke was drawn (negative where it was to
the left, in lyrics read from the right), in the path's unit. Where the two now stand further apart, the stroke is stretched
between them; where they stand in different rows, it is cut into a piece on each. What reached past either end keeps its
length. Without the two, a stroke keeps its shape.

Words that mix directions (an English name in a Hebrew line) do not stand in the order they are written, so that a stroke
over them has no first and last place along the row. There, `at` is the first character it covers in the order of the text,
`to` the one after the last, and `span` the width those words took as it was drawn. Where they stand in one row as wide as
that, the stroke is as it was drawn; elsewhere it is laid over all of them, row after row.

### `down` and `drop`

A stroke drawn over several lines of lyrics (a circle around two of them, a bracket beside a verse) hangs from the first
line with words that it is over, and also says where it ends: `down` is how many lines of lyrics further down in the same
section the last one is, and `drop` how far below the first it stood as the stroke was drawn, in the path's unit, always
more than 0. A line of chords alone is counted; blank lines and directives are not. A number past the section's end is its
last line, and none is more than 200.

- With the two, *y* starts from the baseline of the **first** row of the line the stroke stands above, whichever row the
  character of `at` is in, and `drop` is measured from there to the baseline of the **last** row of the last line. *x* still
  starts at the character.
- Where the two baselines now stand further apart or closer together, everything between them is stretched or pressed
  evenly. What reached past either end keeps its length, and the width stays as it was drawn.
- Each line draws the part of the stroke that is level with it, so that lines in another column or on another page take
  their part along.
- The stroke goes down only as far as lines of lyrics (and blank lines) follow one another: above a comment, a tab, or
  anything else between them, the last line is the one before it. A line not shown is passed over. Where no second line is
  left to stretch to, the stroke is drawn as high as it was.
- A stroke around words of both the first and the last line also has a `to`, here a character of the **last** line. It goes
  from the row of its `at` to the row of its `to` instead of from the first row to the last, *y* and `drop` counted from
  there too, so that it stays around the words when their lines wrap. Only the row of `to` matters, so an edit of the last
  line's words need not move it. A `span` beside a `down` says nothing.

A stroke over two lines that is around no words of both of them is not written so: a letter written by hand two lines tall
has to stay as it is beside the others of its word.

### `row`

A stroke around the name of one chord, or through it, has `row="chords"`: *y* starts from the baseline of the row of chord
names above the words' row, and *x* still from the character. Where the names are written among the words, it starts from the
beginning of the name on the words' baseline. Where no chords are shown, the stroke is not drawn. A `to`, a `span`, a `down`, and
a `drop` are not written with it.

## Reading and writing

- Attribute names are read in any case and order, with double or single quotes, or none around a value without spaces.
- Numbers are written whole. A reader rounds a decimal one (`2.5`), a point of the path once its steps are added up.
- **What a reader does not know it keeps, byte for byte.** A stroke with an unknown tool, with nothing known to hang from, or
  with an unreadable path is not drawn, and not removed either; an unknown attribute beside known ones is ignored, and stays
  where the stroke is moved, as do a `to` and a `span`, or a `down` and a `drop`, that say nothing it understands.
- A program that moves, splits, or removes a line takes its strokes along. One that adds or takes out characters, notes,
  or bars counts the numbers after them again, and one that adds or takes out a line of lyrics the `down` of the strokes
  going over it.
- Strokes are never part of the lyrics: they are not searched, copied, or printed as text.
