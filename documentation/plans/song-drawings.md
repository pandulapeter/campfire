<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: drawing on songs

The reader draws on a song with a finger, a pen, or a mouse: circles a word, highlights a line, writes a breath mark. The
drawing stays where it was put however the song is laid out afterwards.

## Decisions

- **In the song file**, as tags, covers, and pictures are: one directive a stroke, on the lines above the line it is
  drawn at, so it is synced, backed up, exported, and shared with the song and needs no sync collection of its own:
  `{x_campfire_mark: tool="pen" color="red" at="12" path="0 -40 12 3 …"}`. Other apps and older versions pass it by.
- **A stroke belongs to one line of lyrics**, the nearest to its middle, wherever else it reaches. `at` is the character
  of the line's words nearest its middle (chords, padding, and markup not counted), so transposing, resizing, and wrapping
  carry it along. `path` is in hundredths of the lyrics' font size, from that character's start on its baseline: the first
  point, then each point as a step from the one before. A stroke along the words also names where it ends (`to`, `span`),
  so that it is stretched and cut with them. A song with no line of lyrics cannot be drawn on.
- **Two tools** (pen, highlighter), **four named colors** the theme draws so that they read on it, an eraser taking whole
  strokes, undo. No text tool: comments and annotations are the file's own.
- **A mode of song details**: "Draw on song" in the menu; a bar of tools in place of the app bar's contents, not the dock, so that the page does not move; Done writes the file once,
  leaving in any other way does too. Never in read only mode, an import preview, or a followed song, which still show drawings.
- Shown on the page and in the PDF. A "Drawings" switch in Features hides them and the tool.
- A recalled chorus shows the chorus's drawings, being the same lines.

## Steps

1. `:libs:chordpro`: model, reading, writing, highlighting; round trip and line break tests.
2. Song view: strokes drawn by the line that holds them.
3. Song details: the mode, its gestures, tools, and the write under the song's write lock.
4. The switch, strings in every language, the PDF, UI tests, docs.
