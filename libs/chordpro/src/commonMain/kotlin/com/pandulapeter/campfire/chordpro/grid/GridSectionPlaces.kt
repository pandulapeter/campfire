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

import com.pandulapeter.campfire.chordpro.edit.LyricMarkLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Where a new section of a chart goes in a text, so that it stands on its own rather than inside another section. A
 * grid is a way of writing lines, not a section of its own: the parser opens one inside whatever section (a chorus, a
 * verse) is running, and that section goes on after its `{end_of_grid}` until its own end, the next section's start, or
 * the text's end. Tablature and the environments handed to another program are read the same way.
 */
internal object GridSectionPlaces {

    /**
     * Where a section added after the grid [span] goes: the line after it, or, where it stands inside a section, after
     * that section's end, before the next section's start where it was left open; at the text's end, after an end
     * written for it ([Place.closing]), where nothing closes it before then.
     */
    fun after(text: String, span: GridEnvironmentSpan): Place {
        var running: String? = null
        var enclosing: String? = null
        for (line in ChordProLineScanner.read(text)) {
            val (start, end) = environmentsOf(line) ?: continue
            when {
                line.index < span.start -> when {
                    start != null && start.isSection() -> running = start
                    end != null && end.isSection() -> running = null
                }
                line.index == span.start -> enclosing = running ?: return Place(span.end + 1, closing = null)
                // An `{end_of_chorus}` may close the grid itself, which is then the end of both.
                line.index < span.end -> Unit
                end != null && end.isSection() -> return Place(line.index + line.writtenLines.size, closing = null)
                start != null && start.isSection() -> return Place(line.index, closing = null)
            }
        }
        return Place(ChordProLines.splitLines(text).size, closing = enclosing?.let { "{${ChordProEnvironments.END_OF_PREFIX}$it}" })
    }

    /**
     * Where something inserted before the line [line] goes: there, or before the start of the environment that line
     * stands in, a section's where it stands in one, and of every one left open before that, so that nothing inserted
     * ever lands inside a section or a grid.
     */
    fun before(text: String, line: Int): Int = before(text, listOf(line)).single()

    /** [before] for each of [lines] (in order), the text read once for all of them. */
    fun before(text: String, lines: List<Int>): List<Int> {
        val places = mutableListOf<Int>()
        var sectionStart: Int? = null
        var blockStart: Int? = null
        val written = ChordProLines.splitLines(text)
        for (scanned in ChordProLineScanner.read(written)) {
            while (places.size < lines.size && scanned.index >= lines[places.size]) places += sectionStart ?: blockStart ?: lines[places.size]
            if (places.size == lines.size) break
            val (start, end) = environmentsOf(scanned) ?: continue
            when {
                // What was left open above runs up to this line, so a place before the line would still be inside it.
                start != null && start.isSection() -> {
                    sectionStart = sectionStart ?: blockStart ?: scanned.index
                    blockStart = null
                }
                start != null -> blockStart = blockStart ?: LyricMarkLines.startOf(written, scanned.index)
                end != null && end.isSection() -> {
                    sectionStart = null
                    blockStart = null
                }
                end != null -> blockStart = null
            }
        }
        while (places.size < lines.size) places += sectionStart ?: blockStart ?: lines[places.size]
        return places
    }

    /** A place in a text: the line to insert at, and the end of an environment never closed to write there first. */
    class Place(val line: Int, val closing: String?)

    /** The environment [line] starts and the one it ends, lowercase, or null where it is no directive the parser reads. */
    private fun environmentsOf(line: ChordProLineScanner.ScannedLine): Pair<String?, String?>? {
        if (line.isSourceComment) return null
        val directive = line.directive ?: return null
        if (ChordProDirectives.hasSelectorSuffix(directive.name)) return null
        return ChordProEnvironments.startOfEnvironment(directive.name)?.lowercase() to ChordProEnvironments.endOfEnvironment(directive.name)?.lowercase()
    }

    /** Whether this environment is a section of the song rather than a way of writing lines inside one. */
    private fun String.isSection() =
        this != ChordProVocabulary.GRID && this != ChordProVocabulary.TAB && this !in ChordProEnvironments.delegateEnvironments
}
