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

import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Whether a song's block is closed by a line of its own, and the line that closes one left open, which the next start line
 * or the end of the text ended until an edit put something else after it.
 */
internal object BlockEndings {

    /**
     * The `{end_of_…}` that ends [block] where it was left open, so that what is put after it is read as itself: that of its
     * own environment, or of the tab or grid a part with none ends in. Null where nothing is open after it.
     */
    fun closingLineOf(lines: List<String>, block: SongBlock): String? = when {
        block.recall != null -> null
        block.environment != null -> "{end_of_${block.environment}}".takeUnless { block.isClosed }
        else -> openRunEndOf(lines.subList(block.firstLine, block.lastLine + 1))
    }

    /** The end line of the tab, grid, or notation still open after [lines], a part's from its first on; null where none is. */
    fun openRunEndOf(lines: List<String>): String? =
        ChordProLineScanner.read(lines).lastOrNull()?.environmentAfter?.takeIf { it in runEnvironments }?.let { "{end_of_$it}" }

    /**
     * Whether the start line [start] put after [block], where that was left open, ends it: never a tab's, a grid's, or
     * notation's, which a section takes in, nor any after notation left open, which takes the line for its own.
     */
    fun isEndedBy(lines: List<String>, block: SongBlock, start: String): Boolean {
        val started = ChordProLineScanner.scan(listOf(start)).firstOrNull()?.directive?.name?.let(ChordProEnvironments::startOfEnvironment)?.lowercase()
        return started != null && started !in runEnvironments &&
            ChordProLineScanner.read(lines.subList(block.firstLine, block.lastLine + 1)).lastOrNull()?.isDelegatedAfter != true
    }

    /** Whether the tab, grid, or notation open before the line [at] of [lines] goes on from there, before anything starts or ends. */
    fun isRunGoingOn(lines: List<String>, at: Int): Boolean = ChordProLineScanner.read(lines)
        .filter { it.index >= at }
        .takeWhile { line -> line.directive?.name.let { it == null || ChordProEnvironments.startOfEnvironment(it) == null && ChordProEnvironments.endOfEnvironment(it) == null } }
        .any { it.directive == null && !it.isSourceComment && it.raw.isNotBlank() }

    /** Whether the tab, grid, or notation open before the line [at] of [lines] holds lines from there on, so that a cut there is inside it. */
    fun isInsideRun(lines: List<String>, at: Int): Boolean = openRunEndOf(lines.subList(0, at)) != null && isRunGoingOn(lines, at)

    /**
     * [before] as it stands once [after] comes to follow it in place of a start line: the tab, grid, or notation it leaves
     * open, which that line ended, ended by its own end line where it would take in the lines of [after].
     */
    fun endedBefore(before: List<String>, after: List<String>): List<String> {
        if (!isInsideRun(before + after, before.size)) return before
        return ChordProLines.inserted(before, before.indexOfLast { it.isNotBlank() } + 1, listOfNotNull(openRunEndOf(before)))
    }

    private val runEnvironments = ChordProEnvironments.delegateEnvironments + ChordProVocabulary.TAB + ChordProVocabulary.GRID

    /** Whether [line] is an `{end_of_…}`, whichever environment it names. */
    fun isEndLine(line: String) =
        ChordProLineScanner.scan(listOf(line)).firstOrNull()?.directive?.name?.let(ChordProEnvironments::endOfEnvironment) != null
}
