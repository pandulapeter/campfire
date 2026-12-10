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

import com.pandulapeter.campfire.chordpro.backing.BackingResolution
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.backing.BackingTrackLines
import com.pandulapeter.campfire.chordpro.backing.BackingTrackLayout
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem.Kind

/**
 * The problems of a text's backing styles, read a directive line at a time ([styleLine], [trackLine]) and closed by
 * [end], since a style's meter and resolution are only known once all of its tracks are: a style runs, as
 * `ChordProBacking` reads it, from its start line to its end line, else the next start line, a `{new_song}`, or the text's end. Every value is read by the
 * backing reader's own functions, and every range is of the whole text.
 */
internal class BackingProblems(private val problems: MutableList<ChordProProblem>) {

    /**
     * A track as written: its layout, where its value starts in the text, and whether the step grid edits it (an
     * instrument Campfire plays, every step one it can write), which alone decides the style's resolution.
     */
    private class WrittenTrack(val layout: BackingTrackLayout, val valueStart: Int, val isEditable: Boolean)

    private var isStyleOpen = false
    private var beats = BackingStyle.DEFAULT_BEATS
    private var unit = BackingStyle.DEFAULT_UNIT
    private var meter: IntRange? = null
    private val tracks = mutableListOf<WrittenTrack>()

    /** Opens a style whose line's value is [value], starting at [valueStart] in the text. */
    fun styleLine(value: String, valueStart: Int) {
        end()
        isStyleOpen = true
        val header = BackingStyleLines.read(value)
        beats = header.beats
        unit = header.unit
        meter = null
        BackingStyleLines.timeAttributeOf(value)?.let { (range, isReadable) ->
            val inText = valueStart + range.first..valueStart + range.last
            if (isReadable) meter = inText else problems += ChordProProblem(Kind.UNREADABLE_METER, inText)
        }
        BackingStyleLines.requiresAttributeOf(value)?.let { (range, isUnknown) ->
            if (isUnknown) problems += ChordProProblem(Kind.NEEDS_NEWER_VERSION, valueStart + range.first..valueStart + range.last)
        }
    }

    /** Reads a track line whose value is [value], starting at [valueStart] in the text, [line] being the whole line's range. */
    fun trackLine(value: String, valueStart: Int, line: IntRange) {
        if (!isStyleOpen) {
            problems += ChordProProblem(Kind.LINE_OUTSIDE_GROOVE, line)
            return
        }
        val layout = BackingTrackLayout.of(value)
        if (layout == null) {
            val trimmed = value.trim()
            // A value opening with `#` is a track put aside on purpose, which no reader takes for one.
            if (trimmed.isNotEmpty() && !trimmed.startsWith(COMMENT)) {
                val start = valueStart + value.indexOfFirst { !it.isWhitespace() }
                problems += ChordProProblem(Kind.UNREADABLE_TRACK, start until start + trimmed.length)
            }
            return
        }
        val isPlayed = BackingTrackLines.read(value, isFill = false)?.kind != null
        if (!isPlayed) problems += problemAt(Kind.UNKNOWN_INSTRUMENT, layout.instrument, valueStart)
        layout.bars.forEach { bar -> bar.forEach { if (it.step is BackingStep.Unknown) problems += problemAt(Kind.UNREADABLE_STEP, it.range, valueStart) } }
        tracks += WrittenTrack(layout, valueStart, isEditable = isPlayed && layout.bars.all { bar -> bar.all { it.step.isEditable } })
    }

    /**
     * Closes the style open, if any: a meter it names that none of its tracks divides into is marked once, else every bar
     * of a track the step grid edits that does not divide into the style's resolution, decided by those tracks as the
     * groovebox decides it (`BackingResolution.of`).
     */
    fun end() {
        if (!isStyleOpen) return
        isStyleOpen = false
        val stepTracks = tracks.filter { it.layout.strum == null && it.layout.bars.isNotEmpty() }
        val counts = stepTracks.map { track -> track.layout.bars.map { it.size } }
        val meter = meter
        if (meter != null && counts.isNotEmpty() && BackingResolution.resolutionsOf(beats, unit).none { steps -> counts.any { BackingResolution.fits(it, steps) } }) {
            problems += ChordProProblem(Kind.METER_NOT_FILLED, meter)
        } else if (stepTracks.any { it.isEditable }) {
            val editable = stepTracks.filter { it.isEditable }
            val resolution = BackingResolution.of(editable.map { track -> track.layout.bars.map { it.size } }, beats, unit)
            editable.forEach { track ->
                track.layout.bars.filter { resolution % it.size != 0 }.forEach { bar ->
                    problems += ChordProProblem(Kind.BAR_OFF_RESOLUTION, track.valueStart + bar.first().range.first..track.valueStart + bar.last().range.last)
                }
            }
        }
        tracks.clear()
    }

    private fun problemAt(kind: Kind, range: IntRange, offset: Int) = ChordProProblem(kind, offset + range.first..offset + range.last)

    private companion object {
        const val COMMENT = '#'
    }
}
