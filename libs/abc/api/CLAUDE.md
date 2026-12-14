<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:abc:api

The contract of the staff notation engraver: depends on nothing, so no app type leaks in.

- `AbcRenderer.render` **never throws** (cancellation aside): anything that goes wrong is `AbcRendering.Failed`, and the
  caller keeps the ABC text on screen.
- A rendering is a list of `AbcSystem`s, one `<svg>` each (the tune's header first, then one per staff system), so a
  layout can keep a system whole. **The systems of one rendering are read together, in order**: abc2svg writes its
  `<style>` and `<defs>` once, into the first system needing them. Its class numbers (`fN`) keep counting across
  renders in one engine, so they mean nothing outside their rendering and never go into a cache key.
- Both outcomes carry the renderer's `AbcMessage`s, placed on the tune as the caller passed it (lines and columns from
  zero, never the format lines the renderer adds), null where it cannot tell: the editor marks them in the text. Some
  are about where the page broke a line, so the editor renders on a page of `AbcRenderer.TEXT_LINE_WIDTH`.
- Lyrics (`AbcSystem.LYRICS_CLASS`) are set `AbcSystem.LYRICS_ROOM` times larger than they are meant to be drawn, so
  the notes are spaced for a typeface wider than the renderer's width tables (Inter's).
- `AbcTablature.isReadBy` is the one test of whether a tune has a tab voice, which alone reads an `AbcTablature`: the
  engine and the song page (keying a plain staff without the reader's tab fretting) share it.
- `AbcRenderer.perform` is the tune as it is heard, from the same renderer, so what sounds is what the staff shows; times
  are positions in the tune (`AbcPerformedTune.UNITS_PER_WHOLE_NOTE`), the caller choosing the tempo.
- Every note drawn is boxed by an invisible `<rect>` (`AbcSystem.NOTE_CLASS`) whose `NOTE_START_ATTRIBUTE` is the
  note's offset in the tune as passed, as `AbcHeardNote.offset` is: a reader of the SVG keeps it apart and draws nothing
  of it.
