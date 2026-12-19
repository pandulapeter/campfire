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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.tuneNotesHeardAt
import com.pandulapeter.campfire.presentation.ui.notation.NotationSystemPaint
import com.pandulapeter.campfire.presentation.ui.notation.drawText
import com.pandulapeter.campfire.presentation.ui.notation.litBarOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * The beat heard of the bar [bar] of [tune], as the staff drawing the tune's piece of [length] characters starting
 * [pieceStart] into its text lights it; where it [isHeld] (a pause), the bar is lit with none of its notes.
 */
@Immutable
data class TuneBeatHeard(
    private val tune: PlayableTune,
    private val bar: Int,
    private val pieceStart: Int,
    private val length: Int,
    val beat: MetronomeBeat,
    val isHeld: Boolean,
) {

    /**
     * Where the piece writes the notes of the bar, or, for a bar with no note of its own (a tie held through it, a rest),
     * those of the nearest bar before it with some: a bar is found on the staff by its notes, and the light staying where
     * the note held was struck keeps what was played dimmed.
     */
    val barNotes: Set<Int>
        get() {
            val sounding = if (tune.notes.any { it.bar == bar }) bar else tune.notes.lastOrNull { it.bar < bar }?.bar
            return tune.notes.filter { it.bar == sounding }.map { it.offset }.inPiece()
        }

    /** Where the piece writes the notes sounding [fraction] of the way through the bar ([tuneNotesHeardAt]). */
    fun notesAt(fraction: Float): Set<Int> {
        val beats = beat.timeSignature.beats
        return tuneNotesHeardAt(tune, bar, fraction, beatEnd = beatEndOf(beat.beatIndex, beats), meterBeats = beats).inPiece()
    }

    private fun Iterable<Int>.inPiece(): Set<Int> = mapNotNullTo(mutableSetOf()) { offset -> (offset - pieceStart).takeIf { it in 0 until length } }
}

/**
 * The beat the song's backing plays now of the tune written as the text it is handed, null while it plays none of it;
 * song details provides it beside [LocalGridBacking], and it reads state, so only what draws a tune reads it.
 */
val LocalTuneNotesHeard = compositionLocalOf<((tune: String) -> TuneBeatHeard?)?> { null }

/**
 * The light on a tune the song's backing plays, as a tab's is ([TabMomentLight]): its bar heard lit behind the staff
 * ([bar]), and the notes sounding drawn in the chord colour ([notes]), each by where the tune's text writes its notes.
 */
@Stable
internal class TuneNoteLight {
    val bar = GridBarLight<Set<Int>>()
    val notes = GridBarLight<Set<Int>>()
}

/**
 * The [TuneNoteLight] of the tune written as [tune] ([LocalTuneNotesHeard]), moving from note to note as a tab's lit
 * moment does: worked out from the beat heard and the tempo ([glideThrough]), so that every note is lit, and not only
 * those on a beat. Null where nothing plays the song's tunes.
 */
@Composable
internal fun rememberTuneNoteLight(tune: String): TuneNoteLight? {
    val heard = LocalTuneNotesHeard.current ?: return null
    val light = remember(heard, tune) { TuneNoteLight() }
    LaunchedEffect(light) {
        val notes = MutableStateFlow<Set<Int>?>(null)
        // A note shorter than the crossfade cuts it short rather than being skipped.
        launch { notes.collectLatest { light.notes.moveTo(it) } }
        launch { snapshotFlow { heard(tune)?.barNotes?.ifEmpty { null } }.collect { light.bar.moveTo(it) } }
        snapshotFlow { heard(tune) }.collectLatest { heardBeat ->
            if (heardBeat == null || heardBeat.isHeld) {
                notes.value = null
            } else {
                glideThrough(heardBeat.beat) { fraction -> notes.value = heardBeat.notesAt(fraction).ifEmpty { null } }
            }
        }
    }
    return light
}

/** The bar [light] lights in [system], in the system's units, from bar line to bar line behind its staves. */
internal fun DrawScope.drawLitBar(system: NotationSystemPaint, light: TuneNoteLight, color: Color) {
    if (system.notes.isEmpty()) return
    val boxes = system.notes.map { it.box }
    light.bar.forEachLit { offsets, alpha ->
        val bar = system.staff.litBarOf(boxes, offsets) ?: return@forEachLit
        drawRoundRect(color = color, topLeft = bar.topLeft, size = bar.size, cornerRadius = CornerRadius(LIT_BAR_CORNER), alpha = alpha)
    }
}

/**
 * The parts of the system at [index] of [systems], a tune's, played as [light] moves through the tune, in the system's
 * units, with how dimmed each is ([playedSpansOf]): a system before the one of the bar lit from its start to its end, its
 * clef and signatures with it, and that one up to the bar lit, from bar line to bar line as its light is. A system drawing no music (a title,
 * words printed after the tune) is never dimmed.
 */
internal fun playedPartsOf(systems: List<NotationSystemPaint>, index: Int, light: TuneNoteLight): List<Pair<Rect, Float>> {
    val system = systems.getOrNull(index)?.takeIf { it.notes.isNotEmpty() } ?: return emptyList()
    val edges = mutableListOf<Pair<Float, Float>>()
    light.bar.forEachLit { offsets, alpha ->
        val litSystem = systems.indexOfFirst { other -> other.notes.any { it.box.offset in offsets } }
        when {
            litSystem > index -> edges += system.width to alpha
            litSystem == index -> system.staff.litBarOf(system.notes.map { it.box }, offsets)?.let { edges += it.left to alpha }
        }
    }
    return playedSpansOf(lineStart = 0f, start = system.staff.musicStart ?: 0f, end = system.width, edges = edges).map { Rect(it.from, 0f, it.to, system.height) to it.dimming }
}

/**
 * The notes [light] lights in [system], drawn in [color] over themselves as a tab's frets are: their heads and what
 * stands by them, their stems, and a tablature's frets. [unitSize] is what its words were laid out at.
 */
internal fun DrawScope.drawLitNotes(system: NotationSystemPaint, unitSize: Float, light: TuneNoteLight, color: Color) = system.notes.forEach { note ->
    // A note held while another voice moves on is in the notes fading in and in those fading out: drawn once, it keeps
    // its light whole.
    var lit = 0f
    light.notes.forEachLit { offsets, offsetsAlpha -> if (note.box.offset in offsets) lit += offsetsAlpha }
    if (lit <= 0f) return@forEach
    val alpha = lit.coerceAtMost(1f)
    drawPath(path = note.outline, color = color, alpha = alpha)
    note.stems.forEach { drawLine(color = color, start = Offset(it.x, it.y), end = Offset(it.x, it.endY), strokeWidth = STEM_WIDTH, alpha = alpha) }
    note.frets.forEach { drawText(it, unitSize, color, alpha) }
}

private const val LIT_BAR_CORNER = 3f

/** abc2svg's stems', in the system's units. */
private const val STEM_WIDTH = 0.7f
