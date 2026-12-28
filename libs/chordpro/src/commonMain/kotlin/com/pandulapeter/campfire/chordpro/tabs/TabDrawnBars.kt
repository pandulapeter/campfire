/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.tabs.TabSystemBars.lastAtMost

/**
 * One bar of a run of tab lines as it is drawn, found as [ChordProTabPlayback] finds a bar heard: the [bar]th of the
 * [system]th system holding a staff in the run, on its [staff] lines (indices among the run's lines), between its bar
 * lines at [columns], with a note starting at each of [moments] (columns, in order).
 *
 * A run drawn for a reader is moved to their strings, which widens a column and may change a string's line, but keeps
 * every bar line and every moment in order: the bar heard *k* of a system is the bar drawn *k*, and the *i*th column its
 * moments start at ([TabMoment.columns], one after another) the moment drawn *i*, wherever each is drawn. The fret numbers
 * of a chord aligned to the right are therefore not one moment here: a move may leave them sharing no column (`10` over
 * `-8` down to `8-` over `-6`), and the strokes drawn on a tab are kept by the numbers of these moments.
 */
public data class TabDrawnBar(
    val system: Int,
    val bar: Int,
    val staff: List<Int>,
    val columns: IntRange,
    val moments: List<Int>,
)

/** Where a drawn run's bars stand ([TabDrawnBar]), for lighting the bar and the moment a backing plays. */
public object TabDrawnBars {

    /** Every bar of [lines], one run of tab lines, in order: its systems' in turn, each system's from its first bar. */
    public fun of(lines: List<String>): List<TabDrawnBar> {
        val isStaffLine = lines.map(ChordProTokens::isStaffLine)
        val systems = ChordProTabWrapper.systems(lines, isStaffLine).map { range -> range.filter { isStaffLine[it] } }.filter { it.isNotEmpty() }
        return systems.flatMapIndexed { system, staff ->
            val prefixes = staff.map { ChordProStaffNames.staffPrefix(lines[it]) }
            val texts = staff.map { lines[it] }
            val start = prefixes.maxOf { it.bodyStart }
            val (spans, _) = TabSystemBars.spansOf(texts, start)
            val moments = spans.map { mutableSetOf<Int>() }
            texts.forEachIndexed { string, text ->
                ChordProTabTransposer.fretRanges(text, start = maxOf(start, prefixes[string].bodyStart)).forEach { range ->
                    val bar = spans.lastAtMost(range.first) { it.first }
                    if (bar >= 0 && range.first <= spans[bar].last) moments[bar] += range.first
                }
            }
            spans.mapIndexed { bar, span -> TabDrawnBar(system, bar, staff, span.first..span.last, moments[bar].sorted()) }
        }
    }
}
