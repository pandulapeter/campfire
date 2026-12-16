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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.tuneNotesHeardAt
import com.pandulapeter.campfire.presentation.ui.notation.NotationSystemPaint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The beat heard of the bar [bar] of [tune], as the staff drawing the tune's piece of [length] characters starting
 * [pieceStart] into its text lights it.
 */
@Immutable
data class TuneBeatHeard(
    private val tune: PlayableTune,
    private val bar: Int,
    private val pieceStart: Int,
    private val length: Int,
    val beat: MetronomeBeat,
) {

    /** Where the piece writes the notes sounding [fraction] of the way through the bar ([tuneNotesHeardAt]). */
    fun notesAt(fraction: Float): Set<Int> {
        val beats = beat.timeSignature.beats
        return tuneNotesHeardAt(tune, bar, fraction, beatEnd = beatEndOf(beat.beatIndex, beats), meterBeats = beats)
            .mapNotNullTo(mutableSetOf()) { offset -> (offset - pieceStart).takeIf { it in 0 until length } }
    }
}

/**
 * The beat the song's backing plays now of the tune written as the text it is handed, null while it plays none of it;
 * song details provides it beside [LocalGridBacking], and it reads state, so only what draws a tune reads it.
 */
val LocalTuneNotesHeard = compositionLocalOf<((tune: String) -> TuneBeatHeard?)?> { null }

/**
 * The light on the notes heard of the tune written as [tune] ([LocalTuneNotesHeard]), moving from note to note as a
 * tab's lit moment does: worked out from the beat heard and the tempo ([glideThrough]), so that every note is lit, and not
 * only those on a beat. Null where nothing plays the song's tunes.
 */
@Composable
internal fun rememberTuneNoteLight(tune: String): GridBarLight<Set<Int>>? {
    val heard = LocalTuneNotesHeard.current ?: return null
    val light = remember(heard, tune) { GridBarLight<Set<Int>>() }
    LaunchedEffect(light) {
        val notes = MutableStateFlow<Set<Int>?>(null)
        // A note shorter than the crossfade cuts it short rather than being skipped.
        launch { notes.collectLatest { light.moveTo(it) } }
        snapshotFlow { heard(tune) }.collectLatest { heardBeat ->
            if (heardBeat == null) {
                notes.value = null
            } else {
                glideThrough(heardBeat.beat) { fraction -> notes.value = heardBeat.notesAt(fraction).ifEmpty { null } }
            }
        }
    }
    return light
}

/** The notes [light] lights in [system], drawn from [top] at [scale] pixels to its unit, behind its heads and stems. */
internal fun DrawScope.drawLitNotes(system: NotationSystemPaint, top: Float, scale: Float, light: GridBarLight<Set<Int>>, color: Color) {
    if (system.notes.isEmpty()) return
    system.notes.forEach { box ->
        // A note held while another voice moves on is in the notes fading in and in those fading out: drawn once, it keeps
        // its light whole.
        var alpha = 0f
        light.forEachLit { offsets, offsetsAlpha -> if (box.offset in offsets) alpha += offsetsAlpha }
        if (alpha <= 0f) return@forEach
        drawRoundRect(
            color = color,
            topLeft = Offset(box.left * scale, top + box.top * scale),
            size = Size((box.right - box.left) * scale, (box.bottom - box.top) * scale),
            cornerRadius = CornerRadius(LIT_NOTE_CORNER * scale),
            alpha = alpha.coerceAtMost(1f),
        )
    }
}

private const val LIT_NOTE_CORNER = 3f
