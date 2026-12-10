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

import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.model.Chord
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.chordpro.voicings.soundingNotes
import kotlin.math.abs

/**
 * A chord as it sounds: [chord]'s pitch classes raised by the capo, and [guitarNotes], the notes of the guitar shape the
 * grid's name is fingered with above that capo (strum order), or null where no shape was found.
 */
internal data class SoundingChord(val chord: Chord, val guitarNotes: List<Int>?)

/**
 * The chord [name] sounds as above [capo]. A name `ChordProChords` cannot read but a shape is found for (a `{define}` of
 * `G*`) is the chord of the notes that shape sounds, its lowest note the root; one with neither is no chord, and nothing
 * plays it.
 */
internal fun soundingChordOf(name: String, capo: Int, guitarVoicingOf: (String) -> ChordVoicing?): SoundingChord? {
    val guitarNotes = guitarVoicingOf(name)?.soundingNotes(ChordTuning.GUITAR, capo)?.takeIf { it.isNotEmpty() }
    val chord = ChordProChords.parse(name)?.raisedBy(capo) ?: guitarNotes?.let(::chordOfNotes) ?: return null
    return SoundingChord(chord, guitarNotes)
}

/**
 * The note [role] names of [chord], the root in the octave from [lowest] up: the root (a slash chord's bass, the chord's
 * lowest note), the third, the fifth, the seventh (a diminished seventh's double-flat one included), or the chord's own
 * root an octave above the one the others are counted from, so a slash chord's root is heard over its bass. A role the
 * chord lacks plays the root, and a missing seventh the octave, so a style never plays a wrong note or nothing on a chord
 * it was not written for; except over a slash bass that is none of the chord's tones (G/F, C/Bb), which is the seventh
 * heard and keeps its own octave. A second, a fourth, or a sixth is the chord's own where it has one, else the one its
 * quality makes likeliest (the specification's table): never the root, since a plain triad has none of them. The song's
 * key is not consulted, so that a groove plays the same notes on the same chord in every song.
 */
internal fun roleNoteOf(chord: Chord, role: BackingRole, lowest: Int): Int {
    val bass = placed(chord.bass ?: chord.root, lowest)
    val root = placed(chord.root, lowest)
    val intervals = chord.intervals.map { it.mod(OCTAVE) }
    fun first(vararg candidates: Int) = candidates.firstOrNull { it in intervals }?.let { root + it }
    val missingSeventh = if ((bass - root).mod(OCTAVE) in intervals) root + OCTAVE else bass + OCTAVE
    return when (role) {
        BackingRole.ROOT -> bass
        BackingRole.SECOND -> first(MAJOR_SECOND, MINOR_SECOND) ?: (root + if (isDiminished(intervals)) MINOR_SECOND else MAJOR_SECOND)
        BackingRole.THIRD -> first(MAJOR_THIRD, MINOR_THIRD) ?: bass
        BackingRole.FOURTH -> first(FOURTH) ?: AUGMENTED_FOURTH.takeIf { it in intervals && FIFTH in intervals }?.let { root + it } ?: (root + FOURTH)
        BackingRole.FIFTH -> first(FIFTH, DIMINISHED_FIFTH, AUGMENTED_FIFTH) ?: bass
        BackingRole.SIXTH -> first(MAJOR_SIXTH) ?: MINOR_SIXTH.takeIf { it in intervals && FIFTH in intervals }?.let { root + it }
            ?: (root + if (MINOR_THIRD in intervals && MAJOR_THIRD !in intervals) MINOR_SIXTH else MAJOR_SIXTH)
        BackingRole.SEVENTH -> first(MINOR_SEVENTH, MAJOR_SEVENTH) ?: seventhOfDiminished(intervals)?.let { root + it } ?: missingSeventh
        BackingRole.OCTAVE -> root + OCTAVE
    }
}

/**
 * [chord] in close position, its lowest note from [lowest] up to an octave above it, a slash chord's bass under it: the
 * inversion nearest to [previous] (the notes the same track played last), so a progression moves each voice as little
 * as it can, as a player's hands do; the root position where nothing came before.
 */
internal fun closeVoicingOf(chord: Chord, lowest: Int, previous: List<Int>?): List<Int> {
    val tones = chord.intervals.map { (chord.root + it).mod(OCTAVE) }.distinct().ifEmpty { listOf(chord.root) }
    val candidates = tones.indices.map { inversion ->
        val rotated = tones.drop(inversion) + tones.take(inversion)
        stacked(rotated, placed(rotated.first(), lowest))
    }
    val voicing = if (previous.isNullOrEmpty()) candidates.first() else candidates.minBy { distance(it, previous) }
    val bass = chord.bass?.takeIf { it != voicing.first().mod(OCTAVE) } ?: return voicing
    return listOf(voicing.first() - (voicing.first() - bass).mod(OCTAVE).let { if (it == 0) OCTAVE else it }) + voicing
}

/** [pitchClasses] stacked upwards from [first], each note the next one above the one before. */
private fun stacked(pitchClasses: List<Int>, first: Int): List<Int> {
    val notes = mutableListOf(first)
    pitchClasses.drop(1).forEach { pitchClass -> notes += notes.last() + (pitchClass - notes.last()).mod(OCTAVE).let { if (it == 0) OCTAVE else it } }
    return notes
}

/** How far the voices move from [previous] to [next]: note by note where both have as many, else by their centers. */
private fun distance(next: List<Int>, previous: List<Int>): Double = if (next.size == previous.size) {
    next.zip(previous.sorted()) { a, b -> abs(a - b).toDouble() }.sum()
} else {
    abs(next.average() - previous.average()) * next.size
}

/** The note of [pitchClass] in the octave from [lowest] up. */
private fun placed(pitchClass: Int, lowest: Int) = lowest + (pitchClass - lowest).mod(OCTAVE)

private fun Chord.raisedBy(semitones: Int) = Chord(
    root = (root + semitones).mod(OCTAVE),
    intervals = intervals,
    bass = bass?.let { (it + semitones).mod(OCTAVE) },
)

private fun chordOfNotes(notes: List<Int>): Chord {
    val root = notes.min().mod(OCTAVE)
    return Chord(root = root, intervals = notes.map { (it - root).mod(OCTAVE) }.distinct().sorted())
}

/** A diminished seventh's seventh, a double-flat seventh that is the sixth's interval: only beside a diminished fifth. */
/** Whether [intervals] are a diminished chord's: a minor third and a diminished fifth, and no perfect fifth. */
private fun isDiminished(intervals: List<Int>) = MINOR_THIRD in intervals && DIMINISHED_FIFTH in intervals && FIFTH !in intervals

private fun seventhOfDiminished(intervals: List<Int>) = DIMINISHED_SEVENTH.takeIf { it in intervals && DIMINISHED_FIFTH in intervals && FIFTH !in intervals }

private const val OCTAVE = 12
private const val MINOR_SECOND = 1
private const val MAJOR_SECOND = 2
private const val MINOR_THIRD = 3
private const val MAJOR_THIRD = 4
private const val FOURTH = 5
private const val AUGMENTED_FOURTH = 6
private const val DIMINISHED_FIFTH = 6
private const val FIFTH = 7
private const val AUGMENTED_FIFTH = 8
private const val MINOR_SIXTH = 8
private const val MAJOR_SIXTH = 9
private const val DIMINISHED_SEVENTH = 9
private const val MINOR_SEVENTH = 10
private const val MAJOR_SEVENTH = 11
