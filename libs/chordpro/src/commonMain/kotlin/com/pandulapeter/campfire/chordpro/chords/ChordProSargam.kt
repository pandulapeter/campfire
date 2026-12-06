/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.chords

import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ACCIDENTALS
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.NOTE_COUNT

/**
 * The chords of a song named by the swaras of its key, as [ChordNotation.SARGAM] shows them: `Sa` is the key's own note,
 * a minor key's included, as it is for a singer who tunes Sa to the song.
 *
 * - The twelve steps are `Sa re Re ga Ga Ma Ma# Pa dha Dha ni Ni`: a komal (flat) swara is its syllable in small
 *   letters, the typed form of the Bhatkhande line under it, and tivra Ma, the one raised swara, is `Ma#`, drawn `Ma♯`:
 *   the case of a syllable already says komal, and the apostrophe some write it with reads as the upper octave.
 *   Neither the Bhatkhande line nor its tick is a combining mark here, which would put two characters in one column.
 * - The quality and the extensions follow as the file writes them, as in the Latin notation (`Rem7`, `Pa7`, `nimaj7`),
 *   and a bass note is a swara too (`Pa/Ni`).
 */
internal object ChordProSargam {

    /**
     * [name], a chord in the standard notation, named by the swara of the key on [tonic] its root stands on, its bass
     * by the swara it stands on. A word that is no chord name (`N.C.`, a `[Chorus 2x]`) is returned as it was.
     */
    fun name(name: String, tonic: Int): String {
        if (!ChordProChordNames.isChordName(name)) return name
        val isParenthesized = name.length > 2 && name.first() == '(' && name.last() == ')'
        val notes = ChordProChordNames.notes(name)
        val root = notes.first()
        val rootLength = if (root.getOrNull(1)?.let { it in ACCIDENTALS } == true) 2 else 1
        val rootSwara = swaraOf(root, tonic) ?: return name
        // The bass keeps no case of its own: a lowercase one (`D/f#`) is a note like any other, and the case of a swara
        // says whether it is komal.
        val bass = notes.getOrNull(1)?.let { swaraOf(it, tonic) ?: it }
        val renamed = rootSwara + root.substring(rootLength) + (bass?.let { "/$it" } ?: "")
        return if (isParenthesized) "($renamed)" else renamed
    }

    /**
     * Whether [word] is a chord written as a swara of a key: a swara, then whatever the rest of a chord name may be
     * (checked by putting a `C` in its place) but a sign of its own or a bass in letters, and a swara after a `/`.
     */
    fun isDegree(word: String): Boolean {
        val name = word.removeSurrounding("(", ")")
        val slash = name.lastIndexOf('/')
        val chord = if (slash >= 0 && swaraEnd(name, slash + 1) == name.length) name.substring(0, slash) else name
        val rest = chord.substring(swaraEnd(chord, 0) ?: return false)
        if (rest.firstOrNull()?.let { it in ACCIDENTALS } == true) return false
        val standard = "C$rest"
        return ChordProChordNames.isChordName(standard) && ChordProChordNames.notes(standard).size == 1
    }

    private fun swaraOf(note: String, tonic: Int) = ChordProChords.pitchClass(note)?.let { swaras[(it - tonic).mod(NOTE_COUNT)] }

    /** The end of the swara written at [start] of [text], `Ma♯` as signed included, or null where there is none. */
    private fun swaraEnd(text: String, start: Int) = readSwaras.firstOrNull { text.startsWith(it, start) }?.let { start + it.length }

    private val swaras = listOf("Sa", "re", "Re", "ga", "Ga", "Ma", "Ma#", "Pa", "dha", "Dha", "ni", "Ni")
    private val readSwaras = (swaras + "Ma♯").sortedByDescending { it.length }
}
