/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.selectors

/**
 * A song file's [text] as the player of the instrument named by [selectors] and every other reader reads it, for trying
 * what a sheet plays against it ([writtenInto]): a held stepper tries another value every few frames, so what does not
 * depend on the value is read once, when it is first asked for, and once for all the readers who read the text alike.
 */
class SongFileReadings(val text: String, val selectors: List<String>) {

    private val named = ChordProConditionals.selectorsIn(text)
    private val readings = mutableMapOf<List<String>?, SongFileReading>()

    internal val ofPlayer get() = of(selectors)

    /** Whether every reader reads the same changes of tempo in the body. */
    internal val isTempoReadAlike by lazy { (READERS + listOf(selectors)).distinctBy { it.among(named) }.map { of(it).tempoChanges }.distinct().size == 1 }

    private fun of(reader: List<String>?) = reader.among(named).let { key -> readings.getOrPut(key) { SongFileReading(text.readBy(key)) } }

    /**
     * Whether every reader but the player reads in [written] the capo and the tempo they read in [text], unless they read
     * the one that changed from the line the player read it from (or both read none, and share the one a save adds), which
     * the save changes for everyone reading it. A reader who reads both texts as the player does needs no asking.
     */
    internal fun isKeptForOthers(written: String): Boolean {
        val namedInEither = named + ChordProConditionals.selectorsIn(written)
        val player = selectors.among(namedInEither)
        return READERS.map { it.among(namedInEither) }.distinct().filter { it != player }.all { reader ->
            val before = of(reader)
            val after = PlayedValues.of(written, reader)
            (after.capo == before.values.capo || before.capoLine == ofPlayer.capoLine) && (after.tempo == before.values.tempo || before.tempoLine == ofPlayer.tempoLine)
        }
    }

    private companion object {

        /** Every reader a song file may be read by: as written, by nobody in particular, and by the player of each instrument. */
        val READERS: List<List<String>?> = listOf(null) + (UserPreferences.Instrument.entries.map { it.selectors } + listOf(emptyList())).distinct()

        /**
         * The same for every reader who reads a text alike, [named] being the selectors it names: those of the reader's own
         * among them. A text that names none is read by everybody as it is written.
         */
        fun List<String>?.among(named: Set<String>) = if (named.isEmpty()) null else this?.filter { it in named }
    }
}

/** A song file's [text] as one reader reads it, each answer worked out when it is first asked for. */
internal class SongFileReading(private val text: String) {

    val values by lazy { PlayedValues.of(text, null) }

    /** The line the reader reads the capo from, null for none. */
    val capoLine by lazy { lineOf { it.capo != null } }

    /** The line the reader reads the tempo from, null for none. */
    val tempoLine by lazy { lineOf { it.tempo != null } }

    /** The changes of tempo in the body. */
    val tempoChanges by lazy { ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Timing>().map { it.tempo } }

    val keyOfChords by lazy { keyOfChordsIn(text) }

    /** The first line that names a value ([isValue]), as the library reads it. */
    private fun lineOf(isValue: (ChordProMetadata) -> Boolean) =
        text.lines().indexOfFirst { isValue(ChordProParser.parseMetadata(it)) }.takeIf { it >= 0 }
}

/** The capo (0 for none) and the tempo a reader takes from a song's text, as the library reads them into `Song`. */
internal data class PlayedValues(
    val capo: Int,
    val tempo: Int?,
) {
    companion object {
        fun of(text: String, selectors: List<String>?) = ChordProParser.parseMetadata(text.readBy(selectors)).let { metadata ->
            PlayedValues(capo = metadata.capo ?: 0, tempo = ChordProTempo.parse(metadata.tempo))
        }
    }
}
