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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice

/**
 * The notes one track's [instrument] plays for each of its sounds, in order: a drum its General MIDI key, a melodic
 * instrument the chord the grid names ([chordOf]) as the sound strikes it. It remembers the chord it voiced last, so
 * each chord is voiced from the one before it.
 *
 * A bass plays one note, so its whole chord is its root. A guitar strikes the shape found for the chord, else a close
 * voicing of its tones, an upstroke from the highest string down; a pad, the keys (an electric piano), and an organ play
 * a close voicing, the pad and the organ holding it, the keys' dying away.
 */
internal class BackingInstrumentNotes(
    private val instrument: BackingInstrument,
    private val chordOf: (String) -> SoundingChord?,
) {
    private var previous: List<Int>? = null

    val voice = when (instrument) {
        BackingInstrument.BASS -> InstrumentVoice.BASS
        BackingInstrument.GUITAR -> InstrumentVoice.GUITAR
        BackingInstrument.PAD -> InstrumentVoice.PAD
        BackingInstrument.KEYS -> InstrumentVoice.ELECTRIC_PIANO
        BackingInstrument.ORGAN -> InstrumentVoice.ORGAN
        else -> InstrumentVoice.DRUMS
    }

    /** The notes of [sound], or null where nothing plays: a melodic instrument where no chord sounds. */
    fun notesOf(sound: BackingSound): List<Int>? {
        drumKeyOf(instrument)?.let { return listOf(it) }
        val chord = sound.chord?.let(chordOf) ?: return null
        return when (val strike = sound.strike) {
            is BackingSound.Strike.Role -> listOf(roleNoteOf(chord.chord, strike.role, roleLowestOf(instrument)))
            BackingSound.Strike.Chord -> when (instrument) {
                BackingInstrument.BASS -> listOf(roleNoteOf(chord.chord, BackingRole.ROOT, BASS_LOWEST))
                BackingInstrument.GUITAR -> (chord.guitarNotes ?: voiced(chord, GUITAR_CHORD_LOWEST))
                    .let { if (sound.emphasis == BackingSound.Emphasis.UP) it.reversed() else it }
                else -> voiced(chord, PAD_CHORD_LOWEST)
            }
        }
    }

    private fun voiced(chord: SoundingChord, lowest: Int) = closeVoicingOf(chord.chord, lowest, previous).also { previous = it }
}

private fun drumKeyOf(instrument: BackingInstrument) = when (instrument) {
    BackingInstrument.KICK -> 36
    BackingInstrument.SNARE -> 38
    BackingInstrument.HAT -> 42
    BackingInstrument.OPEN_HAT -> 46
    BackingInstrument.RIM -> 37
    BackingInstrument.CLAP -> 39
    BackingInstrument.BASS, BackingInstrument.GUITAR, BackingInstrument.PAD, BackingInstrument.KEYS, BackingInstrument.ORGAN -> null
}

private fun roleLowestOf(instrument: BackingInstrument) = when (instrument) {
    BackingInstrument.BASS -> BASS_LOWEST
    BackingInstrument.GUITAR -> GUITAR_ROLE_LOWEST
    else -> PAD_ROLE_LOWEST
}

/** E1, a bass's open low string: its root is in the octave from there up. */
private const val BASS_LOWEST = 28

/** E2, a guitar's open low string, where a boom-chuck's bass note is picked. */
private const val GUITAR_ROLE_LOWEST = 40

/** E3: a close chord from there up sits where a guitar's open shapes do. */
private const val GUITAR_CHORD_LOWEST = 52

private const val PAD_ROLE_LOWEST = 48

/** F3: a close chord from there up sits under a voice without crowding a bass. */
private const val PAD_CHORD_LOWEST = 53
