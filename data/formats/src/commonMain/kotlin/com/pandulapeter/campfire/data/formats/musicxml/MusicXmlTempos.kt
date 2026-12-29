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

import com.pandulapeter.campfire.data.formats.document.XmlElement
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Companion.TICKS_PER_QUARTER
import kotlin.math.roundToLong

/** The tempos a score names in numbers: as a metronome mark counts one, else as the quarter notes the score plays at. */
internal object MusicXmlTempos {

    /** What a score naming no tempo is played at before the first it does name. */
    val UNNAMED = MusicXmlScore.Tempo(beat = TICKS_PER_QUARTER, perMinute = "120")

    private val DIGITS = Regex("\\d+(?:\\.\\d+)?")

    /** The first tempo of the opening [measures], a metronome mark before any the score only plays at. */
    fun opening(measures: List<XmlElement>): MusicXmlScore.Tempo? {
        val directions = measures.flatMap { it.childrenNamed("direction") }
        return directions.firstNotNullOfOrNull(::marked)
            ?: (directions.mapNotNull { it.child("sound") } + measures.flatMap { it.childrenNamed("sound") }).firstNotNullOfOrNull(::played)
    }

    /**
     * Whether a part's [measures] show every tempo they set past its opening. One only played (a "rit." written out beat by
     * beat, a hidden return after it) can be neither written, since ABC would print it over the staff, nor left out alone,
     * since the shown one before it would then never end.
     */
    fun areShown(measures: List<XmlElement>): Boolean = measures.withIndex().all { (index, measure) ->
        val elements = if (index == 0) measure.children.dropWhile { it.localName != "note" } else measure.children
        elements.all { element ->
            when (element.localName) {
                "sound" -> played(element) == null
                "direction" -> shown(element) != null || (marked(element) ?: element.child("sound")?.let(::played)) == null
                else -> true
            }
        }
    }

    /** The tempo a `<direction>` of the score shows, by a metronome mark or by words it plays at one, or null. */
    fun shown(direction: XmlElement): MusicXmlScore.Tempo? {
        val types = direction.childrenNamed("direction-type").flatMap { it.children }.filter { it.attribute("print-object") != "no" }
        return marked(direction).takeIf { types.any { it.localName == "metronome" } }
            ?: direction.child("sound")?.takeIf { types.any { it.localName == "words" && it.text.isNotBlank() } }?.let(::played)
    }

    private fun played(sound: XmlElement): MusicXmlScore.Tempo? = sound.attribute("tempo")?.trim()?.takeIf { DIGITS.matches(it) }
        ?.let { (it.toDouble() * 100).roundToLong() / 100.0 }?.takeIf { it > 0 }
        ?.let { MusicXmlScore.Tempo(beat = TICKS_PER_QUARTER, perMinute = if (it % 1 == 0.0) "${it.toLong()}" else "$it") }

    private fun marked(direction: XmlElement) = direction.childrenNamed("direction-type").flatMap { it.childrenNamed("metronome") }.firstNotNullOfOrNull { metronome ->
        val perMinute = metronome.child("per-minute")?.text?.let(DIGITS::find)?.value?.takeIf { it.toDouble() > 0 } ?: return@firstNotNullOfOrNull null
        val beat = metronome.value("beat-unit")?.let(MusicXmlNoteReader.TYPES::get) ?: return@firstNotNullOfOrNull null
        MusicXmlScore.Tempo(beat = MusicXmlNoteReader.dotted(beat, dots = metronome.childrenNamed("beat-unit-dot").size), perMinute = perMinute)
    }
}
