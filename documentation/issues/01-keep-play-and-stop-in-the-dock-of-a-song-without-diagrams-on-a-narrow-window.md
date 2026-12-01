<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep play and stop in the dock of a song without diagrams on a narrow window by showing the instrument card and the tempo chip as the controls' row wherever the metronome panel has no room beside the card

**Kind:** bug  ·  **Severity:** medium-high  ·  **Platforms:** all
**Files:**
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockLayout.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockControlsRoom.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockMetronomePanel.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/SongDockState.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockStage.kt` (KDoc only)
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockControlsRow.kt` (KDoc only)
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/metronome/TempoStepper.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/components/controls/StepperValueRoom.kt`
- `presentation/src/commonMain/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/CLAUDE.md`
- `presentation/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockControlsPlaceTest.kt`
- `presentation/src/commonTest/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockPartsTest.kt`
- `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockTempoChipTest.kt`
- `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockRowsTest.kt`
- `tools/screenshots/src/test/kotlin/com/pandulapeter/campfire/presentation/ui/screens/songDetails/dock/DockMetronomePanelTest.kt` (new)

**Challenged:** amended — `DockRowsTest`'s chordless song keeps its card whatever the dock's Tuner switch says (`DockRows.forSong` adds `hasInstrumentChip` for a song without chords with the diagrams on), so turning the switch off would not bring back the panel and the test would fail: it is rewritten to assert the controls' row instead. The new UI test no longer asserts a beat width derived from `METRONOME_PANEL_MIN_BEATS_WIDTH / 4` (the demo song is in 6/8, six beats, and the assertion tested the constant, not the behaviour). The beats' minimum's KDoc names what it is for in a bar of six or twelve too, and the plan now says why the measured minimum's drift is harmless (the beats' room is the slack). The rule itself, its measurement, and the fallback are kept: a named window width alone would still clip play / stop at 600 dp with 200 % text or a card of long names, and the card-and-chip row everywhere would throw away the panel where there is room for it.

Every premise of the brief holds against the code at `review-63`. Plan 02 (`02-learn-the-width-of-a-songs-scale-chips-before-the-dock-is-laid-out.md`) runs after this one in the same lane and edits `rememberSongDock` and `rememberDockStage` too; land this one first.

## Problem

A song with a tempo but no chord diagrams (no chords, an instrument without shapes, or the diagrams switched off while the dock's Tuner switch keeps the card), with the metronome on and scale suggestions off or absent, has the rows `DockRows(hasChordRow = false, hasScaleRow = false, hasTempo = true, hasInstrumentChip = true)`: `isMetronomeOnly` and `hasInstrumentCard` both hold. `dockLayoutOf` (`DockLayout.kt`) gives it the one row with `DockControlsPlace.ROW` (the pager bar only takes the controls where `controlsFitPagerBar`), and `dockPartsOf` (`DockStage.kt`) turns that into the panel with the card:

```kotlin
if (rows.isMetronomeOnly) return setOf(if (rows.hasInstrumentCard) DockPart.METRONOME_PANEL_WITH_CARD else DockPart.METRONOME_PANEL)
```

`DockRowsOf` (`SongDock.kt`) then draws `DockMetronomePanel` with the one-line card at its start:

```kotlin
start = chordDiagrams?.let { @Composable { DockLineCard(chordDiagrams = it, height = layout.rowHeight, onTunerClicked = onTunerClicked) } },
```

and `DockMetronomePanel` (`DockMetronomePanel.kt`) is a plain `Row`: `start?.invoke()`, the `TempoStepper` (in an `AnimatedContent`), `BeatRow(modifier = Modifier.weight(1f), …)`, `DockPlayStop(…)`. A `Row` measures its unweighted children first, in order, so the card (about 176 dp for "Guitar | Standard" with the tuner) and the stepper with Tap (two 36 dp buttons, a value room of `max(STEPPER_VALUE_MIN_WIDTH, widest tempo + reset mark)`, a divider, and the 44 dp Tap segment: about 173 dp) take all of a 360 dp phone's 344 dp row, and `DockPlayStop` and the weighted `BeatRow` get no width. Verified offscreen at 360 × 800 (alone and in a setlist, English and Hebrew, from the first frame): `Guitar(8,712 93x32) Standard(102,712 82x32) Slower(192) 100 BPM(248) Faster(292) Tap the tempo(329,712 23x32)` and no Start node; at 200 % interface text the number is cut to `− 1`. At 600 dp it fits. The reader of such a song on a phone cannot start the click from the dock at all. It came with c1c6cb932, which kept the card (and the tuner it holds) for a song without chords.

Nothing in the decision looks at widths: `dockLayoutOf` and `dockPartsOf` are told nothing about the room, although `rememberSongDock` (`SongDockState.kt`) already measures the card (`dockLineCardWidth`) and the chip-high tempo chip (`dockTempoChipWidth`) as text before layout, in `DockControlWidths`, for the two other width decisions (`scalesFitBesideControls`, `controlsFitPagerBar`).

## Fix

### Options considered

1. **Shrink the card so the panel keeps its room** (as `DockScrollingRow` keeps `DOCK_MIN_SCROLLING_ROOM` for its scrolling middle, via `DockEndsLayout`). On a 344 dp row the panel's minimum (stepper ~173, beats, play ~34, gaps) leaves the card under 90 dp, its tuner 34 of them: "Gu…" and nothing of the tuning. The card is there to name the instrument and tuning; rejected.
2. **Drop Tap (or the stepper) on a narrow window.** Tap is 44 dp; without it the row still needs 176 + 8 + 129 + 8 + beats + 8 + 34 ≈ 360 dp, over 344 before any beat. Not enough, and it takes a control away only here. Rejected.
3. **Measure play / stop first** (the stepper `weight(1f, fill = false)`): play / stop always shows, but the stepper is clipped to `− 1` as at 200 % today. Rejected.
4. **A second row** (card over the panel): costs every page a row on the phone whose budget is already spent (`dockBudgetOf`), and is a new layout. Rejected.
5. **Recommended: keep the card in the metronome panel only where the panel's own minimum fits beside it; otherwise the dock shows the card and the tempo chip as the controls' row** (`DockControlsRow`, the parts `CONTROLS_ROW`, `CONTROLS_ROW_CARD`, `CONTROLS_ROW_TEMPO`, nothing between them). The tempo chip holds play / stop and opens the Tempo sheet, which has the stepper with Tap and the accents, so nothing is lost but the in-place accents, which have no room anyway. It reuses an existing layout, parts, and staging; it is the same trade the setlist's pager bar already makes ("the card and the tempo chip in place of the metronome panel where all fit", `controlsFitPagerBar`); and it is decided before layout from text-measured widths, so the first frame is right. `DockControlsRow` (not `DockChipRow` with no content) because its `DockEndsLayout` has `minMiddleRoom = 0.dp`: `DockChipRow` keeps `DOCK_MIN_SCROLLING_ROOM` (120 dp) for chips it would not have and would cut the card to ~60 dp at 360 dp.

### What changes

**`DockMetronomePanel.kt`** (108 lines): add, next to `DockMetronomePanel`,

```kotlin
/**
 * How narrow the metronome panel can be and still be one ([DockMetronomePanel]): the tempo stepper with Tap at the
 * interface's text size, a row of beats a finger can tap an accent in ([METRONOME_PANEL_MIN_BEATS_WIDTH]), and play and
 * stop, with their gaps. The stepper is counted in read only mode too, whose number alone is narrower, so that switching
 * the mode never moves the card.
 */
