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
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.TuneNote
import kotlin.math.roundToInt

/**
 * The `{start_of_abc}` environment [environment] as the backing plays it, from the [tunes] abc2svg heard in it, one
 * after another; null where it has nothing to play in or on: a tune with no meter or one changing it inside
 * (`AbcPerformedTune.meter`), tunes of different meters in one environment (one play is one span), or no bar heard.
 *
 * Each heard bar is a bar of the meter, one cell a beat, its chords the tune's chord symbols, each from where it is heard
 * until the next, read from the first voice writing any (as the importer reads them); a bar before the first is
 * chordless, and an annotation or a name that is no chord sounds nothing new. A bar longer than the meter (a bar line left
 * out) is cut into bars of it. A first bar shorter than the meter is a pickup, and a later one short (a tune's last), of
 * their beats rounded up ([GridPlayedBar.beats]); a pickup's notes are placed at its end, so a half-beat pickup in 4/4 is
 * heard on the second half of its one beat.
 */
fun playableTuneOf(environment: Int, tunes: List<AbcPerformedTune>): PlayableTune? {
    val meter = tunes.firstOrNull()?.meter ?: return null
    if (tunes.any { it.meter != meter }) return null
    val bars = mutableListOf<GridPlayedBar>()
    val notes = mutableListOf<TuneNote>()
    tunes.forEach { tune -> addTune(tune, meter, bars, notes) }
    if (bars.isEmpty()) return null
    return PlayableTune(
        environment = environment,
        time = "${meter.beats}/${meter.beatUnit}",
        tempo = tunes.first().tempo?.let { quarters -> (quarters * meter.beatUnit / QUARTER).roundToInt().toString() },
        bars = bars,
        notes = notes,
    )
}

private fun addTune(tune: AbcPerformedTune, meter: AbcMeter, bars: MutableList<GridPlayedBar>, notes: MutableList<TuneNote>) {
    val beatLength = AbcPerformedTune.UNITS_PER_WHOLE_NOTE / meter.beatUnit
    val chordVoice = tune.chords.minOfOrNull { it.voice }
    val chords = tune.chords.filter { it.voice == chordVoice }.map { it.start to ChordProChords.parse(it.name)?.let { _ -> it.name } }
    val heard = tune.bars.flatMap { splitBar(it, meter.barLength) }
    val firstBar = bars.size
    var chordBefore: String? = null
    heard.forEachIndexed { index, bar ->
        val isShort = bar.length < meter.barLength
        val beats = if (isShort) (bar.length + beatLength - 1) / beatLength else meter.beats
        val isPickup = isShort && index == 0 && heard.size > 1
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

/** [bar] as bars of [barLength] at most, the last holding what is left. */
private fun splitBar(bar: AbcHeardBar, barLength: Int): List<AbcHeardBar> = (0 until bar.length step barLength).map { offset ->
    AbcHeardBar(start = bar.start + offset, length = minOf(barLength, bar.length - offset))
}

private const val QUARTER = 4
