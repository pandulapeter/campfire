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
        block.environment != null -> "{end_of_${block.environment}}".takeUnless { isClosed(lines, block) }
        else -> openRunEndOf(lines.subList(block.firstLine, block.lastLine + 1))
    }

    /** The end line of the tab, grid, or notation still open after [lines], a part's from its first on; null where none is. */
    fun openRunEndOf(lines: List<String>): String? =
        ChordProLineScanner.read(lines).lastOrNull()?.environmentAfter?.takeIf { it in runEnvironments }?.let { "{end_of_$it}" }

    /** Whether [block]'s last line ends its own environment, not only a tab, a grid, or notation inside it. */
    fun isClosed(lines: List<String>, block: SongBlock): Boolean = isClosedBy(lines[block.lastLine], block.environment)

    /** Whether [line] ends the environment [environment] it stands in, not only a tab, a grid, or notation inside it. */
    fun isClosedBy(line: String, environment: String?): Boolean {
        val ended = endedEnvironmentOf(line) ?: return false
        return environment != null && (environment in ChordProEnvironments.delegateEnvironments || ended !in runEnvironments)
    }

    /** Whether the tab, grid, or notation open before the line [at] of [lines] goes on from there, before anything starts or ends. */
    fun isRunGoingOn(lines: List<String>, at: Int): Boolean = ChordProLineScanner.read(lines)
        .filter { it.index >= at }
        .takeWhile { line -> line.directive?.name.let { it == null || ChordProEnvironments.startOfEnvironment(it) == null && ChordProEnvironments.endOfEnvironment(it) == null } }
        .any { it.directive == null && !it.isSourceComment && it.raw.isNotBlank() }

    private val runEnvironments = ChordProEnvironments.delegateEnvironments + ChordProVocabulary.TAB + ChordProVocabulary.GRID

    /** Whether [line] is an `{end_of_…}`, whichever environment it names. */
    fun isEndLine(line: String) = endedEnvironmentOf(line) != null

    private fun endedEnvironmentOf(line: String) = ChordProLineScanner.scan(listOf(line)).firstOrNull()?.directive?.name?.let(ChordProEnvironments::endOfEnvironment)?.lowercase()
}
