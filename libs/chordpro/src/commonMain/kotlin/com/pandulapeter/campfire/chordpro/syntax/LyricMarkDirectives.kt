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
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The directive holding one stroke drawn on the line of lyrics below it
 * (`{x_campfire_mark: tool="pen" color="red" at="12" path="0 -40 12 3"}`), or, with a `note`, a `bar`, or a `line` in place of
 * the `at` ([LyricMark.Anchor]), on the tab, grid, or notation whose start line is right below it, its attributes as
 * [LyricMark] says them. The path is its first point, then each point as a step from the one before, which keeps the numbers
 * short. A stroke along several of what it hangs from also has where it ends (`to="24"`) and how far from the first that was
 * (`span="1530"`), [LyricMark.Reach]; one over several lines of lyrics, how many further down the last of them is (`down="3"`)
 * and how far below the first that was (`drop="840"`), [LyricMark.Fall]. One
 * on a chord's name says so (`row="chords"`), [LyricMark.isOnChord]. All stored values.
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
        val fall = if (anchor == LyricMark.Anchor.CHARACTER) readFall(attributes) else null
        val isOnChord = anchor == LyricMark.Anchor.CHARACTER && fall == null && attributes[ROW] == CHORDS
        return LyricMark(
            tool = tool,
            color = LyricMark.Color.entries.firstOrNull { it.id == attributes[COLOR]?.lowercase() } ?: LyricMark.Color.entries.first(),
            position = readPosition(attributes[anchor.id]) ?: return null,
            path = readPath(attributes[PATH] ?: return null) ?: return null,
            reach = if (fall == null && !isOnChord) readReach(attributes) else null,
            anchor = anchor,
            fall = fall,
            isOnChord = isOnChord,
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
        val row = if (mark.isOnChord) "$ROW=\"$CHORDS\" " else ""
        val fall = mark.fall?.let { "${it.position?.let { to -> "$TO=\"$to\" " }.orEmpty()}$DOWN=\"${it.lines}\" $DROP=\"${it.distance}\" " }.orEmpty()
        return "{${ChordProVocabulary.MARK}: $TOOL=\"${mark.tool.id}\" $COLOR=\"${mark.color.id}\" ${mark.anchor.id}=\"${mark.position}\" $reach$fall$row$PATH=\"${steps.joinToString(" ")}\"}"
    }

    /**
     * The stroke [line] hanging from where [mark] does, everything else it says kept as written, which a later version may
     * have added to: an end this one does not understand too, while one it does is taken out where [mark] has none any more.
     */
    fun withPlaces(line: String, mark: LyricMark): String {
        val value = ChordProDirectives.matchDirective(line.trim())?.value ?: return lineOf(mark)
        val written = read(value)
        val end = if (written?.reach == null) emptyMap() else mapOf(TO to mark.reach?.position, SPAN to mark.reach?.distance)
        val fall = if (written?.fall == null) emptyMap() else mapOf(TO to mark.fall?.position, DOWN to mark.fall?.lines, DROP to mark.fall?.distance)
        val places = mapOf(mark.anchor.id to mark.position) + end + fall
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
        distance = readNumber(attributes[SPAN])?.roundToInt()?.takeIf { it != 0 && abs(it) <= MAX_DISTANCE } ?: return null,
    )

    /** Null where either half of it is missing or says nothing, the stroke then keeping its height. */
    private fun readFall(attributes: Map<String, String>): LyricMark.Fall? = LyricMark.Fall(
        lines = readNumber(attributes[DOWN])?.roundToInt()?.takeIf { it > 0 }?.coerceAtMost(LyricMark.MAX_FALL_LINES) ?: return null,
        distance = readNumber(attributes[DROP])?.roundToInt()?.takeIf { it > 0 && it <= MAX_DISTANCE } ?: return null,
        position = attributes[TO]?.let(::readPosition),
    )

    /** A place among a line's characters or a run's notes, one past any end being as good as that end, and still a number to count on from. */
    private fun readPosition(written: String?) = readNumber(written)?.roundToInt()?.takeIf { it >= 0 }?.coerceAtMost(MAX_DISTANCE.toInt())

    private fun readPath(written: String): List<Int>? {
        val steps = written.split(' ').filter { it.isNotEmpty() }
        if (steps.isEmpty() || steps.size % 2 != 0 || steps.size > MAX_PATH_SIZE) return null
        var x = 0.0
        var y = 0.0
        // Rounded where each point ends up rather than step by step, which would drift along a stroke of many.
        return steps.chunked(2).flatMap { (stepX, stepY) ->
            x = (x + (readNumber(stepX) ?: return null)).coerceIn(-MAX_DISTANCE, MAX_DISTANCE)
            y = (y + (readNumber(stepY) ?: return null)).coerceIn(-MAX_DISTANCE, MAX_DISTANCE)
            listOf(x.roundToInt(), y.roundToInt())
        }
    }

    /** A whole number, or a decimal one as another program may write it: digits around a point alone, which every platform reads alike. */
    private fun readNumber(written: String?): Double? = written?.toIntOrNull()?.toDouble()
        ?: written?.takeIf { '.' in it && it.any(Char::isDigit) && it.trimStart('-', '+').all { character -> character in '0'..'9' || character == '.' } }?.toDoubleOrNull()

    private const val TOOL = "tool"
    private const val COLOR = "color"
    private const val TO = "to"
    private const val SPAN = "span"
    private const val DOWN = "down"
    private const val DROP = "drop"
    private const val ROW = "row"
    private const val CHORDS = "chords"
    private const val PATH = "path"

    private const val MAX_PATH_SIZE = 2 * LyricMark.MAX_POINT_COUNT
    private const val MAX_DISTANCE = 100_000.0
}
