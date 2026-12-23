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
 * (`{x_campfire_mark: tool="pen" color="red" at="12" path="0 -40 12 3"}`), or, with a `note`, a `bar`, or a `line` in place of
 * the `at` ([LyricMark.Anchor]), on the tab, grid, or notation whose start line is right below it, its attributes as
 * [LyricMark] says them. The path is its first point, then each point as a step from the one before, which keeps the numbers
 * short. A stroke along several of what it hangs from also has where it ends (`to="24"`) and how far from the first that was
 * (`span="1530"`), [LyricMark.Reach]. All stored values.
 */
internal object LyricMarkDirectives {

    /**
     * What [value] says, or null where it says no stroke: no readable path, a tool this version does not know, or nothing it
     * knows to hang from. A colour it does not know is the first one, since a stroke in another colour still says what it was
     * drawn to say.
     */
    fun read(value: String?): LyricMark? {
        val attributes = ChordProKeyValues.read(value ?: return null, PATH).mapKeys { it.key.lowercase() }
        val tool = LyricMark.Tool.entries.firstOrNull { it.id == attributes[TOOL]?.lowercase() } ?: return null
        val anchor = LyricMark.Anchor.entries.firstOrNull { attributes[it.id] != null } ?: return null
        return LyricMark(
            tool = tool,
            color = LyricMark.Color.entries.firstOrNull { it.id == attributes[COLOR]?.lowercase() } ?: LyricMark.Color.entries.first(),
            position = readPosition(attributes[anchor.id]) ?: return null,
            path = readPath(attributes[PATH] ?: return null) ?: return null,
            reach = readReach(attributes),
            anchor = anchor,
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
        val reach = mark.reach?.let { "$TO=\"${it.position}\" $SPAN=\"${it.distance}\" " }.orEmpty()
        return "{${ChordProVocabulary.MARK}: $TOOL=\"${mark.tool.id}\" $COLOR=\"${mark.color.id}\" ${mark.anchor.id}=\"${mark.position}\" $reach$PATH=\"${steps.joinToString(" ")}\"}"
    }

    /** The stroke [line] hanging from where [mark] does, everything else it says kept as written, which a later version may have added to. */
    fun withPlaces(line: String, mark: LyricMark): String {
        val places = mapOf(mark.anchor.id to mark.position, TO to mark.reach?.position, SPAN to mark.reach?.distance)
        val value = ChordProDirectives.matchDirective(line.trim())?.value ?: return lineOf(mark)
        val start = line.lastIndexOf(value)
        return ChordProKeyValues.wordsOf(value).orEmpty().filter { it.key.lowercase() in places }.asReversed().fold(line) { edited, word ->
            val place = places[word.key.lowercase()]
            val range = start + word.range.first..start + word.range.last
            if (place != null) edited.replaceRange(range, "${word.key}=\"$place\"") else edited.removeRange(range.first, edited.indexOfFirstFrom(range.last + 1) { !it.isWhitespace() })
        }
    }

    private inline fun String.indexOfFirstFrom(from: Int, predicate: (Char) -> Boolean): Int {
        var index = from
        while (index < length && !predicate(this[index])) index++
        return index
    }

    /** Null where either half of it is missing or says nothing, the stroke then keeping its shape. */
    private fun readReach(attributes: Map<String, String>): LyricMark.Reach? = LyricMark.Reach(
        position = readPosition(attributes[TO]) ?: return null,
        distance = attributes[SPAN]?.toIntOrNull()?.takeIf { it != 0 && it in -MAX_DISTANCE..MAX_DISTANCE } ?: return null,
    )

    /** A place among a line's characters or a run's notes, one past any end being as good as that end, and still a number to count on from. */
    private fun readPosition(written: String?) = written?.toIntOrNull()?.takeIf { it >= 0 }?.coerceAtMost(MAX_DISTANCE)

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
    private const val TO = "to"
    private const val SPAN = "span"
    private const val PATH = "path"

    private const val MAX_PATH_SIZE = 2 * LyricMark.MAX_POINT_COUNT
    private const val MAX_DISTANCE = 100_000
}
