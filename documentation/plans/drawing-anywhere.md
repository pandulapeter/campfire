<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: drawing anywhere on a song

**Status:** proposed; the format needs the owner's approval. Best done before drawings are first released, since the format
is final from then on.

Every stroke hangs from one line of lyrics, which is why it survives text size, transposing, and columns
(`ui/drawing/CLAUDE.md`). It is also why nothing can be drawn on a tab, a grid, sheet music, or a page without lyrics, why
a bracket along a verse keeps its height when the verse grows, and why a note in the margin moves with a word.

## Proposal

Keep the anchor and give it more to hold on to. Today's strokes keep their meaning and their bytes.

1. **Any written line**: a stroke may hang from a tab, a grid row, a comment, a section's heading, notation, or a picture.
   Along a line of text it is placed by character, elsewhere by a share of the block's width and height.
2. **Two anchors**: a stroke that covers several lines also names the lowest one, and is stretched between the two, so a
   bracket or an arrow still spans its lines as they wrap and grow. Where a column break parts the two, each column draws
   its half.
3. **The margin**: a stroke that starts beside the words hangs from the line's edge, not from a character, and stays there.

A free layer over the page was considered and dropped: it is right only on the screen, at the text size, and in the key it
was drawn in.

## Format

New attributes of `{x_campfire_mark}`: `lines="4"` (how many written lines down the second anchor is) and `edge="start"`
or `edge="end"` in place of `at`. A stroke stands above the line it hangs from, as now; one on a line inside a tab, a grid,
or notation stands above its environment and names the line in it (`line="3"`), since those environments are handed on as
written.

## Steps

1. The model, parser, and writer, with round-trip tests, and `ChordProLyricMarks.withMarksMoved` for the new anchors.
2. Placement: the lines that are not lyrics report where they are, as `MarkedLine` does; strokes are drawn over them.
3. Two anchors and the margin, on the page and in the PDF.
4. The visual editor's edits keep them (`DrawnLineEditsTest`), and "There are no lyrics here to draw on" goes.

Deleting a line takes the strokes that start on it along; one that only ends there ends on the line before.
