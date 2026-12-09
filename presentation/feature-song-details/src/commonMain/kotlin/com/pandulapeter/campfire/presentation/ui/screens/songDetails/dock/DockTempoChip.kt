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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_dock_open_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.components.controls.StepperDivider
import com.pandulapeter.campfire.presentation.ui.metronome.BeatRow

/**
 * The tempo chip in the dock's bottom end corner, ending its row of diagrams (or its one row, or the side panel's foot):
 * the page's tempo ([DockTempo.bpm]) and the bar the click counts as a row of beats lit while it plays (as many as the bar
 * has, a playing stretch's own accents until its bar ends, see [DockMetronome]), on one [DockControlPill] whose every
 * part but play and stop opens the Tempo sheet ([DockTempo.onClick]: the stepper, Tap, and the song's accents, too small
 * to tap here). Read only mode's opens nothing, the click still playing. The number holds the widest tempo's room, so
 * that play and stop never move. Play and stop is the metronome mark, swinging with the click ([DockMetronomeButton]),
 * which also says whose number it is.
 *
 * [isTall] beside diagrams (the diagram row's, and the side panel's): as tall as a row of them, the tempo with its unit
 * ("120 BPM", which there is room for) over the beats and play and stop a round button beside them
 * ([DockRoundMetronomeButton]), one size in both (`DockLayout.tallTempoChipHeight`), its text a size smaller, without
 * the unit, and its button and padding smaller in a narrow window ([isCompact]), as the instrument card is: a phone's
 * diagrams keep the room the unit would take. Otherwise it is as tall as a
 * chip, the number alone, the beats after it, and play and stop after a divider at its end. A new number crossfades.
 */
@Composable
internal fun DockTempoChip(
    modifier: Modifier = Modifier,
    tempo: DockTempo,
    metronome: DockMetronome,
    height: Dp,
    isTall: Boolean = false,
    isCompact: Boolean = false,
) = DockControlPill(
    modifier = modifier.height(height),
    shape = if (isTall) RoundedCornerShape(DOCK_TALL_CORNER) else CircleShape,
    onClickLabel = stringResource(Res.string.song_details_dock_open_tempo),
    onClick = tempo.onClick,
) {
    val panel = metronome.panel
    val beats = @Composable { width: Dp, blockHeight: Dp ->
        BeatRow(
            modifier = Modifier.width(width).clearAndSetSemantics {},
            beatLevels = panel.beatLevels,
            beats = metronome.beats,
            isPlaying = panel.isPlaying,
            isFlashEnabled = panel.isFlashEnabled,
            blockHeight = blockHeight,
            blockGap = BEAT_GAP,
            onBeatLevelsChanged = null,
        )
    }
    if (isTall) {
        val compactness = dockCompactness(isCompact)
        val padding = dockTallChipPadding(compactness)
        Row(
            modifier = Modifier.padding(start = padding, end = dockTallButtonPadding(compactness)),
            // Centred in a chip stretched wider than it (the side panel's, as wide as its instrument pill).
            horizontalArrangement = Arrangement.spacedBy(padding, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(TALL_GAP, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val typography = MaterialTheme.typography
                TempoNumber(bpm = tempo.bpm, style = dockTallTextStyle(typography.titleMedium, typography.titleSmall, compactness), hasUnit = !isCompact)
                beats(lerp(TALL_BEATS_WIDTH, BEATS_WIDTH, compactness), TALL_BEAT_HEIGHT)
            }
            DockRoundMetronomeButton(metronome = metronome, size = dockRoundButtonSize(compactness))
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TempoNumber(
                modifier = Modifier.padding(start = DOCK_CHIP_PADDING, end = BEAT_ROW_GAP),
                bpm = tempo.bpm,
                style = MaterialTheme.typography.labelLarge,
            )
            beats(BEATS_WIDTH, BEAT_HEIGHT)
            Box(modifier = Modifier.padding(start = BEAT_ROW_GAP)) { StepperDivider() }
            DockMetronomeButton(metronome = metronome)
        }
    }
}

/**
 * How wide the tall [DockTempoChip] is, whatever the tempo: the widest tempo with its unit at the interface's text size,
 * which a large system text size widens, over the beats, and the round play and stop beside them. The side panel is at
 * least as wide as this (`dockPanelWidthOf`), the chip standing at its foot.
 */
@Composable
internal fun dockTallTempoChipWidth(): Dp = DOCK_CHIP_PADDING + maxOf(widestTempoWidth(MaterialTheme.typography.titleMedium, hasUnit = true), TALL_BEATS_WIDTH) + DOCK_CHIP_PADDING +
        dockRoundButtonSize(compactness = 0f) + dockTallButtonPadding(compactness = 0f)

/**
 * How wide the chip-high [DockTempoChip] is, whatever the tempo: the widest tempo at the interface's text size, the
 * beats, and play and stop after a divider. The dock weighs it against the room its row leaves (`dockLayoutOf`'s
 * `scalesFitBesideControls` and `controlsFitPagerBar`).
 */
@Composable
internal fun dockTempoChipWidth(): Dp = DOCK_CHIP_PADDING + widestTempoWidth(MaterialTheme.typography.labelLarge, hasUnit = false) + BEAT_ROW_GAP + BEATS_WIDTH + BEAT_ROW_GAP + DividerDefaults.Thickness + DOCK_END_BUTTON_WIDTH

/**
 * How wide the widest tempo is set in [style], with its unit where [hasUnit]: the room [TempoNumber] holds whatever the
 * tempo.
 */
@Composable
private fun widestTempoWidth(style: TextStyle, hasUnit: Boolean): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val text = tempoText(MetronomePattern.BPM_RANGE.last, hasUnit)
    return remember(measurer, style, density, text) {
        with(density) { measurer.measure(text = text, style = style, maxLines = 1).size.width.toDp() }
    }
}

