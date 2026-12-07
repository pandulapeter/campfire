/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens

/**
 * One line of a backing style, `<instrument>: <steps>` or `<name> <instrument>: <steps>`, read and written. Reading is
 * total, as the parser is: a token it cannot read is a rest, and only a line with no header before a colon is no track.
 */
internal object BackingTrackLines {

    private const val HEADER_END = ':'
    private const val BAR = '|'
    private const val STRUM = "strum"
    private const val COMMENT = '#'
    private const val DIRECTIVE_OPEN = '{'

    private val stepTokens = mapOf(
        "." to BackingStep.Rest,
        "x" to BackingStep.Hit(isAccent = false),
        "X" to BackingStep.Hit(isAccent = true),
        "R" to BackingStep.Note(BackingRole.ROOT),
        "3" to BackingStep.Note(BackingRole.THIRD),
        "5" to BackingStep.Note(BackingRole.FIFTH),
        "7" to BackingStep.Note(BackingRole.SEVENTH),
        "8" to BackingStep.Note(BackingRole.OCTAVE),
        "-" to BackingStep.Hold,
        "~" to BackingStep.Sustain,
    )
    private val tokensOfSteps = stepTokens.entries.associate { (token, step) -> step to token }

    /** The track [line] writes, or null where it writes none (a blank line, a comment, a line with no header). */
    fun read(line: String): BackingTrack? {
        // A directive written with a colon is one inside the environment too, and never a track.
        if (line.trimStart().let { it.startsWith(COMMENT) || it.startsWith(DIRECTIVE_OPEN) }) return null
        val headerEnd = line.indexOf(HEADER_END).takeIf { it >= 0 } ?: return null
        val header = ChordProTokens.words(line.substring(0, headerEnd)).map { it.value }
        val instrument = header.lastOrNull() ?: return null
        val steps = line.substring(headerEnd + 1).trim()
        return BackingTrack(
            name = header.dropLast(1).joinToString(" ").takeIf { it.isNotEmpty() },
            instrument = instrument,
            pattern = if (steps.equals(STRUM, ignoreCase = true)) BackingPattern.Strum else BackingPattern.Steps(barsOf(steps)),
        )
    }

    /** The bars of [steps], `|` between them whether or not spaces stand around it; a bar of no steps is none. */
    private fun barsOf(steps: String): List<List<BackingStep>> {
        val bars = mutableListOf<List<BackingStep>>()
        steps.split(BAR).forEach { bar ->
            val tokens = ChordProTokens.words(bar).map { it.value }
            // A lowercase root is read as the root, so that a hand-written `r` is never a rest.
            if (tokens.isNotEmpty()) bars += tokens.map { stepTokens[if (it == "r") "R" else it] ?: BackingStep.Rest }
        }
        return bars
    }

    /** The column [line]'s steps start at, which a track written in its place keeps, or null where it has no steps. */
    fun stepsColumn(line: String): Int? {
        val headerEnd = line.indexOf(HEADER_END).takeIf { it >= 0 } ?: return null
        return (headerEnd + 1 until line.length).firstOrNull { !line[it].isWhitespace() }
    }

    /** The header [track] is written with, its colon included. */
    fun header(track: BackingTrack) = listOfNotNull(track.name, track.instrument).joinToString(" ") + HEADER_END

    /** [track] as a line whose steps start at [column], or a space after the header where that does not fit. */
    fun write(track: BackingTrack, column: Int): String {
        val header = header(track)
        return (if (header.length < column) header.padEnd(column) else "$header ") + stepsText(track.pattern)
    }

    private fun stepsText(pattern: BackingPattern) = when (pattern) {
        BackingPattern.Strum -> STRUM
        is BackingPattern.Steps -> pattern.bars.joinToString(" $BAR ") { bar -> bar.joinToString(" ") { tokensOfSteps.getValue(it) } }
    }
}
