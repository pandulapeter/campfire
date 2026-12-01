<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Measure the song's scale chips as text from the scales its page hands up, and hold the dock's staged change while a switch waits for them, so the dock never glides to one layout and snaps to another

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** all
**Files:**
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockScaleChipsWidth.kt` (new)
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockScaleChips.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/SongDockState.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockStage.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockChipRow.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/SongDock.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockPages.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockControlsRoom.kt` (KDoc only)
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/songText/SongDockFacts.kt` (KDoc only)
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/controls/SelectableChip.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/CLAUDE.md`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/state/songText/CLAUDE.md`
- `presentation/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockScaleChipsWidthTest.kt` (new)
- `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockScaleChipsWidthUiTest.kt` (new)

**Challenged:** amended — the approach is kept: the smaller alternative (only the arrival rule, `naturalWidth` kept, the switch holding the leave stage) cannot hold, because the held parts have no chip row to measure (a deadlock), and without the hold the width's arrival after a switch is either a snap mid-glide (today) or a second staged change in which the card and the tempo chip fade out, in, out, and in again. Changed: the hold is stated as what it is (the page's own staged frame waiting for its model, `rememberStagedSongFrame`, mirrored, released by data, not a wait gate over a first frame) with its limits; `isWaitingForScales` names every switch that brings the scale row, not only Scale suggestions; the stale-width UI test asserts the dock's layout relative to itself, not absolute positions, which the screen's own push transition moves on those frames; and the remaining one-frame relayout on a song's first open in a session is stated plainly, with why its scales cannot be had from its text cheaply.

**Runs after plan 01** (`01-keep-play-and-stop-in-the-dock-of-a-song-without-diagrams-on-a-narrow-window.md`) in the same lane: it assumes `rememberSongDock` already computes `panelFits` and passes `metronomePanelFitsBesideCard` to `dockLayoutOf`; leave those lines as plan 01 wrote them.

**Where the brief's premise needs correcting.** Both defects are as described. But the recommended fix as briefed ("the width is known in the composition that first knows the song's scales") does not by itself fix (a): the scale groups exist only in the page's `SongLyricsModel` (`prepareSongLyrics`'s `scaleGroups`, built with `suggestsScales`), which the page hands up through `SideEffect { onDockContent(dockContent) }` (`SongDetailsPage.kt`), a frame after the dock composed; and after the Scale suggestions switch, only once the page's staged frame (`rememberStagedSongFrame`, which holds the old frame until `isModelBuilt`) swaps in a model built with them, possibly off the main thread, so several frames after `switchedRows` changed. No measurement can know the chips' width in the composition that flips the switch. The fix is therefore both halves the brief lists: measure as text (which removes drawing the chips to measure them, and with it the frame of unseen chips), **and** hold the dock's staged change while a switch waits for the page's scales. Measured as text, the width no longer needs the chips laid out, which is what lets the stage keep its old layout while it waits (with `naturalWidth` the hold would deadlock: no chip row drawn, no width). And `SongDockFacts.scalesWidth` does not become dead: it stays as the first frame's guess for a song opened again (see Fix), corrected as data arriving.

## Problem

`rememberSongRows` (`SongDockState.kt`) learns the chips' width from the page's layout and keeps it per file name:

```kotlin
if (songKey != null && (content != null || scalesWidth != null)) {
    val stored = facts[songKey] ?: SongDockFacts()
    val updated = SongDockFacts(
        hasChords = content?.hasChordCells ?: stored.hasChords,
        hasScales = content?.hasScaleSuggestions ?: stored.hasScales,
        scalesWidth = scalesWidth ?: stored.scalesWidth,
    )
    if (updated != stored) facts[songKey] = updated
}
…
val isScalesWidthArriving = known.facts?.scalesWidth == null && songFacts?.scalesWidth != null
val isDataArriving = (rows != known.rows || isScalesWidthArriving) &&
    songKey == known.songKey && switchedRows == known.switchedRows
