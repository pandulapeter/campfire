<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Pick which sections of a song's chart From a song… takes, in a checklist sheet after the song

**Kind:** feature  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/ChartSongPickerSheet.kt`,
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/ChartSectionPickerSheet.kt` (new),
`presentation/song-view/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/BackingWorkbench.kt` (`ChartSongPickerHost` only),
`presentation/song-view/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/workbench/LeadingChordsTest.kt` (new),
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/ChartSongs.kt`,
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingGrooves.kt` (`takeChart` only),
`presentation/music/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/backing/CLAUDE.md`,
`presentation/music/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/backing/BackingChartFromSongTest.kt`,
`presentation/feature-backing/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/CLAUDE.md`,
all 15 `presentation/resources/src/commonMain/composeResources/values*/strings.xml` (`values`, `-cs`, `-de`, `-el`, `-es`, `-fr`, `-he`, `-hu`, `-it`, `-nl`, `-pl`, `-pt`, `-ro`, `-sk`, `-uk`),
`tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/backing/BackingChartSongPickerTest.kt` (created by plan 45; created here if 45 was skipped)
**Challenged:** amended — the follow-up now holds the picked `ChartSong` itself (plain `remember`, as the list's own shown flag is) instead of a saveable file name looked up again: the picker is not restored after a recreation anyway, and a sync dropping or changing the song no longer makes the open checklist vanish or reset; the stacked close on Take is settled from `CampfireBottomSheet`'s code (both hides start in one frame, the follow-up's late dismissal is harmless and logs nothing), a one-sheet second page is rejected (`SheetHeader` has no back, no sheet pages), the "name the lane will show" claim is corrected (an unlabelled grid keeps its chart number here, the lane renumbers after the cut), the sung-over unit case is dropped (`withSectionRemoved`'s own tests pin it; a chart holds no lyric), and plan 40 or 45 skipped is covered.

**Order:** lane W, right after plan 45 (and so after plan 40), before 46. Written against the code as plan 45 leaves
`ChartSongPickerSheet.kt` (its fitting rows, its disabled other-meter rows, and its lines) and as plan 40 leaves
`sectionTitleOf` (three parameters). Only the fitting rows' click changes here; plan 45's split, rows, and lines stay.
If plan 45 was skipped, every row of today's `ChartSongList` is a fitting row, and the UI test file is created here. If
plan 40 was skipped, `sectionTitleOf` is called with its two parameters (`section, index`); the title is the same.

## Problem

The owner's request: "When selecting a chord sheet 'From a song' on the backing screen we should offer users the option
to only bring over some of the blocks - a multi-select follow-up sheet would be ideal."

Today a pick takes the song's whole chart at once (`ChartSongPickerSheet.kt`):

```kotlin
onPicked = { song ->
    isPicked[0] = true
    onPicked(song)
    sheet.close()
},
```

and `BackingGrooves.takeChart` (`presentation/music/.../ui/backing/BackingGrooves.kt`) writes it in whole:

```kotlin
fun takeChart(song: ChartSong) {
    val written = draft.update { BackingDraftText.withChart(it, song.chart) } ?: return
    println("Backing chart taken from a song")
    session.heard(written)
    session.editedGroove.value?.let { edited -> if (edited !in draft.readingOf(written).referencedGrooves) session.edit(null) }
}
```

A player who wants only a song's chorus to loop, or its verse and chorus without the intro and the solo, takes the
whole chart and then removes the other sections one at a time through each section's sheet (Remove), several sheets
and undo steps for one intention.

## What the chart holds (read before deciding anything)

`ChartSong.chart` is `Song.backingChart`, set by the scan (`SongMappers.kt`) with `ChordProChartCopy.chartOf`
(`libs/chordpro/.../grid/ChordProChartCopy.kt`): the song's `{key}`, the `{tempo}` and `{time}` in force at its first
grid, then **only its grids** holding a line, each after the `{tempo}` / `{time}` lines between it and the grid before,
each with its groove lines and `{x_campfire_hidden}` taken out; "Nothing else is copied: no lyric, no
`{x_campfire_over}`, no groove of the song's own". So:

- a chart's sections are its grids, one each (`ChordProGridSections.sectionsOf(chart)`, the same `GridEnvironmentSpan`
  walk `BackingDraftReading.sectionTimings` counts, so their indices agree);
