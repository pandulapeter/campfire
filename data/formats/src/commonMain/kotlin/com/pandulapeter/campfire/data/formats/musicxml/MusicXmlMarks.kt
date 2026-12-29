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

/** The rehearsal marks, words, jumps, and shown tempo of a `<direction>`; dynamics are left out. */
internal object MusicXmlMarks {

    /** Past any mark a score prints over its staff: a paragraph of performance notes would run over the page. */
    private const val MAX_TEXT_LENGTH = 40

    fun of(direction: XmlElement, position: Int): List<MusicXmlScore.Mark> {
        val types = direction.childrenNamed("direction-type").flatMap { it.children }
        val onset = position
        val words = types.filter { it.localName == "rehearsal" || it.localName == "words" }.joinToString(" ") { it.text }.oneLine()
        val sound = direction.child("sound")
        val jump = sound?.let { jumpOf(it, words.orEmpty()) }
        val isTempo = sound?.attribute("tempo") != null || types.any { it.localName == "metronome" }
        return listOfNotNull(
            words?.takeIf { jump == null && !isTempo && it.length <= MAX_TEXT_LENGTH }?.let { MusicXmlScore.Mark(onset, text = it) },
            jump?.let { MusicXmlScore.Mark(onset, decoration = it) },
            MusicXmlTempos.shown(direction)?.let { MusicXmlScore.Mark(onset, tempo = it) },
        ) + types.mapNotNull { type -> type.localName.takeIf { it == "segno" || it == "coda" } }.map { MusicXmlScore.Mark(onset, decoration = it) }
    }

    /** The decoration abc2svg draws and plays for the jump [sound] makes, whose [words] say where it ends. */
    fun jumpOf(sound: XmlElement, words: String): String? {
        val end = when {
            words.contains("fine", ignoreCase = true) -> "alfine"
            words.contains("coda", ignoreCase = true) -> "alcoda"
            else -> ""
        }
        return when {
            sound.attribute("dacapo") == "yes" -> "D.C.$end"
            sound.attribute("dalsegno") != null -> "D.S.$end"
            sound.attribute("tocoda") != null -> "dacoda"
            sound.attribute("fine") != null -> "fine"
            else -> null
        }
    }
}
