<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a long song written as one block opens on the Visual pane without a freeze

**Status:** the per-letter work is done; opening is left. `visual/` is
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/`.

## Done

- A letter typed into a lyric line no longer converts or re-reads the whole song in `EditorBackingField`:
  `ChordProLyricEdits` (`:libs:chordpro` `edit/`, the summary cache's harmless-edit rule, which the cache now asks too)
  tells a lyric edit, and the conversions (`LineWiseMemo`), the built-in copies, and the Add backing offer
  (`KeptAcrossLyricEdits`) are carried across it. `standardTextOf` stays unmemoized: the playhead calls it off the main
  thread. `EditorBackingFieldReferenceTest` holds every write against a fresh reference in every notation.
- A letter recomposes only the row typed into (`visual/PartLines.kt`): each row takes its own line, equal across
  readings, and reads the part's lines only as it acts.

Web production build, headless Chrome on the Windows laptop, 2,000-line songs, main-thread ms a letter (median of 5
alternating runs, the line at the top):

| Song | Before | After the conversions | After the rows |
|---|---|---|---|
| verses, 1x | 164 | 95–97 | 100 |
| verses, 4x | 504 | 230–243 | 197 |
| one block, 1x | 414 | 342–405 | 273 |
| one block, 4x | 1,730 | 838–1,370 | 575 |

(The middle column's two figures are two series on a loaded machine; each pair of columns was alternated in its own
series, so compare neighbours.)

## Left

- **Opening a 2,000-line one-block song** composes, measures, and draws every row at once, since a part is windowed
  whole (`visual/WindowedPart.kt`): 2.4 s without a frame at 4x on the web. Window the rows inside a part as the parts
  are windowed: a row keeps its place in the composition while typed into (`TypedRow` key), jumps and the backing's
  follow must still find a row away from the screen, and a placeholder keeps the part's height.
- **What a letter still costs in proportion to the song**: one parse (`BackingDraftReading`), the page's derived models
  in `VisualSongHost` (`songChartPartsOf`, `visualPartsOf`, `drawnContents`), `VisualPart.hashCode` of the part typed
  into (the window's height key), and every row's skip check in that part. A block still costs 2–3 times verses of the
  same length per letter.

## Measuring

Scratch tooling, never committed: a probe on the `EditorTypingCostTest` harness (`runAppTest`, a generated song of
200 to 2,000 lines in verses or one block, 40 letters typed after 10, JFR when asked) for the desktop, and the web
production build (`:app:web:wasmJsBrowserDistribution`) driven over the Chrome DevTools protocol with CPU throttling
at 1x and 4x, alternating two builds, medians of at least five runs. Opening: the longest main-thread task from Edit
song file until 3 s of quiet.