- **no section of a chart names a groove, no lyric part is sung over a grid, and no grid is hidden**. The worries of a
  partial take in a song (a dropped section's groove line, sung-over lines naming a left-out grid, hidden grids only
  left-out parts are sung over) cannot arise in what is taken. The cut is still made with the chord lane's own Remove,
  so it keeps every promise that Remove keeps for any text (`ChordProSungSectionsTest`, `SungOverNoneTest` pin the
  sung-over part);
- the draft's existing chart, its song groove, and its blocks are handled by `withChart` as today: the cut only changes
  which chart text `withChart` is given;
- a grid's label is the grid's own (`{start_of_grid: Chorus}`); the song section around an unlabelled grid
  (`{start_of_intro: Intro}` in House of the Rising Sun) is not copied, so on the Backing screen that grid is
  "Section 1" (plan 40 keeps the Backing screen's grids named by their own label: it passes `emptyMap()`). Naming such a
  grid after its song section here would need `chartOf` to carry the names: not this plan.
- only songs whose every grid is in the groove's meter can be picked (`ChartSong.fits`; plan 45 lists the others
  disabled and leaves mixed-meter songs out), so every section offered plays in one meter and any subset does too.

## Fix

### 1. The cut: `chartWithSectionsOf` (`ChartSongs.kt`, pure, reusing the lane's Remove)

```kotlin
/**
 * [chart] with only the [sections] (grid environments, as [ChordProGridSections.sectionsOf] lists them) it holds, in its
 * order: every other one taken out with the chord lane's own Remove ([ChordProGridSections.withSectionRemoved]), from the
 * last back, so that the environments still to go keep their numbers. Each kept section plays in the tempo and meter it
 * did (a section left opening the chart brings its own into the header). [sections] naming them all gives [chart] as it
 * is; one naming none keeps the first, as Remove never takes the last grid (the picker never passes none).
 */
fun chartWithSectionsOf(chart: String, sections: Set<Int>): String =
    ChordProGridSections.sectionsOf(chart).indices.reversed().filter { it !in sections }
        .fold(chart) { text, environment -> ChordProGridSections.withSectionRemoved(text, environment) }
```

Checked against `withSectionRemoved` (`libs/chordpro/.../grid/ChordProGridSections.kt`) and
`ChordProSectionTimings.withTimingsKept`: removing from the last back means an index still to go never shifts; each
call keeps every remaining section's timing against the text before it, so a chain of removals keeps the original
timings (Chorus after a removed Verse that carried `{tempo: 120}` gets a `{tempo: 120}` line of its own); removing the
opening grid makes the next one opening, and `withOpeningLinesInHeader` moves its own `{tempo}` / `{time}` into the
header, since `ChordProHeaderLayout.bodyStartIndex` reads a timing line after the header's blank line as header. Two
sections of one label are two indices: labels are never looked up. Keeping every section folds over nothing and gives
the exact text `takeChart` takes today. Order is the song's: sections are only taken out, never moved.

