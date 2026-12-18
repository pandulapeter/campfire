<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Split the song page's grid file by what its declarations are for

**Kind:** structure  ·  **Severity:** medium  ·  **Platforms:** all
**Files:** `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView/grid/SectionGrid.kt`,
new `SearchedGrid.kt`, `SongArrangement.kt`, and `RowFlow.kt` beside it
**Challenged:** amended — the search goes to a new `SearchedGrid.kt` (`SongGridSearch.kt` would reach about 560 lines),
nothing needs widening (every `private` stays with its only reader), the function lengths and imports made exact, the
Baseline Profile note made no blocker

## Problem

`SectionGrid.kt` is 707 lines against the 500 a main source file may have, so `check_sizes.py` refuses every change that
leaves it longer: the next fix of the page layout has to move lines out first, under the pressure of that fix. It holds
four things: the grid itself, the search for a column count, the arrangement of a grid into pages, and the flow of
sections into rows. Its top-level declarations (unchanged from `445ac7fbdb` to `review-85`'s head), with their lines:

```
class SectionGrid, hasSameCellsAs, expandedTo, emptyGrid, isReadWithoutStepping   1–91      the grid
data class SearchedGrid, searchColumnCount, balancedAmong, BALANCE_MARGIN         93–196    the search
class SongArrangement, SectionGrid.arrange, SPACE_ABOVE_PERCENT                   198–400   the arrangement
singleColumnGrid                                                                  402–407   the grid
balanceIntoCells, flowIntoRows, forEachWideRow, pagesOf, SectionGrid.pageCount,
isBetterRow                                                                       409–707   the flow into rows
```

## Fix

A behaviour-preserving split as the `code-style` skill defines one: the same declarations moved verbatim, each KDoc
with its declaration, nothing else changed in the commit. No `private` widens: `balancedAmong` and `BALANCE_MARGIN` are
read only by `searchColumnCount`, and `SPACE_ABOVE_PERCENT` only by `arrange`, each moving with its reader.

- `SearchedGrid.kt`: `SearchedGrid`, `searchColumnCount`, `balancedAmong`, `BALANCE_MARGIN` (about 110 lines). Not
  `SongGridSearch.kt`, which is 455 lines and would pass 500 with them.
- `SongArrangement.kt`: `SongArrangement`, `SectionGrid.arrange`, `SPACE_ABOVE_PERCENT` (about 205 lines).
- `RowFlow.kt`: `balanceIntoCells`, `flowIntoRows`, `forEachWideRow`, `pagesOf`, `SectionGrid.pageCount`, `isBetterRow`
  (about 300 lines), beside `StripFlow.kt` and `ColumnFlow.kt`.
- `SectionGrid.kt` keeps the class, `hasSameCellsAs`, `expandedTo`, `emptyGrid`, `isReadWithoutStepping`, and
  `singleColumnGrid` (about 105 lines).

The imports follow their readers: `kotlin.math.ceil` to `SearchedGrid.kt`; `ColumnCenteringHold` (KDoc) and
`kotlin.math.max` to `SongArrangement.kt`; `max` to `RowFlow.kt` too; `sectionChunkStarts` (KDoc) stays. Every KDoc
link between the files (`[arrange]`, `[flowIntoRows]`, `[pageCount]`, `[balanceIntoCells]`) stays in one package and
resolves as before; `SongGridSearch.kt`'s local `SectionGrid.pageCount` still calls the top-level one.

`arrange` (154 lines, signature to closing brace) and `flowIntoRows` (143) stay past the 120-line limit for a function;
they are not split here, since that is no verbatim move. `check_sizes.py` judges a function moved in the same change
against its old self, so all four files go into one commit.

Check the move mechanically: the sorted list of top-level declarations of the four files after equals that of
`SectionGrid.kt` before, and `git diff --color-moved=dimmed-zebra` shows only moved lines and import lines. No
`CLAUDE.md`, skill, or KDoc names `SectionGrid.kt`, and no test or other module reaches a declaration through its file
facade (the grid's tests are in the same package and call them by name).

The Android Baseline Profile lists the moved functions under `SectionGridKt`; those entries go stale until
`prepare-release` regenerates the profile, which costs only their precompilation: release routine, nothing to do here.

## Tests

None new. `./gradlew :presentation:song-view:desktopTest` (the grid's tests need no change) and
`./gradlew :tools:screenshots:test`.
