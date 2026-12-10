/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking

/**
 * The draft ([BackingDraftText]) as the Text view's two areas: the [groove], its grooves' lines (every groove block's
 * start, track, fill, and end line, [ChordProBacking.grooveLineIndicesIn], and the blank lines standing
 * between two of them), and the [chart], every other line (the key, the tempo, the meter, the song's groove named, and the
 * grids), each in the draft's order. The stored draft stays one text; [join] puts the areas back together where
 * `:libs:chordpro` writes a new groove ([ChordProBacking.newGrooveLineIndexIn]), so a draft the app wrote splits and joins
 * back unchanged, and one whose grooves a hand scattered comes back with them at the top.
 *
 * Lines are split at `\n` alone: the field never holds another break, and a `\r` would only make the line mapping
 * ([rangeIn]) light a wrong place, never lose a line.
 */
class BackingDraftAreas private constructor(
    val groove: String,
    val chart: String,
    private val areaOfLine: List<Area>,
    private val indexInArea: IntArray,
    private val draftLineStarts: IntArray,
    private val grooveLineStarts: IntArray,
    private val chartLineStarts: IntArray,
    private val grooveDraftLines: IntArray,
    private val chartDraftLines: IntArray,
) {

    enum class Area { GROOVE, CHART }

    fun textOf(area: Area) = when (area) {
        Area.GROOVE -> groove
        Area.CHART -> chart
    }

    /**
     * [range], a range of the split draft, as a range of [area]'s text, or null where it does not start and end in that
     * area: the playhead and the problems, read in the settled draft, drawn in the area that holds them.
     */
    fun rangeIn(area: Area, range: IntRange): IntRange? {
        val first = offsetIn(area, range.first) ?: return null
        if (range.isEmpty()) return first until first
        val last = offsetIn(area, range.last) ?: return null
        return if (last < first) null else first..last
    }

    /**
     * The draft's offset of [offset] in [area]'s text, the inverse of [rangeIn]: the column it stands at in the area's line
     * holding it, in the draft's line that area line came from. The draft's start where the area holds no line: the Text
     * view's Shortcuts rows read the whole draft with the caret of the field that last held it.
     */
    fun offsetInDraft(area: Area, offset: Int): Int {
        val starts = if (area == Area.GROOVE) grooveLineStarts else chartLineStarts
        if (starts.isEmpty()) return 0
        val line = lineAt(starts, offset.coerceAtLeast(0))
        val draftLine = (if (area == Area.GROOVE) grooveDraftLines else chartDraftLines)[line]
        return draftLineStarts[draftLine] + (offset - starts[line]).coerceAtLeast(0)
    }

    private fun offsetIn(area: Area, offset: Int): Int? {
        if (offset < 0) return null
        val line = lineAt(draftLineStarts, offset)
        if (areaOfLine[line] != area) return null
        val starts = if (area == Area.GROOVE) grooveLineStarts else chartLineStarts
        return starts[indexInArea[line]] + (offset - draftLineStarts[line])
    }

    /** The line of [lineStarts] holding [offset], the last one whose start is not after it. */
    private fun lineAt(lineStarts: IntArray, offset: Int): Int {
        var low = 0
        var high = lineStarts.lastIndex
        while (low < high) {
            val middle = (low + high + 1) / 2
            if (lineStarts[middle] <= offset) low = middle else high = middle - 1
        }
        return low
    }

    companion object {

        /** The two areas of [draft], with where each of its lines went. */
        fun split(draft: String): BackingDraftAreas {
            val lines = draft.split('\n')
            val grooveLines = ChordProBacking.grooveLineIndicesIn(draft)
            val isGroove = BooleanArray(lines.size) { it in grooveLines }
            // A blank run counts as the groove's only between two of its lines, so that the blank line under the last
            // groove, which parts it from the chart's first section, stays with the chart.
            lines.indices.filter { lines[it].isBlank() && it !in grooveLines }.forEach { index ->
                val before = (index - 1 downTo 0).firstOrNull { lines[it].isNotBlank() }
                val after = (index + 1..lines.lastIndex).firstOrNull { lines[it].isNotBlank() }
                if (before in grooveLines && after in grooveLines) isGroove[index] = true
            }
            val areaOfLine = lines.indices.map { if (isGroove[it]) Area.GROOVE else Area.CHART }
            val grooveText = lines.filterIndexed { index, _ -> isGroove[index] }
            val chartText = lines.filterIndexed { index, _ -> !isGroove[index] }
            var grooveCount = 0
            var chartCount = 0
            val indexInArea = IntArray(lines.size) { if (isGroove[it]) grooveCount++ else chartCount++ }
            return BackingDraftAreas(
                groove = grooveText.joinToString("\n"),
                chart = chartText.joinToString("\n"),
                areaOfLine = areaOfLine,
                indexInArea = indexInArea,
                draftLineStarts = lineStartsOf(lines),
                grooveLineStarts = lineStartsOf(grooveText),
                chartLineStarts = lineStartsOf(chartText),
                grooveDraftLines = lines.indices.filter { isGroove[it] }.toIntArray(),
                chartDraftLines = lines.indices.filter { !isGroove[it] }.toIntArray(),
            )
        }

        /**
         * The draft of the areas [groove] and [chart]: the chart with the groove's lines, as they are, before the line a
         * new groove is written before ([ChordProBacking.newGrooveLineIndexIn]); the chart alone where the groove is empty.
         */
        fun join(groove: String, chart: String): String {
            if (groove.isEmpty()) return chart
            val lines = chart.split('\n')
            val index = ChordProBacking.newGrooveLineIndexIn(chart).coerceIn(0, lines.size)
            return (lines.subList(0, index) + groove + lines.subList(index, lines.size)).joinToString("\n")
        }

        private fun lineStartsOf(lines: List<String>): IntArray {
            var start = 0
            return IntArray(lines.size) { index -> start.also { start += lines[index].length + 1 } }
        }
    }
}