@Composable
internal fun dockMetronomePanelMinWidth(): Dp =
    tempoStepperWidth() + DOCK_ITEM_GAP + METRONOME_PANEL_MIN_BEATS_WIDTH + DOCK_ITEM_GAP + DOCK_END_BUTTON_WIDTH

/**
 * The beats' least room in the panel: a bar of four about 22 dp each with their gaps, a fingertip's; a 6/8 bar's six get
 * about 13 dp each, still a row of accents to tap. Also the slack that keeps play and stop in the row should the stepper
 * or the card be laid out a few dp wider than measured.
 */
internal val METRONOME_PANEL_MIN_BEATS_WIDTH = 96.dp
```

(96 dp is a proposed default; with it the panel keeps the card from about a 520 dp window at the default text size, so a 600 dp tablet keeps today's look.)

**Why the measurement may be approximate.** `BeatRow` is the panel's only weighted child, measured last with whatever the card, the stepper, and play / stop leave; so a measured minimum that is a few dp short of the laid-out one only narrows the beats, and play / stop stays in the row as long as the error is under `METRONOME_PANEL_MIN_BEATS_WIDTH`. A minimum a few dp too wide only gives way to the controls' row a few dp early. Neither clips anything, so the stepper is mirrored from its own constants (below) rather than measured by drawing it. Update `DockMetronomePanel`'s KDoc: "after [start] where it is given (the one-line instrument card, only where the panel's least width fits beside it, `metronomePanelFitsBesideCard`)".

**`TempoStepper.kt`** (122 lines): add `@Composable internal fun tempoStepperWidth(): Dp` beside `TempoStepper`, mirroring what `Stepper` lays out for it at `fontScale = 1f` with an entry and a reset: `STEPPER_BUTTON_LENGTH * 2 + maxOf(STEPPER_VALUE_MIN_WIDTH, stepperValueRoomWidth(widestValues, stepperValueStyle(1f), isResettable = true, isResetPressable = true, fontScale = 1f)) + DividerDefaults.Thickness + STEPPER_SEGMENT_PADDING * 2 + STEPPER_ICON_SIZE` (the Tap segment's padding and icon, `TapTempoSegment`). Read `Stepper` (`components/controls/Stepper.kt`, the `Row` of `decreaseButton`, `stepperValue`, `increaseButton`, `StepperDivider`, `trailing`) and `StepperField` (`widthIn(min = STEPPER_VALUE_MIN_WIDTH * fontScale)` around `StepperValueRoom`) while writing it, and take `widestValues` from the same `listOf(MetronomePattern.BPM_RANGE.first.toString(), MetronomePattern.BPM_RANGE.last.toString())` `TempoStepper` passes (hoist it to a private `val` both use).

**`StepperValueRoom.kt`** (69 lines): add `@Composable internal fun stepperValueRoomWidth(values: List<String>, style: TextStyle, isResettable: Boolean, isResetPressable: Boolean, fontScale: Float): Dp`, the width `StepperValueRoom` lays out: the widest of `values` measured with `rememberTextMeasurer()` (`softWrap = false`, remembered on measurer, values, style, density, as `widestTempoWidth` in `DockTempoChip.kt` does) plus `stepperResetMarkWidth(fontScale, isResetPressable)` where `isResettable`. Kept next to the composable it measures so the two cannot drift apart unnoticed.

**`DockControlsRoom.kt`** (40 lines): add the pure decision beside `scalesFitBesideControls` and `controlsFitPagerBar`:

```kotlin
/**
 * Whether the metronome panel, at least [panelMinWidth] wide (`dockMetronomePanelMinWidth`), fits beside the instrument
 * card ([widths]) in the dock's one row [rowWidth] wide: where it does not, the card and the tempo chip stand as the
 * controls' row instead (`dockLayoutOf`), so that play and stop are never squeezed out. Always without a card.
 */
