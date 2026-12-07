/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.model.GridToken

/**
 * The strokes a strum row gives the bars of the chord line above it. A strum bar starts on the chord bar it stands
 * under, or where the one before it ran out, if that is further on; where it holds more cells than that bar, the surplus
 * runs on into the next bars of the line cell for cell, which is how a row written without bar lines (`|s`) or one bar
 * line for two chord bars is read. No stroke is ever past the end of its bar, and strokes past the line's last bar are
 * dropped.
 */
internal object GridStrumRows {

    /**
     * The strokes of each bar of [chordLine] from [strumRow], null for a bar no strum bar reaches, a bar holding
     * [capacities] cells each.
     */
    fun strokesOf(chordLine: GridWrittenLine, strumRow: GridWrittenLine, capacities: List<Int>): List<List<GridPlayedStroke>?> {
        val strokes = MutableList<MutableList<GridPlayedStroke>?>(chordLine.bars.size) { null }
        var cursorBar = 0
        var cursorCell = 0
        strumRow.bars.forEachIndexed { index, strumBar ->
            var bar = index
            var cell = 0
            if (cursorBar > index || (cursorBar == index && cursorCell > 0)) {
                bar = cursorBar
                cell = cursorCell
            }
            for (token in strumBar.cells) {
                while (bar < capacities.size && cell >= capacities[bar]) {
                    bar++
                    cell = 0
                }
                if (bar >= capacities.size) break
                val played = strokes[bar] ?: mutableListOf<GridPlayedStroke>().also { strokes[bar] = it }
                if (token is GridToken.Strum) token.strokes.forEachIndexed { part, stroke ->
                    if (stroke != null) played += GridPlayedStroke(cell + part.toDouble() / token.strokes.size, stroke, 1.0 / token.strokes.size)
                }
                cell++
            }
            if (bar < capacities.size && strokes[bar] == null) strokes[bar] = mutableListOf()
            cursorBar = bar
            cursorCell = cell
        }
        return strokes
    }
}
