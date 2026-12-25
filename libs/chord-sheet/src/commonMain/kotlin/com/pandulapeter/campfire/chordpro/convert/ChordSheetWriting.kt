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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isLatinChordBeyondNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens

/**
 * How a book writes its songs, read from all of them at once: a short song often shows too little to say it (a row of
 * bare notes is as likely sung, a bare name in small letters is a major or a minor chord), and is read as the others are.
 *
 * @property spelling The names it spells its own way ([ChordSheetSpellings]).
 * @property isBareMinor Whether a bare Latin name in small letters is its minor chord.
 * @property hasFlatB Whether it calls the natural B `H`, so that a `B` of its songs may be flat.
 * @property isMinusMinor Whether a minus behind a name is its minor.
 * @property isLatin Whether it names its chords in Latin.
 * @property isBehindWords Whether it prints them behind the words of each line ([ChordSheetChordsBehind]).
 * @property isPlayed Whether its songs have rows of chords, so that one alone over a lyric is one too.
 * @property columnWidth How far the text of any of its songs reaches in the columns it fills, or null where none fills any.
 */
internal class ChordSheetWriting(
    private val spelling: ChordSheetSpelling?,
    private val isBareMinor: Boolean,
    private val hasFlatB: Boolean,
    val isMinusMinor: Boolean,
    val isLatin: Boolean,
    val isBehindWords: Boolean,
    val isPlayed: Boolean,
    val columnWidth: Double?,
) {
    /** The spelling of the song of [lines]: the one it shows, its book's deciding what it leaves open. */
    fun spellingOf(lines: List<Rendered>): ChordSheetSpelling? {
        val own = ChordSheetSpellings.of(lines, isBareMinor) ?: spelling
        return if (hasFlatB && isFlatIn(lines)) ChordSheetSpellings.withFlatB(own) else own
    }

    /**
     * Whether a `B` of the song of [lines] is flat, as its book's may be, by the chords of keys with flats outnumbering those
     * of keys with sharps beside it: the song may have come with the English names of where it was copied from, and one
     * writing `Bb` or `H` tells its two apart itself.
     */
    private fun isFlatIn(lines: List<Rendered>): Boolean {
        val names = lines.filter { ChordSheetSpellings.isRow(it.text) }.flatMap { line -> tokens(line.text).map { it.text } }
            .filter { rowChord(it) || ChordSheetSpellings.any.nameOf(it) != null }
        return names.none(ownB::containsMatchIn) && names.count(sharpSide::containsMatchIn) < names.count(flatSide::containsMatchIn)
    }

    companion object {
        fun of(songs: List<List<Rendered>>): ChordSheetWriting {
            val written = songs.flatten()
            val behind = ChordSheetChordsBehind.rowsOf(written)
            val lines = written + behind
            val spelling = ChordSheetSpellings.of(lines)
            val songSpellings = songs.mapNotNull { ChordSheetSpellings.of(it + ChordSheetChordsBehind.rowsOf(it)) }
            fun read(lines: List<Rendered>) = lines.filter(ChordSheetLooseRows::isReadable).map { ChordSheetLooseRows.read(it.text, spelling = spelling) }
            fun namesOf(rows: List<ChordSheetLooseRows.Row?>) = rows.mapNotNull { row -> row?.words?.map { it.text }?.filter(::rowChord)?.takeIf { it.size > 1 } }
            val read = read(lines)
            val rows = namesOf(read)
            // One word of a song (`Sim`, `Rem`) says nothing of a whole book.
            val latin = rows.count { row -> row.any(::isLatinChordBeyondNote) }
            val roots = songs.map { song -> namesOf(read(song + ChordSheetChordsBehind.rowsOf(song))).flatten().mapTo(HashSet()) { it.first().uppercaseChar() } }
            val german = roots.count { 'H' in it }
            return ChordSheetWriting(
                spelling = spelling,
                isBareMinor = songSpellings.count { it.nameOf("mi") == "Mim" }.let { minors -> minors >= FEWEST_ROWS && minors > songSpellings.count { it.nameOf("mi") == "Mi" } * 3 },
                // A book of songs from everywhere holds a few written with an `H` among many that call that note B.
                hasFlatB = german >= FEWEST_ROWS && german > roots.count { 'B' in it && 'H' !in it },
                isMinusMinor = ChordSheetLooseRows.isMinusMinor(read),
                isLatin = latin >= FEWEST_ROWS && latin * 2 > rows.count { row -> row.any { !ChordSheetChordWords.isBareLatinNote(it) } },
                isBehindWords = behind.isNotEmpty(),
                isPlayed = rows.size >= maxOf(FEWEST_ROWS, songs.size),
                columnWidth = songs.mapNotNull(LineFeatures::filledColumnWidth).maxOrNull(),
            )
        }

        private const val FEWEST_ROWS = 3
        private val ownB = Regex("^[Hh]|\\bB[b\u266d]")
        private val sharpSide = Regex("^(?:[Ee](?!s(?!us)|b)|[FfCcGg](?:#|is))")
        private val flatSide = Regex("^(?:[Ff](?!#|is)|(?:[DGC]m(?!a)|[dgc])(?!#|is)|[Ee](?:s(?!us)|b))")
    }
}
