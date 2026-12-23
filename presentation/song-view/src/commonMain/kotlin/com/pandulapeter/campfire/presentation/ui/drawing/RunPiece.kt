/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.edit.DrawnRunPlaces
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.drawnRun
import com.pandulapeter.campfire.chordpro.model.runMarks
import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind

/**
 * The [lines] of a run of a section (`groupIntoRuns`) that are one written tab, grid, or block of notation, [run], or a piece of
 * it where a blank line or a comment cut it, the [index]-th, with every stroke on the whole of it ([marks]), whose notes,
 * bars, and lines [numbers] counts through all of its pieces.
 */
@Immutable
data class RunPiece(
    val run: DrawnRun,
    val marks: List<LyricMark>,
    val lines: IntRange,
    val numbers: RunNumbers,
    val index: Int = 0,
) {

    /** The [lines] of [run], a run of a section of [kind], engraved as [tune] where it is one. */
    @Immutable
    data class Place(val run: List<ChordProLine>, val kind: FoldableKind, val tune: AbcTune?, val lines: IntRange = run.indices)
}

/** How what strokes hang from is numbered through a written run cut into [pieces], worked out only once it is drawn on. */
@Immutable
data class RunNumbers(private val pieces: List<RunPiece.Place>) {

    private val music by lazy(LazyThreadSafetyMode.NONE) { startsOf { DrawnRunPlaces.countIn(it.run.subList(it.lines.first, it.lines.last + 1)) } }
    private val lines by lazy(LazyThreadSafetyMode.NONE) { startsOf { it.lines.count() } }

    private inline fun startsOf(count: (RunPiece.Place) -> Int) = pieces.runningFold(0) { start, piece -> start + count(piece) }

    private fun startsOf(anchor: LyricMark.Anchor) = if (anchor == LyricMark.Anchor.LINE) lines else music

    /** The number in the whole run of the [index]-th of [piece]. */
    fun numberOf(piece: Int, anchor: LyricMark.Anchor, index: Int): Int = startsOf(anchor)[piece] + index

    /** Which of [piece] is number [number] of the whole run, its last where the run was cut shorter; null for one of another piece. */
    fun indexIn(piece: Int, anchor: LyricMark.Anchor, number: Int): Int? = startsOf(anchor).let { starts ->
        number.coerceAtMost(starts.last() - 1).takeIf { it in starts[piece] until starts[piece + 1] }?.let { it - starts[piece] }
    }
}

/**
 * The pieces each of these runs of one section holds. One whose start is in another section (a page break inside a tab) is left
 * out, since how many notes stand before it is not known there.
 */
internal fun List<RunPiece.Place>.runPieces(): List<List<RunPiece>> {
    val places = LinkedHashMap<DrawnRun, MutableList<IndexedValue<RunPiece.Place>>>()
    forEachIndexed { index, whole ->
        var start = 0
        while (start < whole.run.size) {
            val run = whole.run[start].drawnRun
            var end = start
            while (end < whole.run.lastIndex && whole.run[end + 1].drawnRun == run) end++
            if (run != null) places.getOrPut(run) { mutableListOf() } += IndexedValue(index, whole.copy(lines = start..end))
            start = end + 1
        }
    }
    val pieces = List(size) { mutableListOf<RunPiece>() }
    places.forEach { (run, indexedPlaces) ->
        val first = indexedPlaces.first().value.let { it.run[it.lines.first] }
        if (!first.startsRun()) return@forEach
        val numbers = RunNumbers(indexedPlaces.map { it.value })
        indexedPlaces.forEachIndexed { index, (whole, place) -> pieces[whole] += RunPiece(run, first.runMarks, place.lines, numbers, index) }
    }
    return pieces
}

private fun ChordProLine.startsRun() = when (this) {
    is ChordProLine.Tab -> !continuesEnvironment
    is ChordProLine.Grid -> line == 0
    else -> true
}
