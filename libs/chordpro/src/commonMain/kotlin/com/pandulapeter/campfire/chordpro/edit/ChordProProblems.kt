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

import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_STYLE
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_TRACK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GRID
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * Finds what the backing style reader and the grid reader pass over or play otherwise than written ([ChordProProblem]),
 * each at its place in the whole text, for an editor to draw over the [ChordProHighlighter]'s tokens. It is not part of
 * the highlighter, which reads a line at a time, since a problem may depend on lines far apart: a repeat left open, or
 * a style's meter against all of its tracks.
 *
 * Both readers are total and stay so; this only says where they gave in. It reads the text in one walk, linear in its
 * length, so a caller may run it per version of a text being typed (off the main thread, as it reads the whole text).
 * Lines are read as written, so a backing line continued with a backslash over several lines is not checked.
 */
public object ChordProProblems {

    /** The problems of [text], in the order of their ranges' starts. */
    public fun of(text: String): List<ChordProProblem> {
        val problems = mutableListOf<ChordProProblem>()
        val lineStarts = ChordProLines.lineStartOffsets(text)
        val backing = BackingProblems(problems)
        var grid: GridProblems? = null
        for (scanned in ChordProLineScanner.scan(text)) {
            val lineStart = lineStarts[scanned.index]
            val directive = scanned.directive
            when {
                scanned.isSourceComment || scanned.isDelegated -> Unit
                directive != null -> {
                    if (ChordProEnvironments.startOfEnvironment(directive.name) == GRID) {
                        grid?.end()
                        grid = GridProblems(GridShapes.marginsOf(directive.value), problems)
                    }
                    if (directive.name == BACKING_STYLE || directive.name == BACKING_TRACK) backingLine(scanned, lineStart, backing)
                }
                scanned.environment == GRID -> grid?.line(scanned.raw, lineStart)
            }
            if (scanned.environmentAfter != GRID) {
                grid?.end()
                grid = null
            }
        }
        grid?.end()
        backing.end()
        return problems.sortedBy { it.range.first }
    }

    private fun backingLine(scanned: ChordProLineScanner.ScannedLine, lineStart: Int, backing: BackingProblems) {
        val line = scanned.raw
        val indent = line.indexOfFirst { !it.isWhitespace() }
        val close = line.lastIndexOf('}')
        val valueStart = ChordProDirectives.directiveValueStart(scanned.trimmed)?.plus(indent)?.takeIf { it <= close }
        val value = valueStart?.let { line.substring(it, close) }.orEmpty()
        val valueOffset = lineStart + (valueStart ?: 0)
        if (scanned.directive?.name == BACKING_STYLE) {
            backing.styleLine(value, valueOffset)
        } else {
            backing.trackLine(value, valueOffset, lineStart + indent..lineStart + indent + scanned.trimmed.length - 1)
        }
    }
}
