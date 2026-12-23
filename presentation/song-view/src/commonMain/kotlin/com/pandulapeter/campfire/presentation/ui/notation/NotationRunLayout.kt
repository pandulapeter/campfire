/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import com.pandulapeter.campfire.chordpro.edit.DrawnRunPlaces
import com.pandulapeter.campfire.presentation.ui.drawing.PiecePlaces
import com.pandulapeter.campfire.presentation.ui.drawing.RunLayout
import com.pandulapeter.campfire.presentation.ui.drawing.RunPlace
import com.pandulapeter.campfire.presentation.ui.drawing.RunRow
import kotlin.math.abs

/** A system of a tune as strokes on it see it, in its own units: a page's, or a printed one's. */
internal class NotationRunSystem(val width: Float, val height: Float, val notes: List<NotationNoteBox>, val staff: NotationStaff)

internal val NotationSystemPaint.asRunSystem get() = NotationRunSystem(width, height, notes.map { it.box }, staff)

internal val NotationSystem.asRunSystem get() = NotationRunSystem(width, height, notes, staff)

/**
 * Where the notes of [tune] stand, engraved as [systems] drawn one under the other from [left], [scale] to their unit: each by
 * its number in the tune's text, whichever parts of it are shown. One engraved twice (on a staff and on the tablature under
 * it) is the first of the two. A tune drawn with no note is drawn on by its first line.
 */
internal fun notationRunLayout(tune: String, systems: List<NotationRunSystem>, scale: Float, left: Float): RunLayout {
    val starts = DrawnRunPlaces.tuneNotesOf(tune)
    val heights = systems.map { it.height * scale }
    val tops = heights.runningFold(0f, Float::plus)
    val notes = HashMap<Int, RunPlace>()
    val rows = systems.flatMapIndexed { index, system ->
        fun yOf(y: Float) = tops[index] + y * scale
        val staves = system.staves()
        val rows = staves.mapIndexed { lane, staff ->
            RunRow(left = left + (system.staff.musicStart ?: 0f) * scale, right = left + system.width * scale, top = yOf(staff.start), bottom = yOf(staff.endInclusive), lane = lane)
        }
        system.notes.sortedBy { it.top }.forEach { box ->
            // A box starts at its note, or at what is written before it: an accidental.
            val number = starts.binarySearch(box.offset).let { if (it >= 0) it else -it - 1 }
            val y = (box.top + box.bottom) / 2
            val lane = staves.indices.minByOrNull { abs(y - y.coerceIn(staves[it])) } ?: return@forEach
            if (number < starts.size && number !in notes) notes[number] = RunPlace(x = left + (box.left + box.right) / 2 * scale, y = yOf(y), row = rows[lane])
        }
        rows
    }
    val line = if (notes.isEmpty() && systems.isNotEmpty()) mapOf(0 to RunPlace(x = left, y = heights.first() / 2)) else emptyMap()
    return RunLayout(blockHeights = heights, rows = rows, pieces = listOf(PiecePlaces(music = notes, lines = line)))
}

/** The staves of the system from its first down, by its bar lines; one as tall as its notes where it has none. */
private fun NotationRunSystem.staves(): List<ClosedFloatingPointRange<Float>> {
    if (notes.isEmpty()) return emptyList()
    val staves = mutableListOf<ClosedFloatingPointRange<Float>>()
    staff.barLines.map { minOf(it.y, it.endY)..maxOf(it.y, it.endY) }.sortedBy { it.start }.forEach { line ->
        val last = staves.lastOrNull()
        if (last == null || line.start >= last.endInclusive) staves += line else if (line.endInclusive > last.endInclusive) staves[staves.lastIndex] = last.start..line.endInclusive
    }
    return staves.ifEmpty { listOf(notes.minOf { it.top }..notes.maxOf { it.bottom }) }
}
