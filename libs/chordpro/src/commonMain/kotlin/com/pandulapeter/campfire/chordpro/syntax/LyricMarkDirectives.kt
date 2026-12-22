/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.model.LyricMark

/**
 * The directive holding one stroke drawn on the line of lyrics below it
 * (`{x_campfire_mark: tool="pen" color="red" at="12" path="0 -40 12 3"}`), its attributes as [LyricMark] says them. The path
 * is its first point, then each point as a step from the one before, which keeps the numbers short. All stored values.
 */
internal object LyricMarkDirectives {

    /**
     * What [value] says, or null where it says no stroke: no readable path, or a tool this version does not know. A colour
     * it does not know is the first one, since a stroke in another colour still says what it was drawn to say.
     */
    fun read(value: String?): LyricMark? {
        val attributes = ChordProKeyValues.read(value ?: return null, PATH)
        val tool = LyricMark.Tool.entries.firstOrNull { it.id == attributes[TOOL]?.lowercase() } ?: return null
        return LyricMark(
            tool = tool,
            color = LyricMark.Color.entries.firstOrNull { it.id == attributes[COLOR]?.lowercase() } ?: LyricMark.Color.entries.first(),
            position = attributes[AT]?.toIntOrNull()?.takeIf { it >= 0 } ?: return null,
            path = readPath(attributes[PATH] ?: return null) ?: return null,
        )
    }

    fun lineOf(mark: LyricMark): String {
        var x = 0
        var y = 0
        val steps = mark.path.chunked(2).flatMap { (pointX, pointY) ->
            listOf(pointX - x, pointY - y).also {
                x = pointX
                y = pointY
            }
        }
        return "{${ChordProVocabulary.MARK}: $TOOL=\"${mark.tool.id}\" $COLOR=\"${mark.color.id}\" $AT=\"${mark.position}\" $PATH=\"${steps.joinToString(" ")}\"}"
    }

    private fun readPath(written: String): List<Int>? {
        val steps = written.split(' ').filter { it.isNotEmpty() }
        if (steps.isEmpty() || steps.size % 2 != 0 || steps.size > MAX_PATH_SIZE) return null
        var x = 0
        var y = 0
        return steps.chunked(2).flatMap { (stepX, stepY) ->
            x = (x + (stepX.toIntOrNull() ?: return null)).coerceIn(-MAX_DISTANCE, MAX_DISTANCE)
            y = (y + (stepY.toIntOrNull() ?: return null)).coerceIn(-MAX_DISTANCE, MAX_DISTANCE)
            listOf(x, y)
        }
    }

    private const val TOOL = "tool"
    private const val COLOR = "color"
    private const val AT = "at"
    private const val PATH = "path"

    /** More than any stroke the app writes, so that a damaged file cannot make a page draw forever. */
    private const val MAX_PATH_SIZE = 4_000
    private const val MAX_DISTANCE = 100_000
}
