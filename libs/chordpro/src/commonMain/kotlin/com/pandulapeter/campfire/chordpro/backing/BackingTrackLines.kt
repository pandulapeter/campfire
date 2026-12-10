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
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_FILL
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_TRACK

/**
 * One track of a backing style, the value `<instrument>: <steps>` or `<name> <instrument>: <steps>` of an
 * `{x_campfire_track}` line, or of an `{x_campfire_fill}` line for a fill ([BackingTrack.isFill]), read and written, with the track's attributes after a `;` ([BackingTrack.attributes]). Reading is total, as the parser is: a token it cannot read is kept as [BackingStep.Unknown], and
 * only a value opening with `#` or with no header before a colon is no track.
 */
internal object BackingTrackLines {

    private const val HEADER_END = ':'
    private const val BAR = '|'
    private const val STRUM = "strum"
    private const val TRACK_LINE_START = "{$BACKING_TRACK: "
    private const val FILL_LINE_START = "{$BACKING_FILL: "
    private const val LINE_END = "}"
    private const val ATTRIBUTES = ';'

    private val stepTokens = mapOf(
        "." to BackingStep.Rest,
        "x" to BackingStep.Hit(isAccent = false),
        "X" to BackingStep.Hit(isAccent = true),
        "R" to BackingStep.Note(BackingRole.ROOT),
        "2" to BackingStep.Note(BackingRole.SECOND),
        "3" to BackingStep.Note(BackingRole.THIRD),
        "4" to BackingStep.Note(BackingRole.FOURTH),
        "5" to BackingStep.Note(BackingRole.FIFTH),
        "6" to BackingStep.Note(BackingRole.SIXTH),
        "7" to BackingStep.Note(BackingRole.SEVENTH),
        "8" to BackingStep.Note(BackingRole.OCTAVE),
        "-" to BackingStep.Hold,
        "~" to BackingStep.Sustain,
        "u" to BackingStep.Upstroke,
        "m" to BackingStep.MutedStroke,
    )
    private val tokensOfSteps = stepTokens.entries.associate { (token, step) -> step to token }

    /**
     * The track a track directive's [value] writes, or null where it writes none: read where [BackingTrackLayout] finds
     * its parts, so that what the editor marks is what plays.
     */
    fun read(value: String?, isFill: Boolean): BackingTrack? {
        val layout = value?.let(BackingTrackLayout::of) ?: return null
        return BackingTrack(
            name = layout.name.joinToString(" ") { value.substring(it) }.takeIf { it.isNotEmpty() },
            instrument = value.substring(layout.instrument),
            pattern = if (layout.strum != null) BackingPattern.Strum else BackingPattern.Steps(layout.bars.map { bar -> bar.map { it.step } }),
            attributes = layout.attributes?.let { value.substring(it + 1).trim() },
            isFill = isFill,
        )
    }

    /** The track or fill [directive] writes, or null where it is neither line or writes none. */
    fun read(directive: ChordProDirectives.Directive?): BackingTrack? = when (directive?.name) {
        BACKING_TRACK -> read(directive.value, isFill = false)
        BACKING_FILL -> read(directive.value, isFill = true)
        else -> null
    }

    /** Whether a directive of [name] writes a track or a fill: a line of a groove block. */
    fun isTrackLine(name: String?) = name == BACKING_TRACK || name == BACKING_FILL

    /**
     * The step [token] writes; a lowercase root is read as the root, so that a hand-written `r` is never unknown. A known
     * head followed by modifiers, each opening with a [MODIFIERS] character, is that head's step [BackingStep.Modified].
     */
    fun stepOf(token: String): BackingStep {
        knownStepOf(token)?.let { return it }
        val head = knownStepOf(token.take(1))
        return if (head != null && token.length > 1 && token[1] in MODIFIERS) BackingStep.Modified(head, token) else BackingStep.Unknown(token)
    }

    private fun knownStepOf(token: String) = stepTokens[if (token == "r") "R" else token]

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
    fun headerEnd(track: BackingTrack) = lineStart(track).length + header(track).length

    /** [track] as a line whose steps start at [column], or a space after the header where that does not fit. */
    fun write(track: BackingTrack, column: Int): String {
        val start = lineStart(track) + header(track)
        val attributes = track.attributes?.let { " $ATTRIBUTES $it" }.orEmpty()
        return ((if (start.length < column) start.padEnd(column) else "$start ") + stepsText(track.pattern) + attributes).trimEnd() + LINE_END
    }

    private fun lineStart(track: BackingTrack) = if (track.isFill) FILL_LINE_START else TRACK_LINE_START

    private fun header(track: BackingTrack) = listOfNotNull(track.name, track.instrument).joinToString(" ") + HEADER_END

    private fun stepsText(pattern: BackingPattern) = when (pattern) {
        BackingPattern.Strum -> STRUM
        is BackingPattern.Steps -> pattern.bars.joinToString(" $BAR ") { bar -> bar.joinToString(" ", transform = ::tokenOf) }
    }

    private fun tokenOf(step: BackingStep) = when (step) {
        is BackingStep.Unknown -> step.token
        is BackingStep.Modified -> step.token
        else -> tokensOfSteps.getValue(step)
    }

    /** The characters that open a step's modifier ([BackingStep.Modified]): reserved, never a head. */
    const val MODIFIERS = "'^!?@>"
}
