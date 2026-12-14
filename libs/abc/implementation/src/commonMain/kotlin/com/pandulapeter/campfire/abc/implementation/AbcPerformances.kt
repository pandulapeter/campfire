/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import com.pandulapeter.campfire.abc.api.AbcHeardBar
import com.pandulapeter.campfire.abc.api.AbcHeardChord
import com.pandulapeter.campfire.abc.api.AbcHeardNote
import com.pandulapeter.campfire.abc.api.AbcMeter
import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcPerformedTune

/**
 * The tunes `campfirePerform` heard, from the lines it returned (before the messages), with every offset moved back by
 * the [headerLength] characters put in front of the tune.
 */
internal fun abcPerformanceOf(output: String, headerLength: Int): AbcPerformance {
    if (output == PERFORMANCE_OVERFLOW) return AbcPerformance.Failed("A performance of more than $MAX_PERFORMANCE_EVENTS events")
    val tunes = mutableListOf<AbcPerformedTune>()
    var tune: PerformedTuneBuilder? = null
    output.lineSequence().forEach { line ->
        val fields = line.split(' ', limit = 7)
        when (fields[0]) {
            "X" -> {
                tune?.let { tunes += it.build() }
                tune = PerformedTuneBuilder(headerLength)
            }
            else -> tune?.read(fields)
        }
    }
    tune?.let { tunes += it.build() }
    return if (tunes.isEmpty()) AbcPerformance.Failed("abc2svg heard no tune") else AbcPerformance.Tunes(tunes)
}

/**
 * The bars heard: the walk heard each stretch of the tune it played straight through at one distance between when it is
 * heard and where it is written, so a jump (a repeat, an ending, a part) starts a stretch, and within one the written
 * bar lines are heard at that distance. Each stretch ends where the next starts, the last where its last sound does.
 */
internal fun heardBarsOf(barLines: List<Int>, symbols: List<HeardSymbol>): List<AbcHeardBar> {
    val heard = symbols.sortedBy { it.heard }
    val stretches = mutableListOf<MutableList<HeardSymbol>>()
    heard.forEach { symbol ->
        val current = stretches.lastOrNull()
        if (current != null && current.first().heard - current.first().written == symbol.heard - symbol.written) current += symbol else stretches += mutableListOf(symbol)
    }
    val lines = mutableSetOf<Int>()
    // Each stretch reads only the written bar lines inside it, found by a search: a tune of many short repeats has as many
    // stretches as bar lines.
    val written = barLines.sorted()
    stretches.forEachIndexed { index, stretch ->
        val start = stretch.first().heard
        val distance = start - stretch.first().written
        val end = stretches.getOrNull(index + 1)?.first()?.heard ?: stretch.maxOf { it.heard + it.length }
        lines += start
        lines += end
        var at = written.binarySearch(start + 1 - distance).let { if (it < 0) -it - 1 else it }
        while (at < written.size && written[at] + distance < end) lines += written[at++] + distance
    }
    return lines.sorted().zipWithNext { start, end -> AbcHeardBar(start = start, length = end - start) }
}

/** A note or a rest heard at [heard], written at [written] in the tune, [length] long. */
internal data class HeardSymbol(val heard: Int, val written: Int, val length: Int)

private class PerformedTuneBuilder(private val headerLength: Int) {
    private var meter: AbcMeter? = null
    private var isMeterChanging = false
    private var tempo: Float? = null
    private val barLines = mutableListOf<Int>()
    private val symbols = mutableListOf<HeardSymbol>()
    private val chords = mutableListOf<AbcHeardChord>()
    private val notes = mutableListOf<AbcHeardNote>()

    fun read(fields: List<String>) {
        if (fields[0] in NUMBERED_FIELDS && fields.size < 6) return
        when (fields[0]) {
            "M" -> meter = meterOf(top = fields[1], bottom = fields[2], barLength = fields[3].toIntOrNull())
            "MC" -> isMeterChanging = true
            "Q" -> tempo = fields[1].toFloatOrNull()?.takeIf { it > 0 }
            "L" -> fields[1].toIntOrNull()?.let { barLines += it }
            "E" -> {
                val (heard, written, length, voice, offset) = fields.subList(1, 6).map { it.toIntOrNull() ?: return }
                symbols += HeardSymbol(heard = heard, written = written, length = length)
                fields.getOrNull(6)?.takeIf { it.isNotBlank() }?.let { chords += AbcHeardChord(start = heard, name = it, voice = voice, offset = offset - headerLength) }
            }
            "N" -> {
                val (start, length, voice, offset, midiNote) = fields.subList(1, 6).map { it.toIntOrNull() ?: return }
                notes += AbcHeardNote(start = start, length = length, midiNote = midiNote, voice = voice, offset = offset - headerLength)
            }
        }
    }

    fun build() = AbcPerformedTune(
        meter = meter.takeUnless { isMeterChanging },
        tempo = tempo,
        bars = heardBarsOf(barLines, symbols),
        chords = chords,
        notes = notes,
    )
}

/**
 * The meter abc2svg read: its numbers where it has them (`2+3` being five), else common and cut time by the bar's length,
 * and null for `M:none` or one whose numbers disagree with the bar abc2svg measured.
 */
private fun meterOf(top: String, bottom: String, barLength: Int?): AbcMeter? {
    val beats = top.split('+').map { it.toIntOrNull() ?: return commonMeterOf(barLength) }.sum()
    val beatUnit = bottom.toIntOrNull() ?: return null
    return AbcMeter(beats = beats, beatUnit = beatUnit).takeIf {
        beats > 0 && beatUnit > 0 && AbcPerformedTune.UNITS_PER_WHOLE_NOTE % beatUnit == 0 && it.barLength == barLength
    }
}

private fun commonMeterOf(barLength: Int?) = when (barLength) {
    AbcPerformedTune.UNITS_PER_WHOLE_NOTE -> AbcMeter(beats = 4, beatUnit = 4)
    AbcPerformedTune.UNITS_PER_WHOLE_NOTE / 2 -> AbcMeter(beats = 2, beatUnit = 2)
    else -> null
}

/** What `campfirePerform` returns for a tune heard past `CAMPFIRE_MAX_EVENTS`, which is [MAX_PERFORMANCE_EVENTS]. */
private const val PERFORMANCE_OVERFLOW = "!"
private val NUMBERED_FIELDS = setOf("E", "N")
internal const val MAX_PERFORMANCE_EVENTS = 50_000
