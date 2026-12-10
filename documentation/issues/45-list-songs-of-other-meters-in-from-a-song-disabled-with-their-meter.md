<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# List the songs whose chart is in another meter in From a song…, disabled and named with their meter

**Kind:** ux  ·  **Severity:** low  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/ChartSongPickerSheet.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/ChartSongs.kt`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingChartFromSongTest.kt` (the existing test of `chartSongsOf`),
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
all 15 `presentation/resources/src/commonMain/composeResources/values*/strings.xml`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingChartSongPickerTest.kt` (new: no UI test opens From a song… today)
**Challenged:** amended — a song whose grids are in several meters can never be taken (`fits` needs every grid in the groove's meter), so it stays unlisted rather than promised by "change the time signature"; the line's wording now holds only where a disabled row stands under it (a search can hide every other-meter row); the test files are named as they are (the unit test of `chartSongsOf` is `BackingChartFromSongTest`, and no UI test opens the sheet).

## Problem

On a fresh library the Backing screen's From a song… says "No song's chart is written in 4/4." and lists nothing
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/b-light-31-from-song.png`), although the demo library's House of
the Rising Sun has a chart (in 6/8). The sheet drops every song whose grids are not all in the edited groove's meter
before anything is shown (`ChartSongPickerSheet.kt`):

```kotlin
val fitting = remember(songs, timeSignature) { songs?.filter { it.fits(timeSignature) } }
```

So the one song a new player could try is invisible, and the line does not say what would make it appear (the time
signature pill, which refits the groove to another meter).

## Fix

Keep the pick's behaviour (only a chart of the groove's meter is taken: `ui/screens/backing/CLAUDE.md`, the owner's
Backing screen) and show the rest as what they are.

1. **The list**: after the fitting songs the search finds, the songs of one other meter the search finds (a song with
   exactly one meter in `ChartSong.meters`, not the groove's), each a `CampfireListItem` as the fitting rows are,
   `isEnabled = false` (no click), its supporting line the new string `backing_chart_song_other_meter`, "In %1$s", with
   that meter, after the artist ("Traditional American · In 6/8"), so the reason is on the row. A screen reader hears it
   disabled. A song whose grids are in several meters is left out, as today: no time signature makes it fit, so the
   line below would promise what cannot be done. Rows are keyed by `fileName` in both groups (one song is in one
   group), and the split is `remember`ed on `songs`, `timeSignature`, and the query, as `found` is now; `chartSongs` is
   already worked out once per library change off the main thread with each song's meters (`chartSongsOf`), so a
   3,000-song library parses nothing more and the `LazyColumn` composes only the rows on screen.
2. **The lines**, in place of today's `when` (the empty library's line unchanged):
   - no fitting song in the whole list (search aside) and some other-meter row found by the search:
     `backing_chart_songs_none_for_meter` changes from "No song\'s chart is written in %1$s." to "No song’s chart is
     written in %1$s. Change the time signature to take one of these.", shown above the disabled rows;
   - no fitting song in the whole list and no other-meter row found (only a search can do that, or a library whose
     charts all mix meters): with a query, `songs_no_search_results_hint` as today; without one, the old meaning, "No
     song's chart is written in %1$s.", which the changed string no longer says alone: keep it as a new key
     `backing_chart_songs_none_for_meter_only` holding today's text in every locale (copied, not retranslated);
   - some fitting song exists but the search finds none of them: `songs_no_search_results_hint` where the search found
     no other-meter row either, and no line where it found some (the disabled rows say why they cannot be taken).
3. A pure `chartSongRowsOf(songs, timeSignature, query, normalizeForSearch): ChartSongRows(fitting, others)` in
   `ChartSongs.kt` (beside `chartSongsMatching`), so the split is tested.
4. Strings: change `backing_chart_songs_none_for_meter` (its English text above), add `backing_chart_song_other_meter`
   ("In %1$s") and `backing_chart_songs_none_for_meter_only` (today's text of `backing_chart_songs_none_for_meter`, each
   locale's own), retranslated in the other 14 locales in the same commit (the `code-style` skill).
5. `ui/screens/backing/CLAUDE.md`'s From a song… paragraph: "the other meters' songs listed after them, disabled, each
   naming its meter; a line says to change the time signature where none fits".

Checked: 360 × 640 dp with the keyboard up (the list is the sheet's one scrolling area under the pinned search field;
rows are added inside it); 200 % font; Hebrew (the meter is a name drawn in `nameStyle`'s direction, as the title is);
wide window. Breadcrumbs unchanged (a disabled row cannot be taken). No other plan touches this sheet.

## Tests

- `BackingChartFromSongTest`: a 6/8 song, a 4/4 song, and a song of 4/4 and 6/8 grids with a 4/4 groove split into one
  fitting and one other (the mixed one in neither), the search narrowing both lists.
- UI (`BackingChartSongPickerTest`, new): on a fresh library (the demo's House of the Rising Sun), From a song… shows
  the changed line and House of the Rising Sun as a disabled row naming 6/8; a press on it takes nothing (the chart
  unchanged); a search for a word in no title shows the no results line and no row.
