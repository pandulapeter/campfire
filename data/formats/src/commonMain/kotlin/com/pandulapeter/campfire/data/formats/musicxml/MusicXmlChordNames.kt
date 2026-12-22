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

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.data.formats.document.XmlElement

/** Spells a `<harmony>` as the chord name `:libs:chordpro` reads. */
internal object MusicXmlChordNames {

    /**
     * The chord [harmony] names, its root and bass moved [fifthsShift] steps around the circle of fifths, or null where it
     * names none (a function in Roman numerals, `N.C.`). The score's own suffix wins where it reads as a chord, unless it
     * is only what follows a symbol (the 7 after a drawn triangle) of a kind that has a name here.
     */
    fun nameOf(harmony: XmlElement, fifthsShift: Int): String? {
        val kind = harmony.child("kind")
        val kindName = kind?.text?.trim().orEmpty()
        if (kindName == "none") return null
        val root = harmony.child("root")?.noteName("root", fifthsShift) ?: return null
        val bass = harmony.child("bass")?.noteName("bass", fifthsShift)?.let { "/$it" }.orEmpty()
        val degrees = harmony.children.filter { it.localName == "degree" }
        val written = kind?.takeIf { it.attribute("use-symbols") != "yes" || kindName !in SUFFIXES }?.attribute("text")?.trim().orEmpty().replace('♭', 'b').replace('♯', '#')
        val suffix = SUFFIXES[kindName].orEmpty()
        val candidates = listOfNotNull(
            written.takeIf { it.isNotEmpty() && degrees.isEmpty() },
            suffix + degrees.joinToString("") { degreeOf(it, hasSeventh = '7' in suffix || '9' in suffix || '1' in suffix) },
            suffix,
            "",
        )
        return candidates.map { root + it + bass }.firstOrNull(ChordProChordNames::isChordName)
    }

    private fun XmlElement.noteName(prefix: String, fifthsShift: Int): String? {
        val step = child("$prefix-step")?.text?.trim()?.singleOrNull()?.takeIf { it in 'A'..'G' } ?: return null
        val alter = child("$prefix-alter")?.number()?.coerceIn(-2, 2) ?: 0
        return MusicXmlKey.noteName(MusicXmlKey.positionOf(step, alter) + fifthsShift)
    }

    private fun degreeOf(degree: XmlElement, hasSeventh: Boolean): String {
        val value = degree.child("degree-value")?.text?.trim()?.toIntOrNull() ?: return ""
        val accidental = when (degree.child("degree-alter")?.number() ?: 0) {
            -1 -> "b"
            1 -> "#"
            else -> ""
        }
        return when (degree.child("degree-type")?.text?.trim()) {
            "subtract" -> "no$value"
            "add" -> if (accidental.isEmpty() || !hasSeventh) "add$accidental$value" else "$accidental$value"
            else -> "$accidental$value"
        }
    }

    /** MusicXML's kinds; the ones no chord name says (the augmented sixths, `pedal`, `Tristan`) keep only their root. */
    internal val SUFFIXES = mapOf(
        "major" to "",
        "minor" to "m",
        "augmented" to "aug",
        "diminished" to "dim",
        "dominant" to "7",
        "major-seventh" to "maj7",
        "minor-seventh" to "m7",
        "diminished-seventh" to "dim7",
        "augmented-seventh" to "aug7",
        "half-diminished" to "m7b5",
        "major-minor" to "mmaj7",
        "major-sixth" to "6",
        "minor-sixth" to "m6",
        "dominant-ninth" to "9",
        "major-ninth" to "maj9",
        "minor-ninth" to "m9",
        "dominant-11th" to "11",
        "major-11th" to "maj11",
        "minor-11th" to "m11",
        "dominant-13th" to "13",
        "major-13th" to "maj13",
        "minor-13th" to "m13",
        "suspended-second" to "sus2",
        "suspended-fourth" to "sus4",
        "power" to "5",
    )
}
