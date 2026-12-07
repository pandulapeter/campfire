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

import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_TRACK

/**
 * One track of a backing style, the value `<instrument>: <steps>` or `<name> <instrument>: <steps>` of an
 * `{x_campfire_track}` line, read and written. Reading is total, as the parser is: a token it cannot read is kept as [BackingStep.Unknown], and
 * only a value opening with `#` or with no header before a colon is no track.
 */
internal object BackingTrackLines {

    private const val HEADER_END = ':'
    private const val BAR = '|'
    private const val STRUM = "strum"
    private const val COMMENT = '#'
    private const val LINE_START = "{$BACKING_TRACK: "
    private const val LINE_END = "}"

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

    /** The track a track directive's [value] writes, or null where it writes none. */
    fun read(value: String?): BackingTrack? {
        if (value == null || value.trimStart().startsWith(COMMENT)) return null
        val headerEnd = value.indexOf(HEADER_END).takeIf { it >= 0 } ?: return null
        val header = ChordProTokens.words(value.substring(0, headerEnd)).map { it.value }
        val instrument = header.lastOrNull() ?: return null
        val steps = value.substring(headerEnd + 1).trim()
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
            if (tokens.isNotEmpty()) bars += tokens.map(::stepOf)
        }
        return bars
    }

    /** The step [token] writes; a lowercase root is read as the root, so that a hand-written `r` is never unknown. */
    fun stepOf(token: String) = stepTokens[if (token == "r") "R" else token] ?: BackingStep.Unknown(token)

    /**
     * The column the steps of the track directive [line] start at, counted in the whole line, which a track written in
     * its place keeps; null where it has no steps.
     */
    fun stepsColumn(line: String): Int? {
        val indent = line.indexOfFirst { !it.isWhitespace() }.takeIf { it >= 0 } ?: return null
        val trimmed = line.trim()
        val valueStart = ChordProDirectives.directiveValueStart(trimmed)?.plus(indent) ?: return null
        val headerEnd = line.indexOf(HEADER_END, valueStart).takeIf { it >= 0 } ?: return null
        val close = indent + trimmed.length - 1
        return (headerEnd + 1 until close).firstOrNull { !line[it].isWhitespace() }
    }

    /** Where [write] ends [track]'s header, its colon included: the narrowest column its steps can start at, less one. */
    fun headerEnd(track: BackingTrack) = LINE_START.length + header(track).length

    /** [track] as a line whose steps start at [column], or a space after the header where that does not fit. */
    fun write(track: BackingTrack, column: Int): String {
        val start = LINE_START + header(track)
        return ((if (start.length < column) start.padEnd(column) else "$start ") + stepsText(track.pattern)).trimEnd() + LINE_END
    }

    private fun header(track: BackingTrack) = listOfNotNull(track.name, track.instrument).joinToString(" ") + HEADER_END

    private fun stepsText(pattern: BackingPattern) = when (pattern) {
        BackingPattern.Strum -> STRUM
        is BackingPattern.Steps -> pattern.bars.joinToString(" $BAR ") { bar -> bar.joinToString(" ", transform = ::tokenOf) }
    }

    private fun tokenOf(step: BackingStep) = if (step is BackingStep.Unknown) step.token else tokensOfSteps.getValue(step)
}
