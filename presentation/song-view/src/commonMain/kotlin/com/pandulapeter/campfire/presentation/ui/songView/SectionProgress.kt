/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.flow.collectLatest

/**
 * How far the section a pill or a card's title heads ([place]) has played, drawn behind its name from its start edge in the
 * lit bar's colour ([GridBacking.progressOf]), so a folded section can be followed; nothing while another section plays.
 * It moves as the lit bar's own fill does ([GridBarProgress]): gliding through each beat by its tempo, a frame at a time,
 * and holding at the beat's end until the next is heard, so a late beat or a tempo change mid-bar is never glided past.
 * Only the pill of the section heard glides, and its fill is read only by the drawing, so a beat or a frame of the glide
 * recomposes nothing.
 */
@Composable
internal fun Modifier.sectionProgress(place: BackingPlace?): Modifier {
    val backing = LocalGridBacking.current
    if (backing == null || place == null) return this
    // The fill is kept with the bar it is of, so that a new bar is never drawn with the last one's fill for a frame.
    val fill = remember(backing, place) { mutableStateOf(BarFill(bar = null, fraction = 0f)) }
    LaunchedEffect(backing, place) {
        snapshotFlow { backing.heardBeat()?.takeIf { backing.progressOf(place, 0f) != null } }.collectLatest { beat ->
            val bar = beat?.accompanimentBar ?: return@collectLatest
            val beatMillis = beatMillisOf(beat.bpm)
            val heardAt = withFrameMillis { it }
            var millisSinceBeat = 0L
            while (true) {
                fill.value = BarFill(bar, barFractionOf(beat.beatIndex, beat.timeSignature.beats, millisSinceBeat, beat.bpm))
                if (millisSinceBeat >= beatMillis) break
                millisSinceBeat = withFrameMillis { it } - heardAt
            }
        }
    }
    val progress = remember(backing, place) {
        derivedStateOf {
            val filled = fill.value
            val isOfBarHeard = filled.bar != null && filled.bar == backing.heardBeat()?.accompanimentBar
            backing.progressOf(place, if (isOfBarHeard) filled.fraction else 0f)
        }
    }
    val color = MaterialTheme.colorScheme.secondaryContainer
    return drawBehind {
        val fraction = progress.value ?: return@drawBehind
        val width = size.width * fraction
        val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        drawRect(color = color, topLeft = Offset(start, 0f), size = Size(width, size.height))
    }
}

/** How much ([fraction], 0 to 1) of the loop's bar [bar] has been heard. */
private class BarFill(val bar: Int?, val fraction: Float)
