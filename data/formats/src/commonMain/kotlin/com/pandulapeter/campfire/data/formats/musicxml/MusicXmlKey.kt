/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

/** A key signature of [fifths] sharps (flats where negative) and the mode it is read in (`major`, `minor`, `dorian`, …). */
class MusicXmlKey(val fifths: Int, private val mode: String) {

    /** The tonic, with an `m` after it for the modes whose tonic chord is minor: how a `{key}` directive names a key. */
    val name get() = tonic + if (mode in MINOR_MODES) "m" else ""

    /** The key as an ABC `K:` field names it. */
    val abc get() = tonic + ABC_MODES[mode].orEmpty()

    private val tonic get() = noteName(fifths + (MODE_OFFSETS[mode] ?: 0))

    /** How many semitones the signature moves [step] by. */
    fun alterOf(step: Char): Int {
        val position = FIFTHS.indexOf(step)
        return if (fifths >= 0) (if (position < fifths) 1 else 0) else (if (position >= FIFTHS.length + fifths) -1 else 0)
    }

    internal fun transposed(semitones: Int) = if (semitones % 12 == 0) this else MusicXmlKey(fifths + fifthsShift(semitones), mode)

    /** How far around the circle of fifths a transposition by [semitones] moves this key, to the signature with the fewest accidentals. */
    internal fun fifthsShift(semitones: Int): Int {
        if (semitones % 12 == 0) return 0
        return (fifths + 7 * semitones + 5).mod(12) - 5 - fifths
    }

    companion object {
        private const val FIFTHS = "FCGDAEB"
        private val MODE_OFFSETS = mapOf("lydian" to -1, "mixolydian" to 1, "dorian" to 2, "minor" to 3, "aeolian" to 3, "phrygian" to 4, "locrian" to 5)
        private val ABC_MODES = mapOf("lydian" to "lyd", "mixolydian" to "mix", "dorian" to "dor", "minor" to "m", "aeolian" to "m", "phrygian" to "phr", "locrian" to "loc")
        private val MINOR_MODES = setOf("dorian", "minor", "aeolian", "phrygian", "locrian")

        /** The note [position] fifths above C (`1` is G, `-2` Bb). */
        internal fun noteName(position: Int): String {
            val accidentals = (position + 1).floorDiv(FIFTHS.length)
            return FIFTHS[(position + 1).mod(FIFTHS.length)] + if (accidentals >= 0) "#".repeat(accidentals) else "b".repeat(-accidentals)
        }

        /** Where the note [step] altered by [alter] semitones stands on the circle of fifths, C being 0. */
        internal fun positionOf(step: Char, alter: Int) = FIFTHS.indexOf(step) - 1 + alter * FIFTHS.length
    }
}
