<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: a tempo or time change no longer starts a page

**Status:** draft, checked against the code on 2026-12-14 (`main` at 654839a0cd). Nothing is implemented.
Issue: [#26, Page break on time change](https://github.com/pandulapeter/campfire/issues/26).

**Goal:** a later `{tempo}` or `{time}` is a line of the page where it stands, and the song is laid out as if it were a
comment: no forced page, no forced column, a song that fits the screen read whole. The click, which can no longer take
the page as the signal, plays the timing most of the screen is played in, until the player picks another with the
metronome icon after a timing line.

**Non-goals:** no stored format changes, nothing new in the dock. The timing line still cuts its section
(the rest headed by its fold toggle alone, keyed `~n`), so no saved fold moves. One column (`timingIndexAtReadingLine`),
a song scrolling by itself (`joinedTimings`, `autoScroll`), the backing (each grid in its own timing), the PDF, and the
Metronome feature switched off all behave as today. A `{time}` inside one grid changing the backing from that line is
not part of this plan (two grids with the `{time}` between them already play right).

## Decisions

Recorded so that the run does not reopen them. The first and the fifth are the owner's (the issue's reply, and
2026-12-14); the others are the plan's recommendations, which the owner may still overrule before the run.

1. **No page is forced.** The ruling "a later `{tempo}` / `{time}` starts a page of its own … since the page is the
   signal" (`songView/model/CLAUDE.md`, `ui/metronome/CLAUDE.md`) is withdrawn.
