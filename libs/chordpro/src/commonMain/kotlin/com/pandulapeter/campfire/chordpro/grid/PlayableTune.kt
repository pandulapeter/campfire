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

import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer

/**
 * An `{start_of_abc}` environment of a song as one tune to play. This module reads no note lengths (an ABC renderer
 * decides how a tune is heard, and the one that draws it is the one that must), so the caller builds it from what the
 * renderer heard and hands it to [ChordProPlays.playsOf] by [environment].
 *
 * @property environment Which `{start_of_abc}` of the song this is, counted from 0 ([ChordProTunes.tunesOf]).
 * @property time The tune's own meter, as `{time}` writes it (`3/4`), which it plays in wherever it stands.
 * @property tempo The tune's own tempo, as `{tempo}` writes it, or null: heard only where no `{tempo}` is in force.
 * @property bars Its bars in the order heard, the band's chords; a pickup or a short last bar names its [GridPlayedBar.beats].
 * @property notes Every note heard, in order, on the melody beside the band.
 */
public data class PlayableTune(
    val environment: Int,
    val time: String,
    val tempo: String?,
    val bars: List<GridPlayedBar>,
    val notes: List<TuneNote>,
) {

    /**
     * This tune with its chords moved by [semitones], as [com.pandulapeter.campfire.chordpro.chords.ChordProTransposer]
     * moves a song's for the shapes it is played with; its notes are moved by whoever plays them.
     */
    public fun withChordsMovedBy(semitones: Int): PlayableTune = if (semitones == 0) {
        this
    } else {
        copy(
            bars = bars.map { bar ->
                bar.copy(chords = bar.chords.map { chord -> chord.copy(name = chord.name?.let { ChordProTransposer.transposeChord(it, semitones, preferFlats = false) }) })
            },
        )
    }
}

/**
 * A note of a [PlayableTune]: in its [bar] (an index of [PlayableTune.bars]), [beat] beats of its meter from the bar's
 * start as heard (a pickup's from its own first beat), lasting [beats], at [midiNote] as written, before the song's own
 * transposition; [offset] is where the tune's text writes it, for lighting it.
 */
public data class TuneNote(val bar: Int, val beat: Double, val beats: Double, val midiNote: Int, val offset: Int)
