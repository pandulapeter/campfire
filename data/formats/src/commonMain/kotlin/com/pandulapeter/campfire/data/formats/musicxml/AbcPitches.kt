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

import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Pitch

/**
 * Writes one voice's pitches with the accidentals ABC needs: a note sounds as its key signature has it, or as the last
 * accidental before it in the measure on the same line and octave has it (abc2svg keeps them per voice), and one held
 * over a bar line keeps its own without setting it for the rest of the measure.
 */
internal class AbcPitches {

    private var key = MusicXmlKey(0, "major")
    private val inMeasure = mutableMapOf<Pair<Char, Int>, Int>()

    fun startMeasure(newKey: MusicXmlKey?) {
        newKey?.let { key = it }
        inMeasure.clear()
    }

    /** [pitch] as ABC names it, [isHeld] where a tie from the note before leads into it. */
    fun write(pitch: Pitch, isHeld: Boolean): String {
        val letter = if (pitch.octave >= 5) pitch.step.lowercaseChar() + "'".repeat(pitch.octave - 5) else pitch.step + ",".repeat(4 - pitch.octave)
        if (pitch.isPercussion || isHeld) return letter
        val place = pitch.step to pitch.octave
        if (!pitch.isAccidentalShown && pitch.alter == (inMeasure[place] ?: key.alterOf(pitch.step))) return letter
        inMeasure[place] = pitch.alter
        return ACCIDENTALS.getValue(pitch.alter) + letter
    }

    private companion object {
        val ACCIDENTALS = mapOf(-2 to "__", -1 to "_", 0 to "=", 1 to "^", 2 to "^^")
    }
}
