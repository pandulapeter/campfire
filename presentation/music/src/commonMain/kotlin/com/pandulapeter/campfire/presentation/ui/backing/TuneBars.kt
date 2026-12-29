/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.abc.api.AbcHeardBar
import com.pandulapeter.campfire.abc.api.AbcMeter
import com.pandulapeter.campfire.abc.api.AbcPerformedTune
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.grid.GridBarTiming
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.TuneNote
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import kotlin.math.roundToInt

/**
 * The `{start_of_abc}` environment [environment] as the backing plays it, from the [tunes] abc2svg heard in it, one
 * after another; null where it has nothing to play in or on: a bar with no meter or one the metronome does not count
 * ([timeSignatureOf]), or no bar heard.
 *
 * Each heard bar is a bar of its meter, one cell a beat, its chords the tune's chord symbols, each from where it is heard
 * until the next, read from the first voice writing any (as the importer reads them); a bar before the first is
 * chordless, and an annotation or a name that is no chord sounds nothing new. A bar longer than the meter (a bar line left
 * out) is cut into bars of it. A first bar shorter than the meter is a pickup, and a later one short (a tune's last), of
 * their beats rounded up ([GridPlayedBar.beats]); a pickup's notes are placed at its end, so a half-beat pickup in 4/4 is
 * heard on the second half of its one beat.
 *
 * The tune plays in the meter and at the tempo it opens with, and a bar of another names its own
 * ([GridPlayedBar.timing]). A bar of fewer of the same beats (the one bar of 2/4 in a tune of 4/4) is a short bar of the
 * opening meter instead, as a grid's is, so that the style goes on through it rather than giving way for one bar.
 */
fun playableTuneOf(environment: Int, tunes: List<AbcPerformedTune>): PlayableTune? {
    val heard = tunes.flatMap { it.bars }
    if (heard.any { bar -> bar.meter == null || timeSignatureOf(bar.meter?.time) == null }) return null
    val opening = TuneOpening(
        meter = heard.firstOrNull()?.meter ?: return null,
        tempo = tunes.first().tempo,
        isTempoNamed = heard.first().tempo != null,
    )
    val bars = mutableListOf<GridPlayedBar>()
    val notes = mutableListOf<TuneNote>()
    tunes.forEach { tune -> addTune(tune, opening, bars, notes) }
    return PlayableTune(
        environment = environment,
        time = opening.meter.time,
        tempo = opening.tempo?.let { quarters -> (quarters * opening.meter.beatUnit / QUARTER).roundToInt().toString() },
        bars = bars,
        notes = notes,
    )
}

/**
 * The [meter] a tune opens in, and the first [tempo] it writes, in quarter notes a minute, which its first bar may play apart from.
 *
 * @param isTempoNamed Whether that one is the opening's. Where the tune only names later ones they have nothing to be
 *   counted from, the song playing it at a `{tempo}` the tune does not know of, so it keeps to one tempo.
 */
private class TuneOpening(val meter: AbcMeter, val tempo: Float?, private val isTempoNamed: Boolean) {

    /** The meter a bar of [own] is played in: this one where the bar is only shorter than its bars. */
    fun meterPlayedFor(own: AbcMeter) = if (own.beatUnit == meter.beatUnit && own.beats <= meter.beats) meter else own

    /** The timing of a bar played in [played] at [quarters], null where it is the opening's. A tempo is the note's, so it goes on over a change of beat. */
    fun timingOf(played: AbcMeter, quarters: Float?): GridBarTiming? {
        val quarterRatio = if (quarters == null || tempo == null || !isTempoNamed) 1.0 else quarters.toDouble() / tempo
        return GridBarTiming(time = played.time, tempoRatio = quarterRatio * played.beatUnit / meter.beatUnit).takeIf { played != meter || quarterRatio != 1.0 }
    }
}

private fun addTune(tune: AbcPerformedTune, opening: TuneOpening, bars: MutableList<GridPlayedBar>, notes: MutableList<TuneNote>) {
    val chordVoice = tune.chords.minOfOrNull { it.voice }
    val chords = tune.chords.filter { it.voice == chordVoice }.map { it.start to ChordProChords.parse(it.name)?.let { _ -> it.name } }
    val heard = tune.bars.flatMap(::splitBar)
    val firstBar = bars.size
    var chordBefore: String? = null
    heard.forEachIndexed { index, bar ->
        val own = bar.meter ?: opening.meter
        val meter = opening.meterPlayedFor(own)
        val beatLength = AbcPerformedTune.UNITS_PER_WHOLE_NOTE / meter.beatUnit
        val isShort = bar.length < meter.barLength
        val beats = if (isShort) (bar.length + beatLength - 1) / beatLength else meter.beats
        val isPickup = bar.length < own.barLength && index == 0 && heard.size > 1
        // A pickup's notes end where its rounded-up beats do.
        val shift = if (isPickup) beats * beatLength - bar.length else 0
        val changes = chords.filter { (start, _) -> start >= bar.start && start < bar.start + bar.length }
            .map { (start, name) -> (start - bar.start + shift).toDouble() / beatLength to name }
        val played = mutableListOf<GridPlayedChord>()
        var at = 0.0
        var current = chordBefore
        changes.forEach { (position, name) ->
            if (position > at) played += GridPlayedChord(name = current, cells = position - at)
            at = maxOf(at, position)
            if (name != null) current = name
        }
        if (beats > at) played += GridPlayedChord(name = current, cells = beats - at)
        chordBefore = current
        bars += GridPlayedBar(
            chords = played.ifEmpty { listOf(GridPlayedChord(name = current, cells = beats.toDouble())) },
            cells = beats,
            strokes = null,
            line = 0,
            bar = firstBar + index,
            beats = beats.takeIf { isShort },
            isPickup = isPickup,
            timing = opening.timingOf(meter, bar.tempo),
        )
        tune.notes.filter { it.start >= bar.start && it.start < bar.start + bar.length }.forEach { note ->
            notes += TuneNote(
                bar = firstBar + index,
                beat = (note.start - bar.start + shift).toDouble() / beatLength,
                beats = note.length.toDouble() / beatLength,
                midiNote = note.midiNote,
                offset = note.offset,
            )
        }
    }
}

/** [bar] as bars of its meter at most, the last holding what is left. */
private fun splitBar(bar: AbcHeardBar): List<AbcHeardBar> {
    val barLength = bar.meter?.barLength ?: return listOf(bar)
    return (0 until bar.length step barLength).map { offset -> bar.copy(start = bar.start + offset, length = minOf(barLength, bar.length - offset)) }
}

private val AbcMeter.time get() = "$beats/$beatUnit"

private const val QUARTER = 4
