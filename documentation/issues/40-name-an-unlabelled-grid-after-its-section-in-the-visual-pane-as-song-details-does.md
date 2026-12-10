<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Name an unlabelled grid after the section holding it in the Visual pane, as song details and the sung-over sheet do

**Kind:** ux  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SongChartParts.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SungPartTitles.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SectionTitle.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/LaneSection.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/BackingChordLane.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/CLAUDE.md`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingChordLaneHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/visual/VisualSong.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/VisualSongHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SectionSheetHost.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SungChoice.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SungSectionContent.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/SungSectionBacking.kt`,
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/chart/SongPartTest.kt`,
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songEditor/EditorBackingSungTest.kt`
**Challenged:** amended — the sung-over sheet names a grid by the file's name for it (`gridNamesOf`: the section's label, else its kind in the file's own word, `intro`), not as song details does, so its rows now show the same title (a display `title` on `SungChoice`, the written `name` unchanged); only the first unlabelled grid of a section takes the section's name (as `gridNamesOf` finds only the first), so two grids of one section are never both "Intro"; and the claim of no file shared with plan 38 is corrected.

## Problem

House of the Rising Sun writes its two grids unlabelled inside named sections:

```
{start_of_intro: Intro}
{start_of_grid}
…
{start_of_solo: Organ solo}
{start_of_grid}
```

Song details heads them "Intro" and "Organ solo"
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/s-wide-07-rising-play-in-view.png`), and the Visual pane's
sung-over sheet lists them as "Organ solo" and "Intro"
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e3-08-verse-sheet-2.png`: `sungChoicesOf` takes the names
`ChordProSungSections.gridNamesOf` finds a grid by, the section's label for an unlabelled grid). But the same pane titles
the grid's sheet "Section 1" (`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e3-05-intro-sheet.png`) and the
suggestion over the parts "8 parts have Section 2’s chords"
(`/private/tmp/claude-501/s/645932374384/scratchpad/ux/e2-06-visual.png`), because both read the grid's own label alone
(`chart/SectionTitle.kt`):

```kotlin
fun sectionTitleOf(section: GridSection, index: Int) = section.label ?: stringResource(Res.string.backing_section_untitled, index + 1)
```

called by `LaneSection.kt` (the grid's head), `VisualSong.kt` (the suggestion's `gridTitle`, and a lyric part's "Sung
over …" note), and `workbench/SectionSheetHost.kt` (the sheet's title). One grid, two names on one screen.

## Fix

Display only; nothing written changes (the names a directive finds a grid by stay `gridNamesOf`'s).

1. **The pane knows each grid's section title.** `SongChartParts` gains `gridTitles: Map<Int, String>` (by grid
   environment), built in `songChartPartsOf` beside `titles` by a new `gridTitlesOf(song, labels)` in
   `SungPartTitles.kt`: for each `ChordProBlock.Section` of `song.blocks.withNumberedSections(labels.copy(shouldNumberSections = true))`,
   each `ChordProLine.Grid` line's environment (the first section holding it) maps to `section.header(labels)` unless
   that is `UNNAMED_SECTION_HEADER`, the same header `sungPartTitlesOf` names a lyric part by, so a grid in
   `{start_of_intro}` with no label is "Intro" in the app's language, and one in a named section is that name. Only the
   first unlabelled grid of a section takes its name (a second one there keeps "Section N", as `gridNamesOf` finds only
   the first by that name), so one name never heads two grids. A grid section that is itself the section (a
   `{start_of_grid: Intro}`) keeps its own label first; a grid in an unnamed paragraph, or in a section whose label is
   empty and whose kind has no name, gets no entry and stays "Section N".
2. **One title function.** `sectionTitleOf(section: GridSection, index: Int, gridTitles: Map<Int, String>)`:
   `section.label ?: gridTitles[section.environment] ?: stringResource(Res.string.backing_section_untitled, index + 1)`.
   Every caller passes the map: `VisualSong.kt` and the Visual pane's `SectionSheetHost` call from `VisualSongHost.kt`
   pass `parts.gridTitles`; the Backing screen's chord lane (`BackingChordLane.kt` → `LaneSection`) and its
   `BackingChordLaneHost` → `SectionSheetHost` pass `emptyMap()` (a draft's grids stand in no song section, so their
   titles are as today). `LaneSection` takes the map as a parameter beside `songParts` (it already takes
   `songParts: SongChartParts?`: read `songParts?.gridTitles.orEmpty()` there instead of a new parameter where that
   reaches every call).
3. **The sung-over sheet names its grids the same way.** `SungChoice` gains `title: String` (what its row shows) beside
   `name` (what the directive is written with, unchanged: `SungSectionBacking`'s `withSungOver(…, choice.name, …)`);
   `sungChoicesOf(lyric, lane, names, titles: Map<Int, String>)` sets `title = section.label ?: titles[section.environment] ?: name`,
   `SungSectionBacking` passing `songParts.gridTitles`, and `SungSectionContent`'s row reads `choice.title`. Today the
   sheet shows `gridNamesOf`'s file word (`intro` in lower case for an unlabelled `{start_of_intro}`), while the grid's
   head and the "Sung over …" note would say "Intro" (or the app language's word).
4. `ui/chart/CLAUDE.md`: a grid's title is its label, else the section holding it as the song names it (the first grid
   there only), else "Section N", on its head, its sheet, the suggestion, the "Sung over …" note, and the sung-over
   sheet alike.

Checked: the three hosts (the Backing screen unchanged; the editor's Visual pane named as song details; song details'
groove sheet shows no grid titles); 200 % font and Hebrew (a title is a pill's text, already wrapping or cut as any
label); a song in another language whose sections are unlabelled gets the localized kind ("Intro" → the app's word),
as song details shows it (song details numbers a kind only where the reader's setting asks; the pane always numbers,
as `sungPartTitlesOf` already does for its lyric parts). Plan 38 (earlier in this lane) changes the "Sung over" text
that carries this title and also edits `LaneSection.kt` (`hiddenNotesOf`), `SungSectionContent.kt` (the groove pill's
key), and `EditorBackingSungTest.kt`: other lines than this plan's, applied after it. Lane F's plans 12 and 37 change
which lines a section's other lines are (groove and sung-over lines), not where a grid's lines stand, so `gridTitlesOf`
reads the same sections after them.

## Tests

- `SongPartTest` (or a new `GridTitlesTest` beside it): `gridTitlesOf` names an unlabelled grid in `{start_of_intro: Intro}`
  "Intro", one in an unlabelled `{start_of_solo}` by the solo's default label, one with a label of its own by nothing
  (its label wins in `sectionTitleOf`), one in an unnamed paragraph by nothing, and of two unlabelled grids in one
  `{start_of_intro}` only the first. `sungChoicesOf` with titles: a choice's `title` is the section's name while its
  `name` stays `gridNamesOf`'s (`intro`).
- `EditorBackingSungTest` (or `EditorVisualTest`): on House of the Rising Sun's Visual pane, the suggestion row reads
  `backing_sung_suggestion` with "Organ solo" (not "Section 2"), and the first grid's head opens a sheet titled "Intro".
  Existing `SongPartTest` calls of `sungChoicesOf(lyrics[…], lane, gridNamesOf(song))` gain the titles argument
  (`emptyMap()` where they test the names alone).