2. **In pages the click plays the timing most of the screen's played lines are under**, an earlier one winning a tie.
   Rejected: the timing at the top of the page (today's `timingIndexAt`, which would click 5/4 through both verses
   under the issue's one-line 5/4 intro), and the song's opening alone (wrong from a lasting change on). A short odd
   stretch is the player's to count, as with any metronome; a lasting change is followed within half a page.
3. **The section cut stays.** Joining a timing line into its section would renumber the `~n` fold keys.
4. **A timing line is not left alone at a page's or column's end** where a layout of as few pages avoids it: a scoring
   penalty, never a hard rule, since the page count decides first (`LayoutScoring`).
5. **A metronome icon after every timing line sets the click to that line's tempo and time signature.** It neither
   starts nor stops the click (the dock's chip does). The plan adds:
   - **The pick holds for the screen it was made on.** In pages it ends once the song settles anywhere else, so a
     5/4 picked for an intro is not carried to a page with no line to undo it on; in one column it ends when the
     reading line comes under another change. Decision 2 then decides again.
   - **The line the click follows is marked**, picked or not: the other timing lines and their icons fade to 60 %
     (never the primary colour, never the disabled 38 %).
   - **A song with a later change shows its opening as a timing line above its first line** (the owner's,
     2026-12-14), so the opening has an icon too: one line in the form of the others, the tempo and the time signature
     in force, whichever of the two changes later. A change written before the first line already is that line; a
     song that changes neither shows none.

## How it works today

All paths are under `presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/songView`
(`SV`) or `presentation/feature-song-details/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails`
(`SD`); tests mirror them under `commonTest`.

- `SV/model/SongLyricsModel.kt`: `timingStretchesOf(sections)` returns `TimingStretches(starts, timingSections)`.
  `starts` is 0 plus every `RenderSection.Timing` that a line of the song comes before; `timingSections` is the section
  each change is in force from (0 for one written before the first line).
- `SV/model/SongUnits.kt`: carries `timingStarts`, `timingSections`, `isTimingSection`, and `slice(from, until)`, which
  only the stretch search calls.
- `SV/grid/SongGridSearch.kt`:
  - `searchGrid` searches each stretch with `searchSegment(totalWidth, units.slice(…), sectionOffset, maxRowHeightPx)`,
    puts the grids end to end (`concatenated()`, `SV/grid/ConcatenatedGrids.kt`), and reports `fits = false`, so such a
    song is always stepped through.
  - `isPagedBySections` is also true for a songbook (`sectionCount > MAX_CUT_SECTION_COUNT`) with a change, to make it
    one column the click can follow by section.
  - `isNarrowSection` excludes timing sections from side-by-side pairs.
  - `stripOf` hands `units.timingStarts` to `flowIntoStrip`.
- `SV/grid/StripFlow.kt`: `flowIntoStrip` flows each stretch of `timingStarts` on its own, so each starts a column (the
  issue's screenshot).
- `SV/SongRows.kt`, `SV/grid/SectionPlacement.kt` (`songRowsOf`), `SV/grid/StripPlacement.kt` (`stripRowsOf`): hand the
  stepping `timingSections`, the stops (`stepOffsets`, `stepSections`), and `pieces` (every unit placed, with its
  section).
- `SD/SongPageTimings.kt`: `SongTimingEffect` maps `SongStepper.headedOffset` to a change's index, with
  `timingIndexAt` in pages and `timingIndexAtReadingLine` in one column (`SD/stepping/RowSnapping.kt`), and tells
  `onStretchChanged`, which the click and the tempo chip read.
- `SD/stepping/PiecesOnScreen.kt`: `piecesOnScreen(offset, viewport, rows, window)` already names the pieces on the
  screen in every way a song is read (rows, a strip's columns, one column), as `SongStepper.shownPieces` uses it.

## Steps

One commit each, in this order; each compiles and passes its module's tests on its own. Read the `CLAUDE.md` of each
package before editing it, and load the `code-style` and `commit-messages` skills.

### 1. Lay the song out as one stretch

- `SongGridSearch.searchGrid`: always the whole song,
  `searchSegment(totalWidth, units, sectionOffset = 0, availableHeightPx = availableHeightPx)`. With one caller left,
  drop `searchSegment`'s `segment`, `sectionOffset`, and `availableHeightPx` parameters and the `unitOffset` and
  `copyOfRange` arithmetic that served them, where that stays a mechanical edit; rewrite the comment above `searchGrid`.
- `isPagedBySections = spec.isSingleColumn`; delete the comment about a songbook's second column.
- `isNarrowSection`: keep `!units.isTiming(section)`, with the reason now being that a timing line says how what is
  under it is played, so nothing stands beside it.
- `flowIntoStrip`: drop the `timingStarts` parameter and the `stretchStarts` loop (one `flow.choices` / `fill` /
  `program` pass from 0 until `unitCount`); fix its KDoc.
- Delete what nothing calls any more: `SongUnits.timingStarts` and `slice`, `TimingStretches.starts` (keep
  `timingSections`; a function returning the list alone is enough), `ConcatenatedGrids.kt`. `SectionGrid.joinsPrevious`
  and `startsPage` stay: `SectionCutting` still produces joined rows.
- Fix the KDoc that describes the old rule: `SongUnits` (class doc and `isTiming`), `timingStretchesOf`,
  `withoutEmptyTimings` (a change no line follows changes nothing, so it is still dropped), `SongRows` (`timingSections`
  no longer "starts a stop of its own").
- Tests:
  - `SongGridSearchTest`: replace `every stretch of a song that changes its tempo starts a page` with one asserting
    that a song with a change that fits the screen is one page, laid out as the same song without the change's
    forced start; delete `a songbook with tempo changes is one column`.
  - `StripFlowTest`: delete `a change of tempo or time starts a column of its own`; drop the parameter from the helper.
  - `SectionGridTest`: delete the `concatenated` tests.
  - `FakeSectionMetrics.songUnitsOf`: drop `timingStarts`.
  - `RenderSectionsTest` (the four tests from `a change written before the first line …`): assert `timingSections`
    only, renamed away from "stretch".
- Docs, in this commit: `SV/model/CLAUDE.md` ("Tempo and time changes": the line stands where it is written, cuts its
  section, forces no page; the rest unchanged) and `SV/grid/CLAUDE.md` (replace the "Tempo and time changes" bullet:
  never half of a side-by-side pair, nothing else special).
- Commit: `Keep a song on its page where its tempo or time signature changes.`

After this step the click still follows `timingIndexAt` (the stop's first section), which is wrong for a page with a
change in its middle until step 3; do not land step 1 without step 3.

### 2. Keep a timing line with what it heads

- `SV/grid/LayoutScore.kt`: `LayoutScoring` takes `isKeptWithNext: (section: Int) -> Boolean`.
  - `columnCost(from, end)`: before the early return, add `STUB_PENALTY` where `end < unitCount`, `isSectionStart(end)`,
    and `isKeptWithNext(unitSections[end - 1])`.
  - `SectionGrid.score`: the same penalty where a unit starts a section, the unit before it is of a kept section, and
    the two are neither in one cell nor stacked on one page (a row that `joinsPrevious` under it is not stranded).
- Thread it the way `isStanzaBreakBefore` is threaded, to the four constructions of `LayoutScoring`
  (`SectionCutting.kt` twice, `StripFlow.kt`, `SongGridSearch.kt`), as `units::isTiming`.
- Tests: in `LayoutScoreTest` (or wherever `columnCost` is tested; grep) the penalty and its absence at the song's end;
  one `StripFlowTest` or `SectionPagingTest` case where a timing line that would fit at a column's end moves to the
  next with its section.
- Docs: one sentence in `SV/grid/CLAUDE.md`'s bullet from step 1.
- Commit: `Keep a tempo or time change on the page of the lines it is for.`
- If the threading turns out to touch more than those files and their tests, stop and report rather than widen it:
  comments and key changes between sections live without this today.

### 3. The click follows what most of the screen plays

- `SV/SongPiece.kt`: add `playedLines: Int = 0` (KDoc: `SongUnits.playedLineCount` of its unit). Fill it in
  `songRowsOf` and `stripRowsOf` from `units.playedLineCount[unit]`.
- `SD/stepping/RowSnapping.kt`: replace `timingIndexAt` with a pure function over the screen's pieces, for example
  `timingIndexOf(pieces: List<SongPiece>, timingSections: List<Int>): Int`:
  - a piece's change is `timingSections.indexOfLast { it <= piece.section }` (-1 is the song's opening);
  - sum `playedLines` per change and return the one with the largest sum, the earliest of equals;
  - where no piece on the screen has a played line (pictures, folded sections), the first piece's change;
  - -1 for no pieces or no `timingSections`.
- `SD/SongPageTimings.kt`, `SongTimingEffect`: in pages, call it with
  `piecesOnScreen(offset, scrollState.viewportSize, flingBehavior.rows, flingBehavior.readingWindow)` at the headed
  offset (null stays "say nothing yet"); the `isContinuous` branch is untouched. Check that `scrollState` here is the
  one `SongStepper.shownPieces` reads (a strip scrolls sideways). Fix the KDoc of `SongTimingEffect` and
  `SongPageTimings`.
- Tests, `RowSnappingTest`: replace the three `timingIndexAt` tests with the function's rule: the opening where the
  screen is before every change; a one-line stretch outvoted by the verses under it (the issue's intro); a lasting
  change taken once most of the screen is under it; the earlier of a tie; the fallback without played lines; a strip
  (pieces of two columns). The `timingIndexAtReadingLine` tests stay.
- UI test, one, in `tools/screenshots` beside the other song details tests (read `tools/screenshots/CLAUDE.md` first):
  a synthetic song with a later `{time}` that fits the default window shows both timing lines on one screen with no
  step buttons. Do not add the issue's attachment to the repo (its lyrics are copyrighted).
- Docs, `ui/metronome/CLAUDE.md`, "Tempo and time changes inside a song": the first bullet becomes decision 2 (a change
  is a line where it stands; in pages the click plays what most of the screen's played lines are under, from beat one
  of the next bar; `timingIndexOf`, tested); the last bullet drops "no forced page". The one-column bullet stays.
- Commit: `Play a song's click in the tempo and time signature most of the page is in.`

### 4. The metronome icon after a timing line

Steps 1 to 3 stand without this one; it may land later.

- **The opening's line.** Where the sections hold a `RenderSection.Timing` after a line of the song and none before
  the first line, the model puts one for the header's `{tempo}` and `{time}` in front of the first `Lines` section
  (`SongLyricsModel`, beside `withoutEmptyTimings`; only when timings are shown). `timingStretchesOf` already reports
  such a line at section 0. Check what a section inserted there does to the fold keys (they are keyed by label and
  occurrence, so nothing should move; `RenderSectionsTest` has the cases to extend), to `shownSectionBlocks` and
  `joinedTimingsOf` (which map sections to blocks), and to `SongTimingEffect`'s `stretches`, whose index 0 is then the
  opening: the click must still read "no change" as the opening's own tempo with its setlist or library override, so
  either keep the opening out of `stretches` or map it to `null` in `onStretchChanged`.
- **The icon.** `SV/SongTimingLine.kt` becomes a row: the text, then an icon button. Grep for the app's existing small
  icon button and for how the metronome icon is drawn (`ic_metronome_body`, `ic_metronome_pendulum`) before making
  anything; the button's padding inside the line follows `presentation/CLAUDE.md`. Its height must not make the line
  taller than the touch target needs, and `SectionMeasurements`' `flatPastWidestOf` probe for timing lines must still
  hold (the probe's test says). The line takes `isFollowed: Boolean` (the rest at 60 %) and `onPick: () -> Unit`,
  threaded from `SongSectionItem` the way a section's play button reaches the page (grep its callback up to
  `SongPages`). No icon in the PDF, in the editor's Visual pane, or in the import preview: `onPick` is nullable and
  null draws the line as today.
- **The pick.** In `SD/SongPageTimings.kt`, a `pickedIndex` state beside the effect: `onPick(index)` sets it and tells
  `onStretchChanged` at once; the `snapshotFlow` clears it when the headed offset settles on another value (pages) or
  the automatic index changes (one column), then reports the automatic one. `isFollowed` is the index
  `onStretchChanged` was last told.
- **String:** one content description for the button ("Play the click at this tempo" in the wording of its
  neighbours), in every language (`code-style` skill).
- Tests: the pick's reducer as a pure function (set, cleared by a step, kept by the same offset reported again,
  cleared by the reading line's change) in `commonTest`; the opening's line in `RenderSectionsTest`; one UI test beside
  step 3's: tapping the later line's icon changes the dock's tempo chip, stepping away and back restores it.
- Docs: `ui/metronome/CLAUDE.md` (decision 5 as three sentences under the bullet from step 3) and `SV/model/CLAUDE.md`
  (the opening's line).
- Commit: `Add a metronome button to each tempo and time change of a song to play the click as written there.`

### 5. Close the roadmap entry

In the last commit of the run (or one of its own): remove the "Page break on time
change" line from `documentation/ROADMAP.md`, `git rm` this plan, and check nothing else links to it.

## Verifying

- `./gradlew :presentation:song-view:desktopTest :presentation:feature-song-details:desktopTest` after each step;
  `./gradlew desktopTest` and `./gradlew :tools:screenshots:test` before landing (a UI test that relied on a forced
  page will fail there; fix it to the new rule).
- A song without a later change takes the same code path as before (`timingStarts.size < 2` returned the whole-song
  search), so the demo "House of the Rising Sun" must render unchanged at 800 × 600 and at phone width; one render of
  each, compared with `main`, is the layout check.
- One render of a synthetic song shaped like the issue's (a one-line 5/4 grid, a one-bar 4/4 grid, two verses, and a
  chorus) at tablet portrait with paging by column: the intro, the second grid, and the first verse share a column.

## Risks

- **A layout's page count can drop for existing songs with changes.** That is the point; reading positions are kept
  by section (`ReadingAnchor`), not by page number.
- **`STUB_PENALTY` reused for the timing line** could tip a near-tie between two layouts of songs with changes only;
  songs without changes score as before, since `isKeptWithNext` is false for every section of theirs.
