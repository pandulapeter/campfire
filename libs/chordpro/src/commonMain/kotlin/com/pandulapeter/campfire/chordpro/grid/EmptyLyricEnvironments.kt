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

import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The explicit lyric environments of a song the parser reads no section of, since they hold no line (a new song's
 * `{start_of_verse}`, a blank line, `{end_of_verse}`): blocks of no line to the Visual pane, the one place a first word can
 * be typed into, while the song drawn for a reader stays as the parser reads it, with no heading of nothing.
 */
internal object EmptyLyricEnvironments {

    /**
     * An environment opened by the start line at [start] and written to [lastLine]: its `{end_of_…}`, else its last line
     * that is neither blank nor a `{tempo}` or `{time}` line. A grid, a tab, or notation inside it, empty since the parser reads a
     * section of one that is not, is part of it. [isClosed] where an end line ended it.
     */
    class Span(val start: Int, val lastLine: Int, val environment: String, val value: String?, val isClosed: Boolean)

    /**
     * Every empty lyric environment among [scanned] (the text's lines, in order) whose start line opens no section of the
     * parser's ([sectionStarts]), in order. One holding a `{chorus}` is left to the recall, a block of its own.
     */
    fun spansOf(scanned: List<ChordProLineScanner.ScannedLine>, sectionStarts: Set<Int>): List<Span> {
        val spans = mutableListOf<Span>()
        var open: ChordProLineScanner.ScannedLine? = null
        var environment = ""
        var last = 0
        var holdsRecall = false
        fun close(end: Int, isClosed: Boolean = false) {
            val start = open ?: return
            if (!holdsRecall) spans += Span(start.index, end, environment, start.directive?.value, isClosed)
            open = null
        }
        for (line in scanned) {
            if (line.isSourceComment) continue
            val lastWritten = line.index + line.writtenLines.size - 1
            val directive = line.directive
            if (directive == null) {
                // A line of words or of notation opens a section of the parser's, so the environment holding it is no empty one.
                if (line.trimmed.isNotEmpty()) open = null
                continue
            }
            if (ChordProDirectives.hasSelectorSuffix(directive.name)) continue
            val started = ChordProEnvironments.startOfEnvironment(directive.name)?.lowercase()
            if (started != null) {
                // A grid, a tab, or notation inside the open environment is no environment of its own, but notation started inside another of them.
                val isRun = started in lineModes || started in ChordProEnvironments.delegateEnvironments && line.environment !in lineModes && !line.isDelegated
                if (open != null && isRun) {
                    last = lastWritten
                    continue
                }
                close(last)
                if (line.index !in sectionStarts && started !in lineModes && started !in ChordProEnvironments.delegateEnvironments) {
                    open = line
                    environment = started
                    last = lastWritten
                    holdsRecall = false
                }
                continue
            }
            val ended = ChordProEnvironments.endOfEnvironment(directive.name)?.lowercase()
            if (ended != null) {
                // The end line of a tab or a grid ends no environment, one that is not open included; notation's only itself while it is open.
                if (open != null && (ended in lineModes || line.isDelegated && ended == line.environment)) {
                    last = lastWritten
                    continue
                }
                close(lastWritten, isClosed = true)
                continue
            }
            if (open != null) {
                if (directive.name == RECALL) holdsRecall = true
                if (ChordProSectionTimings.kindOf(line.raw) == null) last = lastWritten
            }
        }
        close(last)
        return spans
    }

    private val lineModes = setOf(ChordProVocabulary.TAB, ChordProVocabulary.GRID)
    private const val RECALL = "chorus"
}
