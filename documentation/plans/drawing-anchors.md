<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: drawings on tabs, grids, and notation that stay on their notes

**Status:** not started. It changes what a song file stores, so the owner decides; best done before drawing on tabs, grids,
and notation is released.

## The problem

A stroke on lyrics hangs from a character of the words, and lands right at every width, in the PDF, and in right-to-left
songs. One on a tab, a grid, or notation is counted from the top of the whole (`RunPiece`), so it is right only where the
run is laid out as it was when drawn. In renders of one song:

- at 400 dp, a circle drawn at 760 dp around a fret of a tab's second row is around another fret, and in a right-to-left
  song beside the tab; one around notes of a tune is around other notes,
- in the PDF, which fits that tab on one row, the circle of its second row is over the grid under it, and one on the first
  row is half a digit off; the one on the tune is around other notes.

## The format

A stroke with no `at` gains `on`, what its middle is on, and `from`, where that stood from the run's top as it was drawn, in
the hundredths of the lyrics' font size the path is in:

- a tab: its line and column as written,
- a grid: its line and bar,
- notation: the note, by its place in the tune (`AbcSystem.NOTE_START_ATTRIBUTE`), counted as the nth note of the block
  rather than by its offset, which any edit before it moves.

The path stays as it is, from the run's top. A reader moves the stroke by how far `on` stands from `from`; a version that
does not know the two draws it as today, and keeps them (`LyricMarkDirectives.withPlaces`). An `on` the run no longer holds
is ignored. Strokes written before have none and stay where they are drawn today, which is why this is worth doing before
release.

## Steps

1. **`:libs:chordpro`**: the two attributes read and written, and kept right by the editor's edits of a tab's or a grid's
   lines and columns, as `at` is by those of a lyric line.
2. **`ui/drawing`**: one function per kind of run answering "what is nearest to this point" and "where is that now", over
   the tab's wrapped rows, the grid's cells, and the engraved notes' boxes; `PlacedRunPiece` picks the row by the second. The
   page, the visual editor, and the PDF (`PrintRunMarks`) take the same answer.
3. **Shape**: a stroke keeps its shape and only moves. Stretching one with the spacing of the notes under it is not worth its
   cost.
4. **Tests**: a stroke drawn at one width stands on the same note at another, in a right-to-left song, and in the PDF.
