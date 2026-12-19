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
 * The draft ([BackingDraftText]) as two parts: the [style], its styles' lines (every style block's start, track, fill,
 * and end line, [ChordProBacking.styleLineIndicesIn], and the blank lines standing between two of them), and the
 * [chart], every other line (the key, the tempo, the meter, the song's style named, and the grids), each in the draft's
 * order. [join] puts the parts back together where `:libs:chordpro` writes a new style
 * ([ChordProBacking.newStyleLineIndexIn]), so a draft the app wrote splits and joins back unchanged, and one whose styles
 * a hand scattered comes back with them at the top: how a chart taken keeps the draft's styles (`BackingDraftText.withChart`).
 */
class BackingDraftAreas private constructor(
    val style: String,
    val chart: String,
) {

    companion object {

        /** The two parts of [draft]. */
        fun split(draft: String): BackingDraftAreas {
            val lines = draft.split('\n')
            val styleLines = ChordProBacking.styleLineIndicesIn(draft)
            val isStyle = BooleanArray(lines.size) { it in styleLines }
            // A blank run counts as the style's only between two of its lines, so that the blank line under the last
            // style, which parts it from the chart's first section, stays with the chart.
            lines.indices.filter { lines[it].isBlank() && it !in styleLines }.forEach { index ->
                val before = (index - 1 downTo 0).firstOrNull { lines[it].isNotBlank() }
                val after = (index + 1..lines.lastIndex).firstOrNull { lines[it].isNotBlank() }
                if (before in styleLines && after in styleLines) isStyle[index] = true
            }
            return BackingDraftAreas(
                style = lines.indices.filter { isStyle[it] }.joinToString("\n") { lines[it] },
                chart = lines.indices.filter { !isStyle[it] }.joinToString("\n") { lines[it] },
            )
        }

        /**
         * The draft of [style] and [chart]: the chart with the style's lines before the line a new style is written before
         * ([ChordProBacking.newStyleLineIndexIn]); the chart alone where the style is empty.
         */
        fun join(style: String, chart: String): String {
            val chartLines = chart.split('\n')
            val styleLines = if (style.isEmpty()) emptyList() else style.split('\n')
            val index = if (styleLines.isEmpty()) 0 else ChordProBacking.newStyleLineIndexIn(chart).coerceIn(0, chartLines.size)
            return (chartLines.subList(0, index) + styleLines + chartLines.subList(index, chartLines.size)).joinToString("\n")
        }
    }
}
