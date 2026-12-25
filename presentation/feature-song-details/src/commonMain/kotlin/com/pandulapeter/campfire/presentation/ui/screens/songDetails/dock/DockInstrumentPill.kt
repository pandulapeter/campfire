/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.presentation.ui.components.controls.StepperDivider
import com.pandulapeter.campfire.presentation.ui.instrument.INSTRUMENT_PILL_EDGE_PADDING
import com.pandulapeter.campfire.presentation.ui.instrument.InstrumentPill
import com.pandulapeter.campfire.presentation.ui.instrument.instrumentPillLineWidth
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams

/**
 * The instrument card at the start of the dock's chords: the app's [InstrumentPill], naming the instrument and tuning the
 * diagrams are drawn for, framed as the dock's other controls are (the tempo chip's fill, outline, and [height]), with
 * the tuner ([tuner], null where the Dock's Tuner switch or the Tuner feature leaves it to the song's menu),
 * built as the tempo chip is so that the row reads tune, the diagrams, play. In a row ([isTunerAtStart]) the tuner starts
 * the card, at the row's edge as play and stop end the tempo chip at the other, the two mirroring each other; in the
 * side panel's column, where the two stand over each other, it ends the card as play and stop end the chip. Stacked, the tuning under the
 * instrument and the tuner a round button beside them ([DockTunerButton]), beside the diagrams ([isTall]: their row, the
 * side panel's head), smaller in a narrow window ([isCompact]) as the tempo chip is; else one line, the tuner after a
 * divider (a short window's one row, and an instrument without shapes, whose card has no diagrams beside it). Read only
 * mode's opens its sheets too, the instrument being the device's rather than the song's.
 */
@Composable
internal fun DockInstrumentPill(
    modifier: Modifier = Modifier,
    chordDiagrams: ChordDiagrams,
    height: Dp,
    isTall: Boolean,
    isCompact: Boolean,
    isTunerAtStart: Boolean,
    tuner: DockTuner?,
) {
    val onInstrumentClicked = chordDiagrams.onInstrumentClicked ?: return
    val compactness = if (isTall) dockCompactness(isCompact) else 0f
    // Kept while the tuner leaves (the Dock's Tuner switch turned off with the song behind the Preferences), so that it
    // shrinks away as it was.
    val lastTuner = rememberLastOf(tuner)
    val typography = MaterialTheme.typography
    InstrumentPill(
        modifier = if (isTall) modifier.widthIn(max = dockTallCardMaxWidth(compactness)) else modifier,
        instrument = chordDiagrams.instrument,
        tuning = chordDiagrams.instrumentTuning,
        notation = chordDiagrams.notation,
        style = dockTallTextStyle(typography.labelLarge, typography.labelMedium, compactness),
        height = height,
        isStacked = isTall,
        shape = if (isTall) RoundedCornerShape(DOCK_TALL_CORNER) else CircleShape,
        containerColor = dockControlColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        // One line, the names sit as far from the card's start as the tempo chip's mark does from its own, and as close to
        // the dividers as its play and stop's mark: the card's room goes to the names before they shrink.
        halfPadding = if (isTall) dockTallChipPadding(compactness) else DOCK_COMPACT_CHIP_PADDING,
        // A long tuning ("Double drop D") in a narrow card, or in a one-line card the row cuts short so that its chips keep
        // their room (`DockScrollingRow`), shrinks before it is cut short, further in the stacked card, whose width is fixed.
        minFontSize = if (isTall) DOCK_TALL_CARD_MIN_FONT_SIZE else DOCK_CARD_MIN_FONT_SIZE,
        isControlAtStart = isTunerAtStart,
        control = {
            DockRowEnd(isShown = tuner != null, expandFrom = if (isTunerAtStart) Alignment.Start else Alignment.End) {
                val onClick = { lastTuner?.onClick?.invoke() ?: Unit }
                val isOpen = lastTuner?.isOpen?.invoke() == true
                if (isTall) {
                    // As far from the card's edge as the tempo chip's play and stop is from its own.
                    val buttonPadding = dockTallButtonPadding(compactness)
                    DockTunerButton(
                        modifier = if (isTunerAtStart) Modifier.padding(start = buttonPadding) else Modifier.padding(end = buttonPadding),
                        roundSize = dockRoundButtonSize(compactness),
                        isOpen = isOpen,
                        onClick = onClick,
                    )
                } else {
                    Row(modifier = Modifier.height(height), verticalAlignment = Alignment.CenterVertically) {
                        if (!isTunerAtStart) StepperDivider()
                        DockTunerButton(roundSize = null, isOpen = isOpen, onClick = onClick)
                        if (isTunerAtStart) StepperDivider()
                    }
                }
            }
        },
        onInstrumentClicked = {
            println("Dock: instrument pill")
            onInstrumentClicked()
        },
        onTuningClicked = {
            println("Dock: instrument pill tuning")
            chordDiagrams.onTuningClicked?.invoke()
        },
    )
}

/**
 * The one-line [DockInstrumentPill] of a row of chips [height] tall (the one row, the controls' own row, the metronome
 * panel, the setlist's pager bar), its tuner at its start.
 */
@Composable
internal fun DockLineCard(chordDiagrams: ChordDiagrams, height: Dp, tuner: DockTuner?) =
    DockInstrumentPill(chordDiagrams = chordDiagrams, height = height, isTall = false, isCompact = false, isTunerAtStart = true, tuner = tuner)

/**
 * How wide the one-line [DockInstrumentPill] for [chordDiagrams] is with its names uncut, ending in the tuner where
 * [hasTuner]. The dock weighs it against the room its row leaves (`dockLayoutOf`'s `scalesFitBesideControls` and
 * `controlsFitPagerBar`).
 */
@Composable
internal fun dockLineCardWidth(chordDiagrams: ChordDiagrams, hasTuner: Boolean) = instrumentPillLineWidth(
    instrument = chordDiagrams.instrument,
    tuning = chordDiagrams.instrumentTuning,
    notation = chordDiagrams.notation,
    style = MaterialTheme.typography.labelLarge,
    halfPadding = DOCK_COMPACT_CHIP_PADDING,
    controlWidth = if (hasTuner) DividerDefaults.Thickness + DOCK_END_BUTTON_WIDTH else INSTRUMENT_PILL_EDGE_PADDING,
)

/** How small a one-line card's names get before they are cut short: about `labelSmall`, still read at a glance. */
private val DOCK_CARD_MIN_FONT_SIZE = 11.sp

/** The same for a stacked card's, which a phone leaves 60 dp for: "Стандартний" is whole at no larger size. */
private val DOCK_TALL_CARD_MIN_FONT_SIZE = 8.5.sp