`ChartSong` gains `val sectionCount: Int` (after `chart`), set in `chartSongsOf` from the reading it already makes:
`sectionCount = reading.sectionTimings.size`, so whether a pick needs the checklist is known without parsing on the main
thread. Its KDoc names it ("how many sections (grids) the chart holds"). `ChartSong` is constructed only in
`chartSongsOf` (and plan 45's code reads it, never constructs it).

### 2. The take: `BackingGrooves.takeChart(song, sections)`

```kotlin
/**
 * From a song…'s pick: the [sections] of [song]'s chart ([chartWithSectionsOf], all of them where it has one) in place of
 * the draft's, as a copy ([BackingDraftText.withChart]), one undo step, heard from the next beat. A section's groove
 * edited that the chart took away leaves the song's edited.
 */
fun takeChart(song: ChartSong, sections: Set<Int>) {
    val chart = chartWithSectionsOf(song.chart, sections)
    val written = draft.update { BackingDraftText.withChart(it, chart) } ?: return
    println("Backing chart taken from a song: ${sections.size} of ${song.sectionCount} sections")
    …the two lines after it unchanged
}
```

Everything else is today's `withChart`, unchanged: the cut chart's key (else the one inferred, `withKeyNamed`), its
header tempo and meter (those of its first kept section, step 1), its grids as written, under the draft's song groove and
its blocks; a groove only the draft's replaced sections played goes (`withoutGroovesLeft`); one `draft.update`, so one
undo step; `session.heard` plays it from the next beat. Nothing is confirmed (as today). The cut runs on the main thread
in the click, as `withChart` does today: a chart of grids alone, thirty sections at most in practice, a few parses each.

### 3. The flow in `ChartSongPickerSheet`

- A fitting row's click (plan 45's enabled rows; its disabled rows take no click):
  - `song.sectionCount < 2`: as today, `isPicked[0] = true`, `onPicked(song, setOf(0))`, `sheet.close()`.
  - otherwise the follow-up opens over the list: `checking = song`, where
    `var checking by remember { mutableStateOf<ChartSong?>(null) }` sits in the list sheet's content. A plain
    `remember`, holding the song picked itself: the list sheet is shown by a plain `remember` flag in
    `BackingWorkbench` (`isChartSongPickerShown`), so nothing of it comes back after a recreation, and holding the
    object means the checklist shows, and Take takes, the chart as it was picked even if a sync changes or removes the
    song meanwhile (the list's rows under it follow the library as they do today). The keyboard the list's search
    raised goes down as it opens (`LocalSoftwareKeyboardController.current?.hide()` and
    `LocalFocusManager.current.clearFocus()`, read in the list sheet's content, in the click): the follow-up is a window
    of its own on Android, so focus moving into it would not end the field's input session, and with the keyboard up
    the follow-up would open padded above it. The query stays in the field.
- The follow-up is composed **inside the list sheet's content** (after `ChartSongList`), as `SectionNames` composes
  `SectionPickerSheet` inside the section sheet's (`ui/chart/SectionNames.kt`) and the setlist pickers compose their
  naming sheet: local state of the sheet under it, not a stack entry (`ui/dialogs/CLAUDE.md`: "Nested setlist naming
  and calendar sheets are local state of the sheet under them"). Composed inside the content, its back handler is
  registered after the list sheet's (`CampfireBottomSheet`'s `keyboardBackHandler` is kept registered for exactly that),
  so back, Escape, and the browser's Back reach it first. The list stays composed underneath, so its query, its scroll,
  and its rows are as they were when the follow-up goes.
- **Why a sheet over the sheet, not a second page of one sheet**: `SheetHeader` has no back button (its start is always
  the close button) and no sheet in the app swaps its whole content for a second step; every two-step pick
  (`SectionNames` → `SectionPickerSheet`, Choose setlists → New setlist, the setlist form → its calendar) stacks the
  second sheet as local state. A page swap would also need its own back handling, title, and actions switching.
- **Going back**: the follow-up's back, Escape, close button, swipe, and scrim all end in its `onDismiss`
  (`CampfireBottomSheet` gives one callback for all of them), which sets `checking = null`: the list is uncovered with
  its search kept. The list's own close (or back once more) then closes the list, its "closed without a pick"
  breadcrumb as today. Changed from the request's design ("dismissing closes both"): the sheet cannot tell a back from
  a dismissal, and every nested sheet in the app returns to the one under it on either; a stray scrim tap losing the
  search would be worse than one more close.
- **Take closes both in one frame**: the follow-up's `onTaken(checked)` runs the list's handler (`isPicked[0] = true`,
  `onPicked(song, checked)`, `sheet.close()`), then the follow-up's own `close()`: both are `CampfireBottomSheet`'s
  final close (`requestClose(true)`), each launching its `sheetState.hide()` in the same frame, gestures off, so both
  slide away together (no second slide after the first). Settled from `CampfireBottomSheet.kt`: whichever hide ends
  first is fine. If the list's ends first, its `onDismiss` removes it, and the follow-up composed in it, from
  composition; the follow-up's cancelled hide still calls its `onDismiss` (the final close's `launch` on the cancelled
  scope completes at once and its `invokeOnCompletion` runs), so that `onDismiss` must do nothing but set
  `checking = null` (harmless on a left composition) and, when nothing was taken, log. A second press is refused by
  `BottomSheetConfirmButton` once the sheet is closing (`LocalIsSheetClosing`), Ctrl / Cmd + S too.
- `onPicked` becomes `(ChartSong, Set<Int>) -> Unit`; `ChartSongPickerHost` (`BackingWorkbench.kt`) passes
  `grooves::takeChart` and now also the reader's notation for the chord names: `val notation =
  (preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default).notation.toChordNotation()`, as
  `BackingChordLaneHost` reads it, the host taking `userPreferences: StateFlow<UserPreferences?>` from
  `BackingWorkbench` (which has it) and collecting it. The KDoc of `ChartSongPickerSheet` says a chart of several
  sections opens `ChartSectionPickerSheet` first.

### 4. The follow-up: `ChartSectionPickerSheet` (new file, `internal`, in `ui/workbench`)

```kotlin
@Composable
internal fun ChartSectionPickerSheet(
    song: ChartSong,
    notation: ChordNotation,
    onTaken: (sections: Set<Int>) -> Unit,
    onDismiss: () -> Unit,
)
```

- `CampfireBottomSheet(title = stringResource(Res.string.backing_chart_from_song_title), subtitle = <the song's label>,
  actions = { close -> BottomSheetConfirmButton(enabled = leftOut.size < sections.size, onClick = { taken[0] = true;
  onTaken(checked); close() }) { Text(stringResource(Res.string.backing_chart_take)) } }, onDismiss = …)`,
  `CountAsOverlay()` first in its content (the overlay count is a counter, so two sheets counted is fine; Escape and the
  browser's back close this sheet, never the list or the screen). Title: the entry that opened it, as the list's ("Chart
  from a song", `ui/dialogs/CLAUDE.md`: a sheet is titled with the label of the entry that opened it, and one about one
  song names it in the subtitle); the subtitle is `song.title`, or
  `textResource(Res.string.songs_artist_and_title, song.artist, song.title)` where the artist is not blank, as
  `songLabel` (`ui/dialogs/SongLabel.kt`) words a `Song` (it takes a `Song`, so the two lines are repeated, not called).
- **The finishing action is in the header**, not a button pinned under the list (changed from the request's design):
  `presentation/CLAUDE.md`'s pinned budget puts finishing actions in the header, as Chart from chords' Create
  (`ChartFromChordsSheet`), Manage languages' and the section picker's Done do; Ctrl / Cmd + S presses it
  (`BottomSheetConfirmButton`'s default `isSaveShortcut`, which is refused while it is disabled or the sheet is
  closing). Disabled with every box unchecked. Its text is a plain "Take", not "Take N sections": the header holds the
  close button, the title, and the button on one row at 360 dp, and a counted label would push the title to an ellipsis
  in most languages; the boxes show what is checked. No existing key says it: `done` finishes a choice without writing
  anything, `create` makes something new, `import_preview_import` writes into the library; this replaces the draft's
  chart, as the list's row tap does today.
- **No select all / none**: no checklist sheet in the app has one (Manage languages, Manage tags, Choose setlists, the
  setlist song picker, Chart from chords' switches); `select_all` / `deselect_all` are the songs screen's selection menu
  and the import review's section header, neither a sheet. With every box checked on opening, "none" is one tap per row.
- **Rows**: `val sections = remember(song.chart) { ChordProGridSections.sectionsOf(song.chart) }` (one parse of a chart
  of grids alone, once per song opened). A `LazyColumn` of `CheckboxListItem` (`ui/components/checklist`, the Manage
  languages sheet's row: `Role.Checkbox` and the toggleable state on the row, the box itself without semantics
  (`onClick = null`), so a screen reader reads the row once, title then description;
  `horizontalInset = DIALOG_CHECKLIST_ROW_INSET` as there and as the list's rows), keyed by `section.environment`, in
  the chart's order:
  - `title = sectionTitleOf(section, index, emptyMap())` (`ui/chart/SectionTitle.kt`, the one title function, as plan
    40 leaves it, with the Backing chord lane's empty map; `sectionTitleOf(section, index)` if plan 40 was skipped): the
    label, else "Section N" by the grid's place in the song's chart. That is the name the chord lane gives a labelled
    section once taken; an unlabelled one is renumbered by the lane among the kept sections (the checklist keeps the
    chart's numbers, which do not move as boxes are ticked). Two sections of one label are two rows of that label; the
    description tells them apart.
  - `description`: `listOfNotNull(bars, passes, chords).joinIsolated(" · ")`, where `bars` is
    `pluralTextResource(Res.plurals.backing_pattern_bars, section.bars.size, section.bars.size.toString())` ("4 bars",
    the written bars, as the lane draws them), `passes` is `stringResource(Res.string.backing_section_passes, it)`
    ("×2", the lane head's) where `section.passes` is above 1, and `chords` is `leadingChordsOf(section)` drawn with
    `laneChordNameOf(name, notation)` (`ui/chart/ChordLaneLabels.kt`), joined by spaces, followed by `…` where it is cut,
    the run put in `isolatedLeftToRight()` so a Hebrew interface reads `G C D G`, not reversed. No new string.
  - `isChecked = section.environment !in leftOut`, `onCheckedChange` toggling it.
  - `leftOut` is `remember { mutableStateOf(emptySet<Int>()) }`: every box checked on opening; the song held is the one
    picked (step 3), so the sections cannot change under it.
  - Modifier as the language sheet's list: `Modifier.weight(1f, fill = false).fillMaxWidth().bounceScrollableContent(listState)
    .padding(top = 8.dp).fadingTopEdge(listState, sheetContainerColor())`, `contentPadding = contentPadding` (the sheet's
    bottom inset + 16 dp), so the rows scroll under the navigation bar, edge to edge, and fade at the top only: the list
    ends at the window's bottom (the "no bottom fade at the window's bottom" ruling). No `listItemAnimation`: the rows
    are there from the first frame and never come or go, so nothing animates but the boxes' own tick.
- `leadingChordsOf(section: GridSection): LeadingChords` (`internal`, in the same file, pure): the chord names of
  `section.bars`' cells in order (`bars.flatMap { it.cells }.flatten()`: `GridLaneBar.cells` is empty for an empty bar,
  a `%`, and a `%%`, and a `.` cell holds none, so they add none), a name equal to the one before it dropped, the first
  `LEADING_CHORDS` (4); `LeadingChords(names: List<String>, isCut: Boolean)`, `isCut` where more names follow. Written
  names; the notation is applied in the row.
- **Pinned height** (360 × 640 dp): only the header (one title line, the subtitle, the close and Take buttons) is pinned;
  no field, so no keyboard while it is up (step 3 hides the list's). Thirty sections are thirty lazy rows scrolling
  under it. A short window gets `CampfireBottomSheet`'s short-window column as every sheet does. 200 % font: rows grow
  taller and scroll.
- **Breadcrumbs** (`println`, kinds and counts only): `takeChart`'s `Backing chart taken from a song: <n> of <m>
  sections` (step 2, a single-section pick logging `1 of 1`), and in this sheet's `onDismiss` when nothing was taken
  (`val taken = remember { booleanArrayOf(false) }`, the list's holder pattern), `Backing chart sections closed
  without taking`. The list's "closed without a pick" stays as it is (`isPicked` set before either close).
- Read only mode: unchanged, as today (From a song… edits the draft, kept on the device, never the library; plan 50
  leaves it).
- Size: the new file stays near 130 lines, `ChartSectionPickerSheet` under 120 lines (split the row into a private
  `ChartSectionRow` if it nears it); `ChartSongPickerSheet.kt` grows by about 25 lines over plan 45's; `ChartSongs.kt`
  by about 15; `BackingWorkbench.kt` (298 lines) by about 5; `BackingGrooves.kt` (240, plus lane S's and plans 36 and
  50's) by 1. All far below 500.

### 5. Strings

One key, in the From a song… group of each of the 15 `strings.xml`, after `backing_chart_songs_none_for_meter` (and plan
45's keys there), translated in every locale in the same commit:

- `backing_chart_take`: "Take" (the header button taking the checked sections of a song's chart into the Backing
  screen's draft: a verb, "take over / use", not "photograph"; the comment says so for translators).

It names no groove, so the other locales' "style" wording for a groove does not reach it. The rows reuse
`backing_pattern_bars`, `backing_section_passes`, `backing_section_untitled` (through `sectionTitleOf`),
`backing_chart_from_song_title`, and `songs_artist_and_title`. No hint names an input device; none is added.

### 6. Docs

- `ui/screens/backing/CLAUDE.md`, From a song…: replace "A pick replaces the draft's chart with the song's as a copy"
  with "A pick of a song of one section, or Take after a checklist of its sections (`ChartSectionPickerSheet`, stacked
  over the list as its local state, all checked, each named as the lane names it with its bars and first chords; back
  returns to the list with its search; Take closes both) replaces the draft's chart with those sections as a copy
  (`chartWithSectionsOf`, the lane's Remove)", and add "the checklist closed without taking" to its breadcrumbs. Keep
  the paragraph's length about even (the file is past its budget: cut narration, not a rule).
- `ui/backing/CLAUDE.md`, "A song's chart taken": add `chartWithSectionsOf` (the sections kept, every other taken out by
  `withSectionRemoved`, the timing of each kept one as it was) to the parenthesis and the first clause.

### Checked

The Backing screen only (From a song… is never on a song's own pane: `onChartFromSong` is null where `isSong`); Visual
and Text both open the same sheet. Song details' groove sheet and the editor's Visual pane are untouched. Hebrew (titles
in `nameStyle` through `CheckboxListItem`, the chord run isolated left to right). Android (each sheet a window; the
follow-up's back handler is registered after the list's), desktop (Escape is a back to the top sheet; Ctrl / Cmd + S
reaches the follow-up's focus target, `rememberSheetFocusTarget`, which takes focus a frame in), web (the browser's Back
is held by `CountAsOverlay` and reaches the top sheet). `LocalScreenPlayback` (the predictive back's stop preview) is the
screen's, never reached while a sheet holds back. Playing on while the sheets are up is unchanged; a take is heard from
the next beat. Plans 44 (the From a song… heading's width) and 45 (the list's rows and lines) touch the same entry: 44
edits `BackingPart`'s heading, not these files; 45's code is kept and only its fitting rows' click is changed here. No
other plan names `ChartSongs.kt`, `ChartSongPickerSheet.kt`, or `takeChart`; lane S's plans and plans 36 and 50 edit
`BackingGrooves.kt` away from `takeChart`, and land before this one.

## Tests

- `BackingChartFromSongTest` (`presentation/music/src/commonTest/.../ui/backing`), on a chart of three grids written as
  `chartOf` writes one (`{key: D}`, `{tempo: 90}`, `{time: 4/4}`, a blank line, `{start_of_grid: Intro}`, then a blank
  line, `{tempo: 120}`, `{start_of_grid: Verse}`, then a blank line and `{start_of_grid: Chorus}`, each two bars of
  different chords):
  - `chartWithSectionsOf` with all three gives the chart unchanged (`assertEquals` on the text);
  - with Intro and Chorus gives sections labelled `Intro`, `Chorus` (`ChordProGridSections.sectionsOf`), each with its
    bars as written, Intro at 90 BPM and Chorus still at 120 (`BackingDraftReading(result).tempoOf(0)` and `tempoOf(1)`:
    Chorus played at Verse's `{tempo: 120}`, which a line written before it now keeps);
  - with Verse alone gives one section, `Verse`, and `BackingDraftReading(result).tempo` is 120 (its own line brought
    into the header);
  - on two grids both labelled `Chorus` with different bars, keeping the second gives one `Chorus` with the second's
    bars;
  - `withChart(draft, chartWithSectionsOf(chart, setOf(0, 2)))` keeps the draft's song groove (as the existing take test
    checks) with two sections.
  - The existing `chartSongsOf` test checks `sectionCount` (1 for Beta and Alpha; add a song of two grids: 2).
  The case of a lyric sung over a removed grid is not repeated: a chart holds no lyric, and `withSectionRemoved`'s own
  tests (`ChordProSungSectionsTest`, `SungOverNoneTest`) pin it.
- `LeadingChordsTest` (`presentation/song-view/src/commonTest/.../ui/workbench`, beside `ChartFromChordsChoiceTest`),
  on sections read with `ChordProGridSections.sectionsOf`: `| G . . . | G . . . | C . . . |` gives `G C`, not cut;
  `| G | C | D | Em | Am |` gives `G C D Em`, cut; an empty bar and a `%` bar add nothing.
- UI, `BackingChartSongPickerTest` (plan 45's file; if plan 45 was skipped, create it in
  `tools/screenshots/src/test/.../ui/screens/backing`, beside `BackingSectionsTest`, with these cases alone): with
  `runAppTest`'s `libraryFiles` holding `songs/three-parts.cho` (a 4/4 song of grids `Intro`, `Verse`, `Chorus`) and
  `songs/one-part.cho` (one 4/4 grid), on the Backing screen (its default groove in 4/4), strings read from the
  resources:
  - From a song…, search for a word of the three-part song's title, pick it: a sheet titled
    `backing_chart_from_song_title` with the song in its subtitle lists three checked rows; uncheck `Verse`, press
    `backing_chart_take`: both sheets are gone and the stored draft (`storedBackingDraft()`, waited for with
    `waitUntil`) holds two sections, `Intro` and `Chorus`, in that order;
  - pick it again, `pressBack()`: the list is back with the search field still holding the word and the song's row
    shown; nothing was taken (the draft as before);
  - pick the one-part song: no checklist opens and the draft holds its one section.
