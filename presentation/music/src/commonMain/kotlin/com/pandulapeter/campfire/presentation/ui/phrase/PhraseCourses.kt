/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.phrase

import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning
import com.pandulapeter.campfire.tuner.api.model.StringCourses

/**
 * How far above each open string of [tuning] its course's second string is (12 for a twelve-string's four lowest, 0
 * for a unison pair), in the same order, as the tuner's [StringCourses.partnersOf] strings it; null for single strings.
 */
internal fun courseOffsetsOf(courses: StringCourses, tuning: InstrumentTuning?): List<Int>? =
    tuning?.let { courses.partnersOf(it)?.zip(it.strings) { partner, string -> partner - string } }

/**
 * The second string of each course [this] shape sounds on [tuning]'s strings above [capo], in the order of
 * `soundingNotes` (strum order, muted strings left out), fretted where its string is: null for every note where the
 * instrument has single strings, and empty for a keyboard.
 */
internal fun ChordVoicing.soundingPartners(tuning: ChordTuning, capo: Int, courses: StringCourses): List<Int?> = when (this) {
    is ChordVoicing.Fretted -> {
        val offsets = courseOffsetsOf(courses, InstrumentTuning.fromId(tuning.id))?.takeIf { it.size == tuning.strings.size }
        frets.withIndex().mapNotNull { (string, fret) ->
            val open = tuning.strings.getOrNull(string)
            if (fret == null || open == null) null else listOf(offsets?.get(string)?.let { open + capo + fret + it })
        }.flatten()
    }
    is ChordVoicing.Keys -> emptyList()
}

/**
 * The second string of the course each of a scale's [notes] is played on, the way a player plays them in the first
 * position: on the highest string not above the note (the lowest for one under every string), so a twelve-string's
 * scale over middle C sounds on its unison courses and one down in the bass on its octave courses. Null for every note
 * where the instrument has single strings.
 */
internal fun scalePartnersOf(notes: List<Int>, courses: StringCourses, tuning: InstrumentTuning?): List<Int?> {
    val offsets = courseOffsetsOf(courses, tuning) ?: return notes.map { null }
    val strings = tuning?.strings.orEmpty()
    return notes.map { note ->
        val string = strings.indices.filter { strings[it] <= note }.maxByOrNull { strings[it] } ?: strings.indices.minBy { strings[it] }
        note + offsets[string]
    }
}
