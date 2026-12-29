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

/** The tempos a score names in numbers: as a metronome mark counts one, else as the quarter notes the score plays at. */
internal object MusicXmlTempos {

    private val DIGITS = Regex("\\d+(?:\\.\\d+)?")

    /** The first tempo of the opening [measures], a metronome mark before any the score only plays at. */
    fun opening(measures: List<XmlElement>): MusicXmlScore.Tempo? {
        val directions = measures.flatMap { it.childrenNamed("direction") }
        return directions.firstNotNullOfOrNull(::marked)
            ?: (directions.mapNotNull { it.child("sound") } + measures.flatMap { it.childrenNamed("sound") }).firstNotNullOfOrNull(::played)
    }

    /** The tempo a `<direction>` sets, if any. */
    fun of(direction: XmlElement): MusicXmlScore.Tempo? = marked(direction) ?: direction.child("sound")?.let(::played)

    /** The tempo a `<sound>` sets, if any. */
    fun played(sound: XmlElement): MusicXmlScore.Tempo? = sound.attribute("tempo")?.trim()?.takeIf { DIGITS.matches(it) && it.toDouble() > 0 }
        ?.let { MusicXmlScore.Tempo(beat = TICKS_PER_QUARTER, perMinute = it.removeSuffix(".0")) }

    private fun marked(direction: XmlElement) = direction.childrenNamed("direction-type").flatMap { it.childrenNamed("metronome") }.firstNotNullOfOrNull { metronome ->
        val perMinute = metronome.child("per-minute")?.text?.let(DIGITS::find)?.value?.takeIf { it.toDouble() > 0 } ?: return@firstNotNullOfOrNull null
        val beat = metronome.value("beat-unit")?.let(MusicXmlNoteReader.TYPES::get) ?: return@firstNotNullOfOrNull null
        MusicXmlScore.Tempo(beat = MusicXmlNoteReader.dotted(beat, dots = metronome.childrenNamed("beat-unit-dot").size), perMinute = perMinute)
    }
}