```

where `scalesWidth` is `pages.scalesWidths[songKey]`, written by `DockChipRow`'s

```kotlin
contentModifier = if (contentPart == DockPart.CHIP_ROW_SCALES && content?.model?.scaleGroups?.isNotEmpty() == true) {
    Modifier
        .graphicsLayer { this.alpha = if (areScalesMeasured) contentAlpha else 0f }
        .naturalWidth(onScalesWidth)
} else { … }
```

(`naturalWidth` measures the chips from no minimum width and calls `DockPages.recordScalesWidth` during layout; the dock reads it the next frame). `rememberSongDock` passes the result to `scalesFitBesideControls(controlWidths, rowWidth, songRows.scalesWidth)`, which takes a null width to fit, and hides the chips meanwhile (`isScalesWidthPending = isScalesWidthDeciding && songRows.scalesWidth == null`, `SongDock.kt`'s `areScalesMeasured = page != targetPage || !dock.isScalesWidthPending`).

**(a) A switch turned on over a song whose width is not known yet** (360 dp phone, metronome on, diagrams off, a song never seen with scales this session): the switch frame adds the scale row with a null width, so `scalesFit` is true and the stage (`rememberDockStage`) glides to `DockControlsPlace.ROW`, the chips at alpha 0. The page's scales arrive frames later, the width a frame after that; by then `switchedRows == known.switchedRows`, so the width's arrival is `isDataArriving` and everything snaps to `OWN_ROW` mid-glide: the dock grows a row at once and the chips pop in. On the first open of such a song in a session the same chain lays frame 1 out against one row (no width), frame 2 still against it (content arrived, chips drawn unseen), and frame 3 against two.

**(b) The stored width goes stale.** `scalesWidth ?: stored.scalesWidth` keeps a song's width for the session; a language, interface text size, notation, song text, or transposition change made while the song is not open changes the real width. Opened again, frame 1 is laid out with the stale width; the page's measured width then differs while `known.facts?.scalesWidth` is not null, so it is not "arriving" but the reader's change, and the dock runs a full staged animation (leave, glide, arrive) on opening wherever the two widths fall on either side of the fit threshold.

## Fix

### Options

1. **Keep measuring by drawing, fix only the arriving rule** (key "arriving" on `pages.scalesWidths[key]` going from null to a value instead of stored facts, and hold the stage's arrival while a switch's width is pending): fixes (b), but (a) cannot be held cleanly: the width needs the chips laid out, so the stage must already be on a layout with a chip row (the wrong one, `ROW`, glided to) before it can learn where they belong; holding only the arrival still glides the height and the controls to the wrong layout first. It also keeps the unseen-chips frame and its plumbing.
2. **Recommended: measure the chips as text in composition** (`dockScaleChipsWidth`, the way `dockLineCardWidth` and `dockTempoChipWidth` measure the controls) from the `DockContent` the page hands up, **plus hold the stage while the scale row waits for the page's scales**, **plus the arriving rule keyed on the screen's first measured width per song**. The width is known in the composition the page's scales arrive in, never needs the chips drawn, so the stage can keep the old layout while it waits and then stage straight to the right one; the stale-guess case snaps as data arriving; and `naturalWidth`, `DockPages.scalesWidths` / `recordScalesWidth`, `areScalesMeasured`, and `isScalesWidthPending` go.
3. Compute the scale groups in the dock from `songText` at a glance, as `hasSongChords` is: rejected, `songScaleGroupsOf` is a walk over every chord with the song's transposition, capo, notation, and labels, which `prepareSongLyrics` deliberately keeps off the main thread.

### `DockScaleChipsWidth.kt` (new, in the dock package)

What `DockScaleChips` lays out in one line, in its scrolling `Row` (`DockScrollingRow`'s middle, `Arrangement.spacedBy(DOCK_ITEM_GAP)`; `naturalWidth` sat after its padding, so the width excludes the row's padding, as `roomBetween` expects), is, for each of `RenderSection.Scales(groups).rows` (a `ScaleChipBlock`; the order `dockScaleRowOrder` gives does not change the sum):

- a **title**, where there is one: `row.exception.title()` for a chord worth a scale of its own, else, with several groups, `groups[row.groupIndex].title(other)` unless it is the home group; `MaterialTheme.typography.titleSmall`;
- then either the **unheld note** (`stringResource(Res.string.song_details_scales_unheld)`, `bodyMedium`) where `row.scalesOf(groups)` is empty, or one **chip** per scale: `ScaleChip` → `SelectableChip`, a `Row` padded `CHIP_PADDING` (16 dp) each side around `Text(scaleTitle(scale, row.rootNameOf(groups), suggestions.notation), style = labelLarge)`; no icon, no minimum width (`defaultMinSize(minHeight = …)` only);
- `DOCK_ITEM_GAP` between every two items (titles, notes, and chips are siblings in the one `Row`).

Write:

```kotlin
/**
 * How wide the song's scale chips are in one line ([DockScaleChips], gaps included, the row's padding not), measured as
 * text from the scales its page handed up in [content], before anything is laid out: null where it has none to show
 * (the scale suggestions off, no group). The dock weighs it against the room between its controls
 * (`scalesFitBesideControls`).
 */
