/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
import com.pandulapeter.campfire.chordpro.tabs.TabEnvironmentSpan
import com.pandulapeter.campfire.chordpro.tabs.TabPlace
import com.pandulapeter.campfire.chordpro.tabs.TabSilence

/**
 * What the tab reader ([ChordProTabPlayback]) plays otherwise than written, for [ChordProProblems] and beside the tab
 * itself ([TabProblem]): a bar whose notes stay silent ([TabSilence]), and a repeat sign played as a plain bar line.
 *
 * Only a tab that plays is marked in the text: one its file names a style for, or one with a bar that plays notes (which
 * the song or its chip then plays). A tab that would play nothing anyway (a sketch, a bar-less run, one whose every bar
 * is spaced unevenly) is a picture to the reader and is never marked, so that a song's demonstrations do not nag.
 * Each stretch is marked on every staff line it stands on, so that a bar is marked as the block it is drawn as.
 */
internal object TabProblems {

    /** Adds the problems of the tabs of [text], each line starting at its offset in [lineStarts], read for [player]. */
    fun addTo(problems: MutableList<ChordProProblem>, text: String, lineStarts: IntArray, player: TabPlayer) {
        val tabs = ChordProTabPlayback.tabsOf(ChordProParser.parseAsWritten(text), player)
        if (tabs.isEmpty()) return
        val spans = TabEnvironmentSpan.spansOf(text).associateBy { it.environment }
        val lines = ChordProLines.splitLines(text)
        // A wide system marks one line at every bar, so whether a line is a staff is read once, not at each mark.
        val isStaff = HashMap<Int, Boolean>()
        tabs.filter(::speaks).forEach { tab ->
            val span = spans[tab.environment] ?: return@forEach
            fun mark(kind: ChordProProblem.Kind, place: TabPlace, staffOnly: Boolean = true) = place.lines.forEach { tabLine ->
                val index = span.lines.getOrNull(tabLine) ?: return@forEach
                val line = lines[index]
                if (staffOnly && !isStaff.getOrPut(index) { ChordProTokens.isStaffLine(line) }) return@forEach
                val last = minOf(place.columns.last, line.length - 1)
                if (place.columns.first <= last) problems += ChordProProblem(kind, lineStarts[index] + place.columns.first..lineStarts[index] + last)
            }
            tab.writtenBars.forEach { bar ->
                bar.silences.forEach { silence ->
                    if (!silence.isOfSystem) {
                        mark(silence.kind, TabPlace(bar.lines, bar.columns))
                    } else if (bar.bar == 0) {
                        val first = bar.lines.first
                        val line = span.lines.getOrNull(first)?.let(lines::get) ?: return@forEach
                        val indent = line.indexOfFirst { !it.isWhitespace() }
                        mark(silence.kind, TabPlace(first..first, indent..line.trimEnd().lastIndex))
                    }
                }
            }
            tab.plainRepeats.forEach { mark(ChordProProblem.Kind.PLAIN_TAB_REPEAT, it, staffOnly = it.lines.first != it.lines.last) }
        }
    }

    /** Whether [tab] plays, or its file asks it to: see [TabProblems]. */
    private fun speaks(tab: PlayableTab) = tab.style != null || tab.writtenBars.any { it.isReadable && it.moments.isNotEmpty() }

    /**
     * Why [tab] is silent, wholly or in part, whether or not its text is marked for it: each kind once, the first met
     * first, with the bars or the systems it is said of.
     */
    fun of(tab: PlayableTab): List<TabProblem> {
        val systems = tab.writtenBars.maxOf { it.system } + 1
        return tab.writtenBars.withIndex().flatMap { (index, bar) -> bar.silences.map { Triple(it, index, bar.system) } }
            .groupBy { (silence) -> silence }
            .map { (silence, found) ->
                val places = found.map { (_, index, system) -> if (silence.isOfSystem) system else index }.distinct()
                val isWhole = places.size == if (silence.isOfSystem) systems else tab.writtenBars.size
                TabProblem(
                    kind = silence.kind,
                    bars = if (isWhole || silence.isOfSystem) emptyList() else places.map { it + 1 },
                    systems = if (isWhole || !silence.isOfSystem) emptyList() else places.map { it + 1 },
                )
            }
    }

    /** Whether this is said of a whole system rather than of one of its bars. */
    private val TabSilence.isOfSystem get() = this != TabSilence.UNEVEN_BAR_LINES && this != TabSilence.SPACING

    private val TabSilence.kind
        get() = when (this) {
            TabSilence.STRING_COUNT -> ChordProProblem.Kind.UNSETTLED_TAB_TUNING
            TabSilence.STRING_NAMES -> ChordProProblem.Kind.UNNAMED_TAB_STRINGS
            TabSilence.NO_BAR_LINES -> ChordProProblem.Kind.TAB_WITHOUT_BAR_LINES
            TabSilence.UNEVEN_BAR_LINES -> ChordProProblem.Kind.UNEVEN_TAB_BAR_LINES
            TabSilence.SPACING -> ChordProProblem.Kind.UNREADABLE_TAB_BAR
        }
}
