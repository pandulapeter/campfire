/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

/**
 * Where a line of the song stands in the one column the song is set in to be shown by the line, from the [top] of what is
 * written over it (its chords, and its section's name over the first line of one) to the [bottom] of its last row.
 */
internal class AudienceLineSpan(val section: Int, val line: Int, val top: Float, val bottom: Float)

/**
 * Which [lines] are on the screen while one of them is sung: that one, and as many after it as fit in [height], at least
 * the [LEAST_LINES_SHOWN] the song is set for. The last of them is only announced ([announced], how much of it is seen), so that the eye knows
 * where the song goes on without taking it for what is sung.
 */
internal class AudienceLineWindows(private val lines: List<AudienceLineSpan>, private val height: Float, private val announced: Float) {

    /** The lines shown while the one of index [sung] is. */
    fun shownWhile(sung: Int): IntRange {
        var last = sung
        while (last < lines.lastIndex && last - sung < MOST_LINES_SHOWN - 1 && lines[last + 1].bottom - lines[sung].top <= height) last++
        return sung..last
    }

    /** How much of the line of index [line] is seen while the one of index [sung] is. */
    fun alphaOf(line: Int, sung: Int): Float {
        val shown = shownWhile(sung)
        return when {
            line !in shown -> 0f
            line == shown.last && line - sung >= LEAST_LINES_SHOWN - 1 -> announced
            else -> 1f
        }
    }

    /** The most room the lines shown take at any place of the song. */
    val tallest get() = lines.indices.maxOfOrNull { lines[shownWhile(it).last].bottom - lines[it].top } ?: 0f
}

/** The line sung, the one after it, and the one announced. */
internal const val LEAST_LINES_SHOWN = 3

/** More would be a page again. */
private const val MOST_LINES_SHOWN = 5
