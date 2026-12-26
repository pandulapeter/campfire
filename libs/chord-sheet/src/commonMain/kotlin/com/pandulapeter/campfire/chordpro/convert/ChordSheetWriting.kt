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

/**
 * How a book writes its songs, read from all of them at once: a short song often shows too little to say it (a row of
 * bare notes is as likely sung, a bare name in small letters is a major or a minor chord), and is read as the others are.
 *
 * @property spelling The names it spells its own way ([ChordSheetSpellings]).
 * @property smallLatin The spelling of its songs that show none and name no row by letters, where enough of the others write
 *   Latin names in small letters: a row or two in letters, which hides that from [spelling], says nothing of those.
 * @property isBareMinor Whether a bare Latin name in small letters is its minor chord.
 * @property isOfH Whether it calls the natural B `H`, so that a `B` of its songs may be flat ([ChordSheetFlatB]).
 * @property isMinusMinor Whether a minus behind a name is its minor.
 * @property isLatin Whether it names its chords in Latin.
 * @property isBehindWords Whether it prints them behind the words of each line ([ChordSheetChordsBehind]).
 * @property isPlayed Whether its songs have rows of chords, so that one alone over a lyric is one too.
 * @property columnWidth How far the text of any of its songs reaches in the columns it fills, or null where none fills any.
 * @property wrapping How its lines open and end, which tells the rest of a wrapped one.
 */
internal class ChordSheetWriting(
    private val spelling: ChordSheetSpelling?,
    private val smallLatin: ChordSheetSpelling?,
    private val isBareMinor: Boolean,
    val isOfH: Boolean,
    val isMinusMinor: Boolean,
    val isLatin: Boolean,
    val isBehindWords: Boolean,
    val isPlayed: Boolean,
    val columnWidth: Double?,
    val wrapping: ChordSheetWrappedLines.Habits,
) {
    /** The spelling of the song of [lines]: the one it shows, its book's deciding what it leaves open. */
    fun spellingOf(lines: List<Rendered>): ChordSheetSpelling? =
        ChordSheetSpellings.of(lines, isBareMinor) ?: smallLatin?.takeUnless { ChordSheetSpellings.hasLetterRows(lines) } ?: spelling

    companion object {
        /**
         * The spelling a document of [pages] is cut into its songs by: the one all of it shows, or small Latin names where
         * enough of its pages do, whatever row in letters another one has.
         */
        fun spellingOfPages(pages: List<List<Rendered>>): ChordSheetSpelling? = ChordSheetSpellings.of(pages.flatten())
            ?: ChordSheetSpellings.smallLatin(isBareMinor = false).takeIf { pages.count { ChordSheetSpellings.isSmallLatin(ChordSheetSpellings.of(it)) } >= FEWEST_ROWS }

        /** The writing of the book of [songs], each of them read first, with a [pause] between, since a line keeps what it was asked. */
        suspend fun of(songs: List<List<Rendered>>, pause: suspend () -> Unit): ChordSheetWriting {
            val songLines = songs.map { song ->
                pause()
                song + ChordSheetChordsBehind.rowsOf(song)
            }
            val songSpellings = songLines.mapNotNull { song ->
                pause()
                ChordSheetSpellings.of(song)
            }
            val written = songs.flatten()
            val behind = ChordSheetChordsBehind.rowsOf(written)
            val lines = written + behind
            val spelling = ChordSheetSpellings.of(lines)
            val isBareMinor = songSpellings.count { it.nameOf("mi") == "Mim" }.let { minors -> minors >= FEWEST_ROWS && minors > songSpellings.count { it.nameOf("mi") == "Mi" } * 3 }
            val smallLatin = if (ChordSheetSpellings.isSmallLatin(spelling) || songSpellings.count(ChordSheetSpellings::isSmallLatin) < FEWEST_ROWS) null else ChordSheetSpellings.smallLatin(isBareMinor)
            suspend fun read(lines: List<Rendered>) = lines.filter(ChordSheetLooseRows::isReadable).mapIndexed { index, line ->
                if (index % LINES_BETWEEN_PAUSES == 0) pause()
                ChordSheetLooseRows.read(line.text, spelling = smallLatin ?: spelling)
            }
            fun namesOf(rows: List<ChordSheetLooseRows.Row?>) = rows.mapNotNull { row -> row?.words?.map { it.text }?.filter(::rowChord)?.takeIf { it.size > 1 } }
            val read = read(lines)
            val rows = namesOf(read)
            // One word of a song (`Sim`, `Rem`) says nothing of a whole book.
            val latin = rows.count { row -> row.any(::isLatinChordBeyondNote) }
            val roots = songLines.map { song -> namesOf(read(song)).flatten().mapTo(HashSet()) { it.first().uppercaseChar() } }
            val german = roots.count { 'H' in it }
            return ChordSheetWriting(
                spelling = spelling,
                smallLatin = smallLatin,
                isBareMinor = isBareMinor,
                // A book of songs from everywhere holds a few written with an `H` among many that call that note B.
                isOfH = german >= FEWEST_ROWS && german > roots.count { 'B' in it && 'H' !in it },
                isMinusMinor = ChordSheetLooseRows.isMinusMinor(read),
                isLatin = latin >= FEWEST_ROWS && latin * 2 > rows.count { row -> row.any { !ChordSheetChordWords.isBareLatinNote(it) } },
                isBehindWords = behind.isNotEmpty(),
                isPlayed = rows.size >= maxOf(FEWEST_ROWS, songs.size),
                columnWidth = songs.mapNotNull(ChordSheetWrappedLines::columnWidthOf).maxOrNull(),
                wrapping = ChordSheetWrappedLines.habitsOf(songs),
            )
        }

        private const val FEWEST_ROWS = 3
        private const val LINES_BETWEEN_PAUSES = 128
    }
}
