<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: drawings over several lines or words

**Status:** not started; the owner wants it before drawing is first released, because it adds to what a song file stores.
Drawing is on `main` and in no release (the last is 6.2.0), so the format may still change with no migration.

## The problem

A stroke hangs from one place (`LyricMark.position`) and is measured in the lyrics' font size. Whatever moves the lines or
the words it covers apart, or together, leaves it with its old shape. Seen by reading the code, not yet reproduced:

1. **Tall strokes**: a circle around two lines, or a bracket beside a verse. It hangs from the one line its middle is nearest
   (`MarkedLines.markOf`) and keeps its height, so it no longer fits once the reader changes Line spacing (-20% to +40%),
   hides the chords or shows them inline, or a line between its ends wraps differently. The PDF has a line spacing, columns,
   and a Chords box of its own, so it can differ from the page every time.
2. **Wide strokes on lyrics that are not "along the words"**: `MarkedLine.markOf` gives a reach only to a stroke at most
   1.2 em high whose ends are apart, so a circle around several words has none. It is not stretched where chords push the
   words apart (another key, chords hidden) and not cut where they wrap. On tabs, grids, and notation any stroke over two or
   more notes or bars has one already.
3. **Tall strokes between things of two kinds**, such as from a line of lyrics into the tab under it.
4. **A stroke around one chord name**, such as a circle: it hangs from the words under the chord, so it slides off the name as
   the two move apart (Line spacing, and Chord distance above all).

Multiplying a stroke by the line spacing is not the answer: it would turn a circle around one word into an oval, and spacing
is only one of the causes.

## The direction

A tall stroke also says the last line it covers and how far below the first that was as it was drawn, as `to` and `span` do
sideways, and is stretched between the two wherever they are now. A stroke on one line stays exactly as it is.

To settle first, with the owner where it changes the format:

- **What names the other line** so that edits, sync, and the editor's Save keep it: a count of lines of lyrics from the one the
  stroke stands above is short, but has to be corrected when a line between them is added, removed, or moved.
- **Which line it stands above**: today the one nearest its middle, while the first one it covers is the natural start.
- **What a stroke is where its ends are no longer in one column or page**, are in a folded section, or one of them is gone: cut
  in pieces, drawn on the first line alone, or hidden. `piecesOn` cuts a sideways stroke at the end of a row.
- **Whether a stroke whose middle is in the chord row** is measured from that row instead of the words under it, and how the
  file says so.
- **What a new end is called**: `to` and `span` already mean a reach along the line, so it needs names of its own.
- **Whether case 3 is anchored or keeps its shape**; a tab's and a grid's rows can be the last line too.

## Where it is

- Format: `documentation/DRAWING_FORMAT.md`; `LyricMark`, `LyricMarkDirectives`, `ChordProLyricMarks`, and `LyricMarkLines` in
  `:libs:chordpro`. Version 1 is held fixed by `DrawingFormatTest` and `DrawingFormatV1`, which change with it while nothing is
  released. Unknown attributes are kept as written, so an older build would draw a new stroke unstretched.
- Placing: `ui/drawing` in `:presentation:song-view` (its `CLAUDE.md` has the rules): `MarkedLines`, `MarkedLine`, `MarkedRun`,
  `RunLayout`, and `StrokePlacing`. Each line draws its own strokes (`Modifier.marked`) and knows nothing of the others'
  places, which is the main thing a tall stroke changes, for the eraser (`marksAt`) too. The PDF does the same per line and
  run in `PrintLyricMarks` and `PrintRunMarks`.
- Edits: `ChordProLyricMarks.withMarksMoved` and `withMarksKept` (`KeptLyricMarks` for lyrics), `SongDrawing.applyTo`, `WrittenDrawings`, and the Visual pane.
- After it: the drawings section of the website's `support/song-format/` and its guide `support/draw-on-song/`, in every language.
  The website's commits about drawing are on its `main`, unpushed until the release.

## How to know it works

The earlier work was tested against the width, the text size, the key, wrapping, right-to-left lines, edits, and sync, and line
spacing was missed. So before designing, list everything that changes a song's layout, from the preferences
(`UserPreferences`), the PDF's options (`PrintSettings`), and what the page itself does, rather than from memory: line spacing,
chord distance, text size, chords hidden or inline, bold lyrics, chord change lines, columns and pages, Continuous and
paged layout, folded sections, recalled choruses, comments hidden, the key and the capo, the instrument and its tabs, and the reading direction.
Then test one set of strokes (a word, a phrase, a circle around several words, two lines, a whole verse, and one over lyrics
and a tab) against each of them, on the page and in the PDF, by asserting that a stroke still covers what it was drawn over.
Whatever fails there and is not listed above belongs to this plan too.