internal fun metronomePanelFitsBesideCard(widths: DockControlWidths, rowWidth: Dp, panelMinWidth: Dp) =
    widths.card == 0.dp || rowWidth - widths.card - DOCK_ITEM_GAP >= panelMinWidth
```

**`DockLayout.kt`** (250 lines): `dockLayoutOf` gains `metronomePanelFitsBesideCard: Boolean = true` (after `controlsFitPagerBar`), and its `!rows.hasChordRow` branch one case, after the pager bar's and the scale row's:

```kotlin
val isPanelApart = rows.isMetronomeOnly && rows.hasInstrumentCard && !metronomePanelFitsBesideCard
return when {
    controlsFitPagerBar && rows.hasInstrumentCard && (!rows.hasScaleRow || isScaleRowApart) -> … // unchanged
    isScaleRowApart -> …                                                                        // unchanged
    // In place of the panel, as tall: the card and the tempo chip, play and stop in the chip.
    isPanelApart -> oneRow.copy(controls = DockControlsPlace.OWN_ROW)
    else -> oneRow
}
```

`isOneRow` is deliberately not weighed: the controls' row replaces the panel's row, so a short window spares no extra row for it. No enum gains a value: `DockControlsPlace.OWN_ROW` already means "the controls on a row of their own, nothing between them", and `dockPartsOf`'s `OWN_ROW` case already returns `scaleRow + CONTROLS_ROW (+ _CARD, + _TEMPO)`, the scale row empty here, so `dockPartsOf` needs no change. Reword `DockControlsPlace`'s KDoc: "…on a row of their own ([OWN_ROW]): under the scale row, where the scale chips are too wide for the room between them, …; or in place of the metronome panel, where its stepper, beats, and play and stop have no room beside the card; or at the ends of the setlist's pager bar…". Add the case to `dockLayoutOf`'s KDoc paragraph on the controls.

**`SongDockState.kt`** (`rememberSongDock`, 86 lines, well under 120): beside `scalesFit` and `fitsPagerBar`,

```kotlin
val panelFits = metronomePanelFitsBesideCard(controlWidths, rowWidth, dockMetronomePanelMinWidth())
```

and pass `metronomePanelFitsBesideCard = panelFits` to the non-panel `dockLayoutOf` call. `controlWidths.card` is already 0 without a card, so the panel alone is never touched.

**`DockStage.kt`**, **`DockControlsRow.kt`**: KDoc only. `DockPart`'s: "the metronome panel with or without its card" stays true; `dockPartsOf`'s: "the metronome panel where the click is all they hold" → "…all they hold and it has room beside the card". `DockControlsRow`'s first sentence: "The dock's controls on a row of their own: under the scale row, which was too wide for the room between them, or in place of a metronome panel with no room beside the card: …".

### How each case behaves

- **Phone, 360 dp, alone or in a setlist, any language, 100 % or 200 % text:** `OWN_ROW`, one row tall: card at the start (cut short by `DockEndsLayout` only when it and the chip exceed the row, e.g. at 200 %), tempo chip with play / stop at the end. Right from the first frame, as every width is measured in composition.
- **Resize across the threshold** (window or text size): the parts change between `{METRONOME_PANEL_WITH_CARD}` and `{CONTROLS_ROW, CONTROLS_ROW_CARD, CONTROLS_ROW_TEMPO}` while the song and switches do not, so `isDataArriving` is false and `rememberDockStage` stages it: the panel fades out with its layout held (`DOCK_LEAVING_MILLIS`), the layout switches (both are `ROW_PARTS`, so `isRowChange` holds the 250 ms glide although the height, one row, does not change), then the card and the chip fade and grow in from their ends (`DockRowEnd`). Back again the same way. Nothing jumps; this is the staging the pager bar's `controlsFitPagerBar` change already uses.
- **Short window** (`SHORT_WINDOW_HEIGHT`): the same rule; a phone on its side (640 dp) keeps the panel with the card, a narrow short window (split screen) gets the controls' row, still one row.
- **Side panel (≥ 840 dp):** never for these rows (`isDockSidePanel` needs `hasChordRow`); the rows under the song keep the panel with the card, which fits there.
- **Setlist pager bar:** the `PAGER_BAR` case is tested first and is unchanged: where the bar holds the card and the chip (`controlsFitPagerBar`) they move onto it and the dock has no row; where it does not (a 360 dp phone), the new case puts them on the controls' row above the bar instead of the squeezed panel.
- **Import preview:** no metronome, never reached. **The panel without a card** (`METRONOME_PANEL`): unchanged; at 360 dp and 200 % text its stepper (~200 dp) still leaves the beats room.

### `CLAUDE.md` lines made stale (`ui/screens/songDetails/dock/CLAUDE.md`)

- "Its rows", **An instrument without shapes**: "it starts the one row (the scale strip and the tempo chip, else beside the metronome panel, else a row of its own)" → "it starts the one row (the scale strip and the tempo chip; else beside the metronome panel where the panel's stepper, beats, and play / stop fit beside it, else with the tempo chip as the controls' row; else a row of its own)".
- "Its rows", **Where the controls stand**: after "the controls then take a row of their own under the scale row, nothing between them (`DockControlsRow`; never in a short window)." add "They take that row in place of the metronome panel too where the panel's least width (`dockMetronomePanelMinWidth`: stepper with Tap, `METRONOME_PANEL_MIN_BEATS_WIDTH` of beats, play / stop) does not fit beside the card (`metronomePanelFitsBesideCard`; one row, so short windows too), as a phone's: the chip holds play and stop, its sheet the stepper and accents."
- "Its rows", the sentence "With the metronome alone … the row is the metronome panel (`DockMetronomePanel`): stepper with Tap, a bar as wide as the rest leaves …" stays true.

## Tests

**Unit (`commonTest`)**, `DockControlsPlaceTest.kt` (99 lines), using its `cardAndTempo` rows; extend `layoutOf` with `panelFits: Boolean = true` passed as `metronomePanelFitsBesideCard`:

- `the card and the tempo chip stand as the controls' row in place of a metronome panel with no room beside the card`: `layoutOf(cardAndTempo, panelFits = false)` has `controls == OWN_ROW`, a height equal to `checkNotNull(dockLayoutOf(cardAndTempo, 1000.dp, isOneRow = false)).height` (the one row's, no `DOCK_ROW_GAP` and second row added), and `dockPartsOf` gives exactly `{CONTROLS_ROW, CONTROLS_ROW_CARD, CONTROLS_ROW_TEMPO}`; the same with `isOneRow = true`.
- `the pager bar still takes the card and the tempo chip first where they fit there`: `layoutOf(cardAndTempo, fitsPagerBar = true, panelFits = false)` is `PAGER_BAR`.
- `the metronome panel without a card never gives way`: `cardAndTempo.copy(hasInstrumentChip = false)` with `panelFits = false` is still `{METRONOME_PANEL}`.
- `the metronome panel fits beside the card only with its least width to spare`: `metronomePanelFitsBesideCard(DockControlWidths(card = 176.dp, tempoChip = 157.dp), rowWidth = 176.dp + DOCK_ITEM_GAP + 300.dp, panelMinWidth = 300.dp)` true, one dp narrower false, and `card = 0.dp` always true.

