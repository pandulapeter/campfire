/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.SOURCE_COMMENT

/**
 * The one walk over the lines of a ChordPro text that every reader of raw text shares: which environment each line
 * stands in, whether it is a `#` source comment and which directive it is, all decided by the parser's rule.
 *
 * A `{start_of_…}` opens its environment and any `{end_of_…}` closes the one that is open, whichever environment it
 * names, since the parser reads every line after either as an ordinary one. Inside an environment handed to another
 * program ([ChordProEnvironments.delegateEnvironments]) a `#` and a brace are that program's syntax, so only what
 * [ChordProDirectives.matchDelegatedDirective] accepts is a directive there, and one the file never closes takes the
 * rest of the text.
 */
internal object ChordProLineScanner {

    /** One line of the text and how the parser reads it. */
    class ScannedLine(
        val index: Int,
        val raw: String,
        val trimmed: String,
        /** The lowercase environment open *before* this line ("tab", "grid", "abc", …), or null. */
        val environment: String?,
        /** Whether [environment] is one handed to another program. */
        val isDelegated: Boolean,
        /** A `#` line outside an environment handed to another program, which never reaches the song. */
        val isSourceComment: Boolean,
        /** The directive this line is, read by the rule of [environment]; null for a source comment and any other line. */
        val directive: ChordProDirectives.Directive?,
        /** The lowercase environment open *after* this line, which only a directive line changes. */
        val environmentAfter: String?,
        /** The lines [raw] was joined from by [read], itself alone for any other. */
        val writtenLines: List<String> = listOf(raw),
    ) {
        /** Whether [environmentAfter] is one handed to another program. */
        val isDelegatedAfter get() = environmentAfter in ChordProEnvironments.delegateEnvironments
    }

    /**
     * Every line of [text] as the song reads it, one written over several lines ([ChordProContinuations]) being one line at
     * the index of its first. What edits the text scans it, since it has to find each line where the file writes it.
     */
    fun read(text: String): Sequence<ScannedLine> = read(ChordProLines.splitLines(text))

    /** [read] for the text split into [lines]. */
    fun read(lines: List<String>): Sequence<ScannedLine> = scan(lines, fromIndex = 0, openEnvironment = null, joinsLines = true)

    /**
     * For each of the written [lines], the directive the song reads on it; null for any other line and for one the line
     * above goes on in, whose words (or `#` comment) it is part of. What an edit of a kind of directive finds its lines by.
     */
    fun directivesOn(lines: List<String>): List<ChordProDirectives.Directive?> {
        val directives = arrayOfNulls<ChordProDirectives.Directive>(lines.size)
        read(lines).forEach { directives[it.index] = it.directive }
        return directives.asList()
    }

    /** The written line after the line of [text] the song reads the written line [index] in, all of its halves passed. */
    fun lineAfter(text: String, index: Int): Int = read(text).map { it.index + it.writtenLines.size }.firstOrNull { it > index } ?: (index + 1)

    /** Every line of [text], split by [ChordProLines.splitLines]. */
    fun scan(text: String) = scan(ChordProLines.splitLines(text))

    /** Every line of [lines], read lazily, so a caller that stops early does not match the rest. */
    fun scan(lines: List<String>): Sequence<ScannedLine> = scan(lines, fromIndex = 0, openEnvironment = null)

    /**
     * The lines of [lines] from [fromIndex] on, the walk resumed with [openEnvironment] open before that line: the
     * [ScannedLine.environmentAfter] of the line above it, which is what an incremental reader kept from its last walk.
     */
    fun scan(lines: List<String>, fromIndex: Int, openEnvironment: String?): Sequence<ScannedLine> = scan(lines, fromIndex, openEnvironment, joinsLines = false)

    private fun scan(lines: List<String>, fromIndex: Int, openEnvironment: String?, joinsLines: Boolean): Sequence<ScannedLine> = sequence {
        var environment = openEnvironment
        var index = fromIndex
        while (index < lines.size) {
            val lineCount = if (joinsLines && ChordProContinuations.mayContinue(environment)) ChordProContinuations.lineCountAt(lines, index) else 1
            val writtenLines = if (lineCount > 1) lines.subList(index, index + lineCount) else listOf(lines[index])
            val raw = ChordProContinuations.joined(writtenLines)
            val trimmed = raw.trim()
            val isDelegated = environment in ChordProEnvironments.delegateEnvironments
            val isSourceComment = !isDelegated && trimmed.startsWith(SOURCE_COMMENT)
            val directive = when {
                isSourceComment -> null
                isDelegated -> ChordProDirectives.matchDelegatedDirective(trimmed)
                else -> ChordProDirectives.matchDirective(trimmed)
            }
            val environmentAfter = if (directive == null) environment else environmentAfter(directive, environment)
            yield(
                ScannedLine(
                    index = index,
                    raw = raw,
                    trimmed = trimmed,
                    environment = environment,
                    isDelegated = isDelegated,
                    isSourceComment = isSourceComment,
                    directive = directive,
                    environmentAfter = environmentAfter,
                    writtenLines = writtenLines,
                )
            )
            environment = environmentAfter
            index += lineCount
        }
    }

    /** The environment open after [directive], [environment] being the one open before it (see [scan]). */
    private fun environmentAfter(directive: ChordProDirectives.Directive, environment: String?): String? {
        ChordProEnvironments.startOfEnvironment(directive.name)?.let { return it.lowercase() }
        if (ChordProEnvironments.endOfEnvironment(directive.name) != null) return null
        return environment
    }
}