@Composable
internal fun dockScaleChipsWidth(content: DockContent?): Dp? { … }
```

Build the items' strings in composition (titles and `scaleTitle` are composable string lookups; build the list inside the inline `flatMap`/`forEach`, which may call composables), then `remember(items, styles, measurer, density)` the sum: each text measured with `rememberTextMeasurer().measure(text, style, softWrap = false)` → `size.width` px (the same ceiling a `Text` lays out), a chip adding `SELECTABLE_CHIP_PADDING.roundToPx() * 2`, a gap `DOCK_ITEM_GAP.roundToPx()`, summed in pixels by the pure

```kotlin
/** The one-line width, in pixels, of items [widths] wide each, [gap] apart. */
internal fun dockScaleRowWidthPx(widths: List<Int>, gap: Int) = if (widths.isEmpty()) 0 else widths.sum() + gap * (widths.size - 1)
```

then `toDp()`. Rounding each part as layout does keeps it within a pixel of the laid-out row.

To keep the two from drifting: extract the title rule now inline in `DockScaleChips` into one composable both call, `dockScaleRowTitle(row: ScaleChipBlock, groups: List<SongScaleGroup>, other: String): String?` (the `when` on `row.exception` / `isGrouped` / `isHome`), in `DockScaleChips.kt` (101 lines). In `SelectableChip.kt` make `CHIP_PADDING` `internal val SELECTABLE_CHIP_PADDING` (KDoc unchanged) so the measurement reads the chip's own constant.

Put the two small decisions here too, pure and tested:

```kotlin
/**
 * Whether the dock's scale row waits for the song's page to hand up its scales: the row is on ([hasScaleRow]) but the
 * page's content, there already ([hasContent]), was drawn without scale suggestions ([hasPageScales] false), which is a
 * switch that brings them (Scale suggestions, the Chords, or the Scales feature) just turned on and the page still
 * showing its frame from before, its model not yet built with them (`rememberStagedSongFrame`). Never on a screen's
 * first frame (no content), which has nothing to hold.
 */
internal fun isWaitingForScales(hasScaleRow: Boolean, hasContent: Boolean, hasPageScales: Boolean) = hasScaleRow && hasContent && !hasPageScales

/**
 * Whether the scale chips' width ([isMeasured]: measured from the page's scales this composition) is data arriving: the
 * first one this screen measured for the song ([wasMeasuredForSong] false) while the song stayed the same ([isSameSong]),
 * correcting the guess the song left last time or none, unless the dock was waiting for those scales after a switch
 * ([wasWaitingForScales]), whose change is the reader's and is staged.
 */
internal fun isScalesWidthArriving(isMeasured: Boolean, isSameSong: Boolean, wasMeasuredForSong: Boolean, wasWaitingForScales: Boolean) =
    isMeasured && isSameSong && !wasMeasuredForSong && !wasWaitingForScales
