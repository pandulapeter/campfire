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
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.drawnRun
import com.pandulapeter.campfire.chordpro.model.runMarks
import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind

/**
 * The [lines] of a run of a section (`groupIntoRuns`) that are one written tab, grid, or block of notation, [run], or a piece of
 * it where a blank line or a comment cut it, with every stroke on the whole of it ([marks]). A stroke's height is counted
 * from the top of the first piece on, through the pieces [before] this one.
 */
@Immutable
data class RunPiece(
    val run: DrawnRun,
    val marks: List<LyricMark>,
    val lines: IntRange,
    val before: List<Place> = emptyList(),
    val isLast: Boolean = true,
) {

    /** The [lines] of [run], a run of a section of [kind], engraved as [tune] where it is one. */
    @Immutable
    data class Place(val run: List<ChordProLine>, val kind: FoldableKind, val tune: AbcTune?, val lines: IntRange = run.indices)
}

/**
 * The pieces each of these runs of one section holds. One whose start is in another section (a page break inside a tab) is left
 * out, since how far from its top it stands is not known there.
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
        val itsPlaces = indexedPlaces.map { it.value }
        val first = itsPlaces.first().let { it.run[it.lines.first] }
        if (!first.startsRun()) return@forEach
        indexedPlaces.forEachIndexed { index, (whole, place) ->
            // A view, since a tab of many blank lines has as many pieces.
            pieces[whole] += RunPiece(run, first.runMarks, place.lines, before = itsPlaces.subList(0, index), isLast = index == itsPlaces.lastIndex)
        }
    }
    return pieces
}

private fun ChordProLine.startsRun() = when (this) {
    is ChordProLine.Tab -> !continuesEnvironment
    is ChordProLine.Grid -> line == 0
    else -> true
}
