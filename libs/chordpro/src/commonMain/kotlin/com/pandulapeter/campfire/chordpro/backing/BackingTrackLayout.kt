/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens

/**
 * Where each part of a track directive's value is written, every range an index range of that value: the words of the
 * track's [name], its [instrument], the colon ending its header ([headerEnd]), either the [strum] word or the
 * [bars] of its steps and the `|` between them ([barLines]), and the `;` opening the track's attributes ([attributes]),
 * after which nothing is a step. It is read by the rules of [BackingTrackLines.read], so that
 * the highlighter and the problems mark exactly the steps the player hears.
 */
internal class BackingTrackLayout(
    val name: List<IntRange>,
    val instrument: IntRange,
    val headerEnd: Int,
    val strum: IntRange?,
    val bars: List<List<Step>>,
    val barLines: List<Int>,
    val attributes: Int?,
) {

    /** One step as written: its [range] in the value and what it is. */
    class Step(val range: IntRange, val step: BackingStep)

    companion object {

        private const val HEADER_END = ':'
        private const val BAR = '|'
        private const val STRUM = "strum"
        private const val COMMENT = '#'
        private const val ATTRIBUTES = ';'
        private const val GROUP_OPEN = '('
        private const val GROUP_CLOSE = ')'

        /** The layout of the track directive [value], or null where it writes no track. */
        fun of(value: String): BackingTrackLayout? {
            if (value.trimStart().startsWith(COMMENT)) return null
            val headerEnd = value.indexOf(HEADER_END).takeIf { it >= 0 } ?: return null
            val header = ChordProTokens.words(value.substring(0, headerEnd))
            val instrument = header.lastOrNull() ?: return null
            val attributes = value.indexOf(ATTRIBUTES, headerEnd + 1).takeIf { it >= 0 }
            val stepsEnd = attributes ?: value.length
            val stepsText = value.substring(headerEnd + 1, stepsEnd)
            val stepsStart = headerEnd + 1 + stepsText.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            val isStrum = stepsText.trim().equals(STRUM, ignoreCase = true)
            val bars = mutableListOf<List<Step>>()
            val barLines = mutableListOf<Int>()
            if (!isStrum) {
                var bar = mutableListOf<Step>()
                var index = headerEnd + 1
                while (index < stepsEnd) {
                    val character = value[index]
                    when {
                        character == BAR -> {
                            barLines += index
                            if (bar.isNotEmpty()) bars += bar
                            bar = mutableListOf()
                            index++
                        }
                        character.isWhitespace() -> index++
                        character == GROUP_OPEN -> {
                            // A group is one step whatever stands inside it, up to its matching close or the steps' end.
                            val start = index
                            var depth = 0
                            while (index < stepsEnd) {
                                if (value[index] == GROUP_OPEN) depth++
                                if (value[index] == GROUP_CLOSE && --depth == 0) break
                                index++
                            }
                            index = (index + 1).coerceAtMost(stepsEnd)
                            val group = value.substring(start, index).trimEnd()
                            bar += Step(start until start + group.length, BackingTrackLines.stepOf(group))
                        }
                        else -> {
                            val start = index
                            while (index < stepsEnd && value[index] != BAR && !value[index].isWhitespace()) index++
                            bar += Step(start until index, BackingTrackLines.stepOf(value.substring(start, index)))
                        }
                    }
                }
                if (bar.isNotEmpty()) bars += bar
            }
            return BackingTrackLayout(
                name = header.dropLast(1).map { it.range },
                instrument = instrument.range,
                headerEnd = headerEnd,
                strum = if (isStrum) stepsStart until stepsStart + STRUM.length else null,
                bars = bars,
                barLines = barLines,
                attributes = attributes,
            )
        }
    }
}