```

### `SongDockState.kt`

`rememberSongDock`: `val content = pages.contents[targetPage]`, and

```kotlin
val songRows = rememberSongRows(switchedRows, content, dockScaleChipsWidth(content), songKey, songText, dockFacts)
```

`scalesFit` keeps `scalesFitBesideControls(controlWidths, rowWidth, songRows.scalesWidth)`. Keep `isScalesWidthDeciding` (now the hold's condition) and pass

```kotlin
val staged = rememberDockStage(
    rows = rowsUnder,
    layout = layout,
    snaps = songRows.isDataArriving,
    // Only where the chips' width can move the controls: elsewhere the row's place does not wait on it.
    holds = isScalesWidthDeciding && songRows.isWaitingForScales,
)
```

Remove the `isScalesWidthPending` constructor parameter and property of `SongDockState` and its KDoc sentence ("until the width of the song's scale chips is known … drawn unseen, as they may yet move to a row of their own"). `DockPages(songKeyOf)` becomes `DockPages()` and `pages.songKeyOf = songKeyOf` goes (its only reader was `recordScalesWidth`); `songKeyOf` stays a parameter of `rememberSongDock` for `songKey`.

`rememberSongRows` (`scalesWidth` is now the page's, measured this composition):

```kotlin
if (songKey != null && content != null) {
    val stored = facts[songKey] ?: SongDockFacts()
    val updated = SongDockFacts(
        hasChords = content.hasChordCells ?: stored.hasChords,
        hasScales = content.hasScaleSuggestions ?: stored.hasScales,
        // The page's own width replaces the guess, so the song opened again starts from what it last was.
        scalesWidth = scalesWidth ?: stored.scalesWidth,
    )
    if (updated != stored) facts[songKey] = updated
}
val songFacts = songKey?.let { facts[it] } ?: known.facts
val rows = remember(…) { … }  // unchanged
val isWaitingForScales = isWaitingForScales(rows.hasScaleRow, hasContent = content != null, hasPageScales = content?.scaleSuggestions != null)
val isScalesWidthArriving = isScalesWidthArriving(
    isMeasured = scalesWidth != null,
    isSameSong = songKey == known.songKey,
    wasMeasuredForSong = songKey != null && songKey == known.measuredSongKey,
    wasWaitingForScales = known.wasWaitingForScales,
)
val isDataArriving = (rows != known.rows || isScalesWidthArriving) && songKey == known.songKey && switchedRows == known.switchedRows
known.facts = songFacts
known.rows = rows
known.songKey = songKey
known.switchedRows = switchedRows
if (scalesWidth != null) known.measuredSongKey = songKey
known.wasWaitingForScales = isWaitingForScales
return SongRows(rows = rows, scalesWidth = scalesWidth ?: songFacts?.scalesWidth, isWaitingForScales = isWaitingForScales, isDataArriving = isDataArriving)
```

`SongRows` gains `isWaitingForScales`; `KnownSongRows` gains `var measuredSongKey: String? = null` and `var wasWaitingForScales = false`. Rewrite the KDoc's last two sentences: the width is measured from the page's scales (`dockScaleChipsWidth`), the stored one being only the first frame's guess for a song opened again; the page's first width on a screen is data arriving, a later change of it (a transposition, a language, a text size) the reader's; and `isWaitingForScales` while the switch's scales are not on the page yet.

### `DockStage.kt`

`rememberDockStage` gains `holds: Boolean = false`: while it holds, it is asked for what it last drew rather than the new rows and layout, so no change starts:

```kotlin
internal fun rememberDockStage(rows: DockRows, layout: DockLayout?, snaps: Boolean, holds: Boolean = false): DockStaged {
    val stage = remember { DockStage(rows, layout, dockPartsOf(rows, layout)) }
    // Held while the song's scale chips are on their way, so that a switch's change stages once, straight to where the
    // chips go, rather than gliding to a guess.
    val askedRows = if (holds) stage.heldRows else rows
    val askedLayout = if (holds) stage.heldLayout else layout
    val parts = dockPartsOf(askedRows, askedLayout)
    … // the rest as now, with askedRows / askedLayout where it reads rows / layout (heldRows, heldLayout, targetLayout,
      // and the returned DockStaged)
}
```

Add to its KDoc: "and while [holds] (the song's scale chips on their way after a switch) nothing changes until they are there, as the song's page itself keeps its frame until its model is built (`rememberStagedSongFrame`)".

**Why this is not a wait gate.** The owner's rule forbids holding a first frame back to hide data arriving; this holds a change the reader made (a switch) until the data it needs exists, which is what the page beside it already does: `rememberStagedSongFrame` fades out what leaves and then waits on `snapshotFlow { latestIsModelBuilt }.first { it }` before it draws the new frame. The dock's hold ends in the composition after the page's frame swaps (its `SideEffect` hands the new `DockContent` up), so the dock's leave, glide, and arrive run as the page's lines glide into the new model. It is never released by time. Its limits: a page that never hands up a frame with the scales (its song failed to load, or the content kept in `DockPages.contents` for a page the pager disposed while the switch was off, until that page is composed again) keeps the dock's last layout, which is a whole, valid one, never a half-staged one. The hold is released by data, never by time: the page's `scaleSuggestions` and the dock's `hasScaleRow` both come from `SongSections.of(userPreferences).areScaleSuggestionsShown`, and the page always hands up its content once its model is built (before its empty-song and loading returns), so a held stage cannot outlast the page's model build. The height follows `staged.layout`, so it holds too.

### Dead code to remove

- `DockChipRow.kt`: the `naturalWidth` modifier, the `areScalesMeasured` and `onScalesWidth` parameters, the `contentModifier` branch (it becomes `Modifier.graphicsLayer { this.alpha = contentAlpha }` for every content part), and the KDoc's second paragraph ("Its scale chips alone say how wide they are …"). Keep `snaps`, which the row's glide still uses.
- `SongDock.kt`: `areScalesMeasured` and `onScalesWidth` in `DockRowsBox`'s call and `DockRowsOf`'s parameters, with the comment "The page turned away from keeps its chips: only the song's own page waits for their width."
- `DockPages.kt`: `scalesWidths`, `recordScalesWidth`, the `songKeyOf` property, and the KDoc's "and how wide each song's scale chips are … another's".
- `DockControlsRoom.kt`: `scalesFitBesideControls`' KDoc "(null before its page has drawn them, when they are taken to fit)" → "(null for a song never seen with its scales, before its page hands them up, when they are taken to fit)".
- `SongDockFacts.kt`: KDoc "how wide its scale chips are in one line ([scalesWidth])" → "how wide its scale chips were in one line when last measured ([scalesWidth]), the dock's guess on a song's first frame until its page says".

### How each case now behaves

- **Scale suggestions on, 360 dp, metronome on, diagrams off** (a): the switch frame has the scale row and no page scales: `isWaitingForScales`, the stage holds its old parts and height. When the page's content arrives with its scales, `dockScaleChipsWidth` has the width in that same composition, `isWaitingForScales` is false, `wasWaitingForScales` keeps it from counting as arriving, and the stage stages once, straight to `OWN_ROW` (or `ROW` where they fit): leave, glide, arrive.
- **First open of such a song in a session**: frame 1 has no content and no guess, so it is laid out as fitting; frame 2 has the content and its width, the first on this screen, so a different layout snaps as data arriving. One frame earlier than today, and no unseen chips. **This one frame remains.** The song's scales cannot be had from its text in the composition that first needs them as cheaply as `rememberSongRows` reads `hasChords`: `songScaleGroupsOf` needs `songScaleAnalysisOf`'s key analysis of every section, the song transposed and capoed as the page shows it, its inferred key, notation, and section labels, which are the page's inputs (`SongLyricsInputs`), not the screen's, and which `prepareSongLyrics` builds off the main thread on purpose.
- **Opened again** (b): frame 1 uses the stored width; frame 2's measured width is the screen's first for the song, data arriving, so a stale guess that crosses the threshold snaps on frame 2 instead of animating; an unchanged one changes nothing.
- **Transposition, language, text size, notation while the song is open**: the content's model or the measurer's density changes, the width with it in the same composition, `wasMeasuredForSong` holds: the reader's change, staged, as the controls' own widths already are.
- **A setlist's next song**: its page's content is already handed up, so the width is known in the composition the song changes in, a song change (animated as now).
- **Diagrams on, short windows, the side panel, an import preview**: `isScalesWidthDeciding` is false, so nothing holds and nothing about them changes.

### Sizes

`SongDockState.kt` is 278 lines (about 285 after plan 01 and this one); `rememberSongDock` about 90 lines, `rememberSongRows` about 40, both under 120. `DockScaleChips.kt` 101 lines and `SelectableChip.kt` 103 stay small. The new measuring code goes in its own file, not `DockChipRow.kt`.

### `CLAUDE.md` lines made stale

- `ui/screens/songDetails/dock/CLAUDE.md`, "Its rows", **Where the controls stand**: replace "(`scalesFitBesideControls`: the controls' widths measured as text, `dockLineCardWidth`, `dockTempoChipWidth`; the chips' one-line width measured by the chip row by song, kept in `dockFacts`, drawn unseen until known where it decides, and data arriving only when first known, a later change being the reader's, which glides)" with "(`scalesFitBesideControls`: every width measured as text before layout, the controls' (`dockLineCardWidth`, `dockTempoChipWidth`) and the chips' one line (`dockScaleChipsWidth`, from the scales the song's page hands up); a song opened again starts from the width it last had (`dockFacts`), the page's first on a screen being data arriving and a later change (a transposition, a language, a text size) the reader's, which glides; a switch that brings the scale row holds the dock as it is until the page has the song's scales (`isWaitingForScales`), then stages once, straight to where they go)".
- The same file's "Its height is the song's" bullet stays true.
- `ui/state/songText/CLAUDE.md`, `dockFacts`: "and how wide its scale chips are (`SongDockFacts`) … so a song opened again has its dock right on its first frame" → "and how wide its scale chips were when last measured (`SongDockFacts`) … so a song opened again has its dock right on its first frame, the page's own width correcting a stale one as data arriving".

## Tests

**Unit (`commonTest`)**, new `DockScaleChipsWidthTest.kt` beside `DockControlsPlaceTest`:

- `the scale row waits only for a page drawn without its scales`: `isWaitingForScales(hasScaleRow = true, hasContent = true, hasPageScales = false)` true; false with page scales, without content (a screen's first frame), and without the scale row.
- `the first width a screen measures for a song is data arriving`: true for (measured, same song, not measured before, not waiting); false once measured for the song (a transposition is the reader's), for another song (a song change), when not measured, and when the dock was waiting for a switch's scales (the reader's switch, staged), whatever the stored guess.
- `a row of scale chips is its items and the gaps between them`: `dockScaleRowWidthPx(listOf(40, 60, 50), gap = 8) == 166`, one item no gap, none 0.

Keep `DockControlsPlaceTest`'s `scale chips fit while their width is unknown …` (null still fits).

**UI (`tools/screenshots`)**, new `DockScaleChipsWidthUiTest.kt` in `…/songDetails/dock/`, at `TestWindow.PHONE` unless said, with `extraPreferences` diagrams off (`"areChordDiagramsEnabled" to false`) and the metronome on (default):

- **The measured width is the laid-out one, within 1 dp, in English and in German** (a long-label language: compound scale names), one test each (`appearance = TestAppearance(language = AppLanguage.GERMAN)`): open the song with the dock's Tuner switch off (no card, so the room is the row less the tempo chip). Read the laid-out width `L` of the scale row's items (first item's left to last item's right, unclipped: `fetchSemanticsNode().layoutInfo.coordinates`' `positionInRoot()` and `size`, the row being a horizontal scroll) and the room the controls leave (`rowWidth − tempo chip − gap`, the row's ends read from the window and the tempo chip's bounds). Then `resizeWindow` so that the room is `L + 1 dp`: after `waitForIdle`, the chips stand in the tempo chip's row (their vertical centre within the chip's bounds). Resize so the room is `L − 1 dp`: the chips stand on a row of their own above it. Only a width measured within a dp of the laid-out one passes both.
- **Turning Scale suggestions on stages once, straight to where the chips go** (with the card, so at 360 dp the chips never fit beside it): start with `"areScaleSuggestionsEnabled" to false`, open the song, open the Preferences sheet from the song's menu, set `mainClock.autoAdvance = false`, click the Scale suggestions switch, then step `advanceTimeByFrame()` for about a second. On no frame may a scale chip node lie in the tempo chip's row (the defect glid to the one row with the chips there, unseen), and the pager's bottom edge (the dock's top) must never move by more than 16 dp between two frames (the defect grew the dock a whole row at once). At the end the chips stand on their own row over the card and the tempo chip.
- **A stale width does not animate on opening**: with the room set (as above) between the English and the German width, open the song in English (chips beside the controls), go back, switch the app's language to German in Settings, reopen it, then step frames with `autoAdvance` off: from the third frame on, every frame has the chips on their own row, above the tempo chip (their vertical centre above its top), i.e. the correction snapped on the second frame rather than holding the old one-row layout through a staged leave (about nine frames). Compare the chips with the tempo chip, never with where either was on an earlier frame: the screen's push transition moves the whole dock on those frames.

Run `./gradlew desktopTest` and the dock package's UI tests (`./gradlew :tools:screenshots:test --tests '*songDetails.dock*'`), which plan 01's lane already runs.
