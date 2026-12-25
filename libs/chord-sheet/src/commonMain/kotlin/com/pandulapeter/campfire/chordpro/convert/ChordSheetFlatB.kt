/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.ascii
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChordName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.model.Chord

/**
 * Whether the `B` of a song is the German B flat. Read the wrong way it is a wrong chord in a right song, so the chords
 * beside it have to lean to flats, and something has to say that the song's names are German: its book, calling the natural
 * note `H`, or its own key, which its chords are out of with a natural B and in with a flat one. Where its page
 * names both in its own scale or tunes a string to `H` ([namesH]), nothing else has to, and the chords need only not speak
 * for the natural one, by leaning to sharps or by a key that holds it: a transposer lists every note, whichever the song
 * means. A song writing `Bb` or `H` tells its two apart itself.
 */
internal object ChordSheetFlatB {

    /** Whether each `B` of the song of [lines] is flat; [isBookOfH] is whether its book calls the natural one `H`, [isPageOfH] whether its page does. */
    fun isFlatIn(lines: List<Rendered>, isBookOfH: Boolean, isPageOfH: Boolean = false): Boolean {
        val names = lines.filter { ChordSheetLooseRows.isReadable(it) && ChordSheetSpellings.isRow(it.text) }.flatMap { line -> tokens(line.text.replace('|', ' ')).map { ascii(it.text) } }
            .filter { rowChord(it) || ChordSheetSpellings.any.nameOf(it) != null }
        if (names.any(ownB::containsMatchIn)) return false
        val lean = names.count(flatSide::containsMatchIn) - names.count(sharpSide::containsMatchIn)
        if (isPageOfH) return lean >= 0 && !isKeyWithNaturalB(names)
        if (lean <= 0) return false
        return isBookOfH || isKeyWithFlatB(names)
    }

    /**
     * Whether [lines], a page's, call the natural B `H`: the twelve notes in a row naming both (the buttons a page transposes
     * by, one a line or several), or a guitar's strings.
     */
    fun namesH(lines: List<String>): Boolean {
        if (lines.any(stringsOfH::containsMatchIn)) return true
        val run = ArrayDeque<String>()
        for (word in lines.asSequence().flatMap { it.split(noteGap) }.filter(String::isNotEmpty)) {
            if (!note.matches(word)) {
                run.clear()
                continue
            }
            run += word
            if (run.size > OCTAVE) run.removeFirst()
            if (run.size == OCTAVE && "B" in run && "H" in run && run.distinct().size == OCTAVE) return true
        }
        return false
    }

    /**
     * Whether the [names], enough of them to tell a key by, fit one better by more than half of their Bs with each a B flat,
     * and hold none of the sharp side's own chords (F#, C#, E major), beside which a B is natural. A song out of any key
     * else reads as well either way.
     */
    private fun isKeyWithFlatB(names: List<String>): Boolean {
        if (names.size < FEWEST_CHORDS || names.any { "A#" in it }) return false
        val chords = triadsOf(names)
        if (chords.any { (root, isMinor) -> root == F_SHARP || root == C_SHARP || root == E && !isMinor }) return false
        return (fit(withFlatB(chords)) - fit(chords)) * 2 > chords.count { it.first == B }
    }

    /**
     * Whether a major key holds more of the [names] with each B natural than any does with each flat, as D major holds
     * `D  G  A  Bm`. A minor key's fifth counts for the flat one alone (the `A7` of `Dm  A7  B  A7`): any song of C and G
     * would hold a natural B by it.
     */
    private fun isKeyWithNaturalB(names: List<String>) = triadsOf(names).let { chords -> fit(chords, fifth = null) > fit(withFlatB(chords)) }

    /** The [names] by their roots, each with whether it is a minor chord. */
    private fun triadsOf(names: List<String>) = names.mapNotNull(::chordOf).map { it.root to (MINOR_THIRD in it.intervals) }

    private fun withFlatB(chords: List<Pair<Int, Boolean>>) = chords.map { (root, isMinor) -> (if (root == B) B - 1 else root) to isMinor }

    /**
     * Whether the `B` under [name], a slash chord of a song whose `B` is flat, is so too: where the chord itself holds the note
     * (`Gm7/B`). Under any other the bass is as likely the natural one it leads down to (`C  C/B  Am`).
     */
    fun isFlatBass(name: String): Boolean {
        if (!name.endsWith("/B")) return false
        val notes = chordOf(name.dropLast(2))?.let { chord -> chord.intervals.map { (chord.root + it) % OCTAVE } }.orEmpty()
        // A sharp ninth (`G7#9/B`) is the flat note beside the natural one.
        return B - 1 in notes && B !in notes
    }

    /** The chord of a row's [name] in any spelling, one in small letters a minor. */
    private fun chordOf(name: String): Chord? {
        val usual = rowChordName(ChordSheetSpellings.any.nameOf(name) ?: name).removeSurrounding("(", ")")
        val chord = ChordProChords.parse((ChordProChordNames.latinExpanded(usual) ?: usual).replaceFirstChar(Char::uppercaseChar)) ?: return null
        return if (usual.first().isLowerCase()) chord.copy(intervals = chord.intervals.map { if (it == MAJOR_THIRD) MINOR_THIRD else it }) else chord
    }

    /** How many of [chords] the key they fit best holds, a minor one with its major [fifth] unless that is null. */
    private fun fit(chords: List<Pair<Int, Boolean>>, fifth: Pair<Int, Boolean>? = minorFifth) = (0 until OCTAVE).maxOf { tonic ->
        val steps = chords.map { (root, isMinor) -> (root - tonic).mod(OCTAVE) to isMinor }
        steps.count { it in scale } + steps.count { it == fifth }
    }

    private val note = Regex("[A-H][#b\u266f\u266d]?")
    private val noteGap = Regex("[\\s,|/\u00b7-]+")
    private val stringsOfH = Regex("(?:^|[^\\p{L}])E[ ,-]{0,2}A[ ,-]{0,2}D[ ,-]{0,2}G[ ,-]{0,2}H[ ,-]{0,2}[Ee](?!\\p{L})")
    private val ownB = Regex("^[Hh]|\\bBb")
    private val sharpSide = Regex("^(?:[Ee](?!s(?!us)|b)|[FfCcGg](?:#|is))")
    private val flatSide = Regex("^(?:[Ff](?!#|is)|(?:[DGC]m(?!a)|[dgc])(?!#|is)|[Ee](?:s(?!us)|b))")

    /** The triads of a major key, and of the minor one on its sixth, by their steps from its tonic. */
    private val scale = setOf(0 to false, 2 to true, 4 to true, 5 to false, 7 to false, 9 to true)
    private val minorFifth = 4 to false
    private const val FEWEST_CHORDS = 10
    private const val OCTAVE = 12
    private const val MINOR_THIRD = 3
    private const val MAJOR_THIRD = 4
    private const val C_SHARP = 1
    private const val E = 4
    private const val F_SHARP = 6
    private const val B = 11
}
