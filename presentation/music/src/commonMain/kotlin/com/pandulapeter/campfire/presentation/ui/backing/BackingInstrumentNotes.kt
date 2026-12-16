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
 * voicing of its tones; a ukulele, a mandolin, and a banjo strike a close voicing in their own registers, never a
 * guitar's shape. Each of the four plays an upstroke from its highest string down, the order the voice strums a hit's
 * notes in. A pad, the keys (an electric piano), an organ, a vibraphone, and a marimba play a close voicing, the pad
 * and the organ holding it, the others' dying away.
 */
internal class BackingInstrumentNotes(
    private val instrument: BackingInstrument,
    private val chordOf: (String) -> SoundingChord?,
) {
    private var previous: List<Int>? = null

    val voice = instrument.voice

    /** The notes of [sound], or null where nothing plays: a melodic instrument where no chord sounds. */
    fun notesOf(sound: BackingSound): List<Int>? {
        drumKeyOf(instrument)?.let { return listOf(it) }
        val chord = sound.chord?.let(chordOf) ?: return null
        return when (val strike = sound.strike) {
            is BackingSound.Strike.Role -> listOf(roleNoteOf(chord.chord, strike.role, roleLowestOf(instrument)))
            BackingSound.Strike.Chord -> when (instrument) {
                BackingInstrument.BASS -> listOf(roleNoteOf(chord.chord, BackingRole.ROOT, BASS_LOWEST))
                BackingInstrument.GUITAR -> (chord.guitarNotes ?: voiced(chord, GUITAR_CHORD_LOWEST)).strokedAs(sound)
                BackingInstrument.UKULELE, BackingInstrument.MANDOLIN, BackingInstrument.BANJO ->
                    voiced(chord, roleLowestOf(instrument)).strokedAs(sound)
                else -> voiced(chord, PAD_CHORD_LOWEST)
            }
        }
    }

    /**
     * The second string of each of [notes]' courses, as `InstrumentHit.partners` takes them: a mandolin's strings are
     * unison pairs, so each note is its own partner; no other instrument a style plays has courses.
     */
    fun partnersOf(notes: List<Int>): List<Int?> = if (instrument == BackingInstrument.MANDOLIN) notes else emptyList()

    private fun voiced(chord: SoundingChord, lowest: Int) = closeVoicingOf(chord.chord, lowest, previous).also { previous = it }
}

private fun List<Int>.strokedAs(sound: BackingSound) = if (sound.emphasis == BackingSound.Emphasis.UP) reversed() else this

private fun drumKeyOf(instrument: BackingInstrument) = when (instrument) {
    BackingInstrument.KICK -> 36
    BackingInstrument.SNARE -> 38
    BackingInstrument.HAT -> 42
    BackingInstrument.OPEN_HAT -> 46
    BackingInstrument.RIM -> 37
    BackingInstrument.CLAP -> 39
    BackingInstrument.LOW_TOM -> 45
    BackingInstrument.MID_TOM -> 47
    BackingInstrument.HIGH_TOM -> 50
    BackingInstrument.CRASH -> 49
    BackingInstrument.RIDE -> 51
    BackingInstrument.SHAKER -> 82
    BackingInstrument.TAMBOURINE -> 54
    BackingInstrument.COWBELL -> 56
    else -> null
}

private fun roleLowestOf(instrument: BackingInstrument) = when (instrument) {
    BackingInstrument.BASS -> BASS_LOWEST
    BackingInstrument.GUITAR -> GUITAR_ROLE_LOWEST
    BackingInstrument.UKULELE -> UKULELE_LOWEST
    BackingInstrument.MANDOLIN -> MANDOLIN_LOWEST
    BackingInstrument.BANJO -> BANJO_LOWEST
    else -> PAD_ROLE_LOWEST
}

/** E1, a bass's open low string: its root is in the octave from there up. */
private const val BASS_LOWEST = 28

/** E2, a guitar's open low string, where a boom-chuck's bass note is picked. */
private const val GUITAR_ROLE_LOWEST = 40

/** E3: a close chord from there up sits where a guitar's open shapes do. */
private const val GUITAR_CHORD_LOWEST = 52

/** C4, a ukulele's lowest string in its usual re-entrant tuning: its chords and its roles from there up. */
private const val UKULELE_LOWEST = 60

/** G3, a mandolin's open low course. */
private const val MANDOLIN_LOWEST = 55

/** D3, a five-string banjo's open low string. */
private const val BANJO_LOWEST = 50

private const val PAD_ROLE_LOWEST = 48

/** F3: a close chord from there up sits under a voice without crowding a bass. */
private const val PAD_CHORD_LOWEST = 53

/** The engine's voice this instrument is played on. */
internal val BackingInstrument.voice
    get() = when (this) {
        BackingInstrument.BASS -> InstrumentVoice.BASS
        BackingInstrument.GUITAR -> InstrumentVoice.GUITAR
        BackingInstrument.UKULELE -> InstrumentVoice.UKULELE
        BackingInstrument.MANDOLIN -> InstrumentVoice.MANDOLIN
        BackingInstrument.BANJO -> InstrumentVoice.BANJO
        BackingInstrument.PAD -> InstrumentVoice.PAD
        BackingInstrument.KEYS -> InstrumentVoice.ELECTRIC_PIANO
        BackingInstrument.ORGAN -> InstrumentVoice.ORGAN
        BackingInstrument.VIBRAPHONE -> InstrumentVoice.VIBRAPHONE
        BackingInstrument.MARIMBA -> InstrumentVoice.MARIMBA
        else -> InstrumentVoice.DRUMS
    }