/** The tempo as the chip shows it: [bpm] alone, or with its unit where [hasUnit] ("120 BPM"). */
@Composable
private fun tempoText(bpm: Int, hasUnit: Boolean): String =
    if (hasUnit) stringResource(Res.string.song_details_tempo, bpm.toString()) else bpm.toString()

/**
 * The page's tempo in [style], with its unit where [hasUnit], as wide as the widest tempo, so that what comes after it
 * never moves.
 */
@Composable
private fun TempoNumber(
    modifier: Modifier = Modifier,
    bpm: Int,
    style: TextStyle,
    hasUnit: Boolean = false,
) {
    val description = stringResource(Res.string.song_details_tempo, bpm.toString())
    Box(
        // The unit comes and goes as a resized window crosses the compact width, which glides rather than jumps.
        modifier = modifier
            .animateContentSize()
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            modifier = Modifier.alpha(0f).clearAndSetSemantics {},
            text = tempoText(MetronomePattern.BPM_RANGE.last, hasUnit),
            style = style,
            maxLines = 1,
        )
        AnimatedContent(
            targetState = bpm to hasUnit,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = Alignment.Center,
        ) { (shownBpm, isUnitShown) ->
            Text(
                modifier = Modifier.clearAndSetSemantics {},
                text = tempoText(shownBpm, isUnitShown),
                style = style,
                maxLines = 1,
            )
        }
    }
}

private val BEAT_ROW_GAP = 8.dp

/** As wide as four beats read clearly at, a longer bar's narrowing to fit: the chip is as wide whatever the bar. */
private val BEATS_WIDTH = 40.dp
private val BEAT_HEIGHT = 16.dp
private val BEAT_GAP = 2.dp

/** The corners of the tall controls beside the diagrams (the tempo chip, the instrument pill), which a pill's would make round. */
internal val DOCK_TALL_CORNER = 16.dp

private val TALL_GAP = 6.dp
private val TALL_BEATS_WIDTH = 48.dp
private val TALL_BEAT_HEIGHT = 12.dp
