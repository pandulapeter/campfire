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

/**
 * What the tab reader ([ChordProTabPlayback]) plays otherwise than written, for [ChordProProblems]: a bar whose columns
 * do not say when its notes play, a system no instrument's tuning settles, and a repeat sign played as a plain bar line.
 *
 * Only a tab that plays says so: one its file plays at its place or names a style for, or one with a bar that plays
 * notes (which its chip then plays). A tab that would play nothing anyway (a sketch, a bar-less run, one whose every bar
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
        tabs.filter(::speaks).forEach { tab ->
            val span = spans[tab.environment] ?: return@forEach
            fun mark(kind: ChordProProblem.Kind, place: TabPlace, staffOnly: Boolean = true) = place.lines.forEach { tabLine ->
                val index = span.lines.getOrNull(tabLine) ?: return@forEach
                val line = lines[index]
                if (staffOnly && !ChordProTokens.isStaffLine(line)) return@forEach
                val last = minOf(place.columns.last, line.length - 1)
                if (place.columns.first <= last) problems += ChordProProblem(kind, lineStarts[index] + place.columns.first..lineStarts[index] + last)
            }
            tab.writtenBars.filter { !it.isReadable }.forEach { mark(ChordProProblem.Kind.UNREADABLE_TAB_BAR, TabPlace(it.lines, it.columns)) }
            tab.writtenBars.filter { it.tuning == null }.distinctBy { it.system }.forEach { bar ->
                val first = bar.lines.first
                val line = span.lines.getOrNull(first)?.let(lines::get) ?: return@forEach
                val indent = line.indexOfFirst { !it.isWhitespace() }
                mark(ChordProProblem.Kind.UNSETTLED_TAB_TUNING, TabPlace(first..first, indent..line.trimEnd().lastIndex))
            }
            tab.plainRepeats.forEach { mark(ChordProProblem.Kind.PLAIN_TAB_REPEAT, it, staffOnly = it.lines.first != it.lines.last) }
        }
    }

    /** Whether [tab] plays, or its file asks it to: see [TabProblems]. */
    private fun speaks(tab: PlayableTab) = tab.isPlayed || tab.style != null || tab.writtenBars.any { it.isReadable && it.moments.isNotEmpty() }
}