Keep `DockPartsTest`'s `the metronome alone is the metronome panel with or without the card` (the default `true` keeps it passing) and add there a line that the same rows laid out with `metronomePanelFitsBesideCard = false` give the controls' row parts.

**UI (`tools/screenshots`)**, new `DockMetronomePanelTest.kt` in `…/songDetails/dock/`, modelled on `DockTempoChipTest` and `DockInstrumentPillTest`, every test with `extraPreferences = mapOf("areChordDiagramsEnabled" to JsonPrimitive(false), "areScaleSuggestionsEnabled" to JsonPrimitive(false))` (the dock's Tuner switch on by default keeps the card) and `openSong()` (House of the Rising Sun, `{tempo: 236}`):

- `on an upright phone a song without diagrams keeps play and stop, in the tempo chip beside the instrument card` (`TestWindow.PHONE`): the node `hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()` exists, its `boundsInRoot` has a width of at least 24 dp and lies within the 360 dp window; `opensTempoSheet()` exists; the card's `instrument_guitar` half ends left of the tempo chip; `song_details_tempo_increase` does not exist in the dock; tapping Start shows Stop.
- The same assertions in Hebrew (`appearance = TestAppearance(language = AppLanguage.HEBREW)`), the card then right of the chip, at 200 % interface text (`TestAppearance(textScale = 2f)`), and from a setlist (`setlists = listOf(DATED_SETLIST)`, opened as `DockTempoChipTest` does), where play / stop must also be above the pager bar.
- `a window with room keeps the metronome panel beside the card` (`TestWindow(width = 600.dp, height = 800.dp)`): `song_details_tempo_increase` exists, `metronome_beat` 1 with a click action exists with a width above 0 and lies between the stepper's Tap segment and Start, and Start (with a click action) lies within the window. Nothing in it is derived from `METRONOME_PANEL_MIN_BEATS_WIDTH`: the demo song is in 6/8, and the test is of the behaviour (accents in place, play / stop reachable), not of the constant.
- `resizing across the panel's room stages the change and ends with play and stop in place` (start at 600 dp, `resizeWindow` to 360 and back as `DockSidePanelTest` does, `waitForIdle`): after each, the expected form's nodes exist and the other's do not.

Update the existing UI tests that relied on the squeezed panel at `TestWindow.PHONE`, where the stepper's nodes existed with no room:
- `DockTempoChipTest`'s `without diagrams and scale suggestions the dock is the metronome panel too`: add `"isDockTunerEnabled" to JsonPrimitive(false)` so it still tests the panel alone (no card) on a phone, and say so in its name ("…without the card").
- `DockRowsTest`'s `a song without chords has the metronome panel for its dock, as with the diagrams and scale suggestions off`: the spoken song keeps the card with any Tuner switch (`DockRows.forSong`: `hasInstrumentChip || (hasChordRow && !hasChords)`, and `rememberChordDiagrams` returns diagrams with the diagrams on whatever the Tuner switch), so `"isDockTunerEnabled" to false` would not remove it and the old assertion would fail. Rewrite it as `a song without chords has the card and the tempo chip for its dock on a phone, as with the diagrams and scale suggestions off`: `opensTempoSheet()` exists, `metronome_start` with a click action exists within the window, and `song_details_tempo_increase` does not.

Run `./gradlew desktopTest` and the dock package's UI tests (`./gradlew :tools:screenshots:test --tests '*songDetails.dock*'`).
