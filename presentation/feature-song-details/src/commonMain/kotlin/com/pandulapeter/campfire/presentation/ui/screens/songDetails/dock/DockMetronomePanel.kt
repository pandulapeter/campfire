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
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.ui.metronome.BeatRow
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import com.pandulapeter.campfire.presentation.ui.metronome.tempoStepperWidth

/**
 * The dock where the metronome is all it holds (neither diagrams nor scale suggestions): the metronome panel itself,
 * [height] tall, since there is room for it, padded in from the screen's edges by [horizontalPadding]: the tempo stepper
 * with Tap (read only mode's number alone, which sets nothing) and after it, while the tempo is not the file's, the way
 * to the Tempo sheet ([DockTempoFilePill]), the bar as a row of beats as wide as the rest leaves, whose accents are tapped
 * in place (not in read only mode, where they would be written), and play and stop at the end ([DockMetronomeButton]);
 * after [start] where it is given (the one-line instrument card, only where the panel's least width fits beside it,
 * `metronomePanelFitsBesideCard`).
 */
@Composable
internal fun DockMetronomePanel(
    modifier: Modifier = Modifier,
    tempo: DockTempo,
    metronome: DockMetronome,
    height: Dp,
    horizontalPadding: PaddingValues,
    start: (@Composable () -> Unit)? = null,
) = Row(
    modifier = modifier
        .fillMaxWidth()
        .height(height)
        .padding(horizontalPadding),
    horizontalArrangement = Arrangement.spacedBy(DOCK_ITEM_GAP),
    verticalAlignment = Alignment.CenterVertically,
) {
    start?.invoke()
    // One item of the panel's row, so that the pill brings its own gap along instead of the row's appearing at once.
    Row(verticalAlignment = Alignment.CenterVertically) {
        DockTempoStepper(tempo = tempo, height = height)
        DockTempoFilePill(
            isShown = tempo.onClick != null && tempo.control?.tempo?.isDefault == false,
            size = height,
            gap = DOCK_ITEM_GAP,
            onClick = { tempo.onClick?.invoke() },
        )
    }
    val panel = metronome.panel
    BeatRow(
        modifier = Modifier.weight(1f),
        beatLevels = panel.beatLevels,
        beats = metronome.beats,
        isPlaying = panel.isPlaying,
        isFlashEnabled = panel.isFlashEnabled,
        blockHeight = height - BEATS_INSET * 2,
        blockGap = BEAT_GAP,
        onBeatLevelsChanged = metronome.onBeatLevelsChanged.takeIf { tempo.control != null },
    )
    DockMetronomeButton(
        // No pill around it here to round its hover and press, as the tempo chip's does.
        modifier = Modifier.clip(CircleShape),
        metronome = metronome,
    )
}

/** The panel's tempo: the stepper with Tap, or read only mode's number alone, which sets nothing. */
@Composable
private fun DockTempoStepper(tempo: DockTempo, height: Dp) {
    // Read only mode's number, which sets nothing, and the stepper crossfade into each other as the mode is switched.
    AnimatedContent(
        targetState = tempo.control,
        contentKey = { it != null },
        transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
        contentAlignment = Alignment.CenterStart,
    ) { control ->
        if (control != null) {
            TempoStepper(
                bpm = control.tempo.bpm,
                isDefault = control.tempo.isDefault,
                height = height,
                onStep = { delta ->
                    println("Dock: tempo stepped")
                    control.onStep(delta)
                },
                onSet = { bpm ->
                    println("Dock: tempo set")
                    control.onSet(bpm)
                },
                onReset = {
                    println("Dock: tempo reset")
                    control.onReset()
                },
            )
        } else {
            Text(
                text = stringResource(Res.string.song_details_tempo, tempo.bpm.toString()),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

/**
 * How narrow the metronome panel can be and still be one ([DockMetronomePanel]): the tempo stepper with Tap at the
 * interface's text size, a row of beats a finger can tap an accent in ([METRONOME_PANEL_MIN_BEATS_WIDTH]), the way to
 * the Tempo sheet ([DockTempoFilePill], as wide as the row is tall), and play and stop, with their gaps. The stepper is
 * counted in read only mode too, whose number alone is narrower, so that switching the mode never moves the card, and the
 * way to the sheet whether the tempo is the file's or not, so that stepping it never does.
 */
@Composable
internal fun dockMetronomePanelMinWidth(): Dp =
    tempoStepperWidth() + DOCK_ITEM_GAP + METRONOME_PANEL_MIN_BEATS_WIDTH + DOCK_ITEM_GAP + dockRowHeight() + DOCK_ITEM_GAP +
        DOCK_END_BUTTON_WIDTH

/**
 * The beats' least room in the panel: a bar of four about 22 dp each with their gaps, a fingertip's; a 6/8 bar's six get
 * about 13 dp each, still a row of accents to tap. Also the slack that keeps play and stop in the row should the stepper
 * or the card be laid out a few dp wider than measured, since the beats are the panel's only weighted child, measured
 * with whatever the rest leaves.
 */
internal val METRONOME_PANEL_MIN_BEATS_WIDTH = 96.dp

private val BEATS_INSET = 4.dp
private val BEAT_GAP = 3.dp
