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
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlin.math.roundToInt
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.chordpro.scales.SongKeys

/**
 * [text], the file of [song], with [this] written into it for the player of the instrument named by [selectors], or null
 * where that would not be true. Read back as that player and as nobody in particular, the written text has to say the
 * capo and the tempo the screen played, the other readers' values left alone unless they read the same line: a file
 * this writer cannot say them in (`ChordProMetadataFields.set`) is never half written. Null too where nothing changes,
 * and where [text] does not say what [song], which the screen played from, says: the file changed underneath it.
 */
fun SongAsPlayed.writtenInto(text: String, song: Song, selectors: List<String>): String? {
    val before = PlayedValues.of(text, selectors)
    if (before != PlayedValues(capo = song.capo ?: 0, tempo = song.tempo)) return null
    val written = applyTo(text, selectors).takeIf { it != text } ?: return null
    val target = PlayedValues(capo = capo ?: before.capo, tempo = tempo ?: before.tempo)
    val isOthersKept = READERS.all { reader -> reader == selectors || isKeptFor(reader, text, written, selectors) }
    // A change of tempo in the body is scaled as written, for every reader alike, so one only some instruments read is
    // not scaled for them: no tempo is written where the readers read different ones.
    val isTempoReadAlike = tempo == null || !ChordProConditionals.mayHold(text) ||
        (READERS + listOf(selectors)).map { tempoChangesOf(text, it) }.distinct().size == 1
    return written.takeIf { PlayedValues.of(it, selectors) == target && isOthersKept && isTempoReadAlike && isEveryRatioKept(text, before.tempo, selectors) }
}

/**
 * Whether every change of tempo in the body of [text] keeps its ratio to the song's tempo once scaled from
 * [songFileBpm] to [tempo] (`sectionBpm`): one the metronome's range would clamp, or that would land on the new tempo
 * itself, would say something else from then on, and a later save could not get the old ratio back.
 */
private fun SongAsPlayed.isEveryRatioKept(text: String, songFileBpm: Int?, selectors: List<String>): Boolean {
    val playedBpm = tempo ?: return true
    val fileBpm = songFileBpm?.let(MetronomePattern::coerceBpm)
    if (fileBpm == null || fileBpm == playedBpm) return true
    return tempoChangesOf(text, selectors).mapNotNull { ChordProTempo.parse(it)?.let(MetronomePattern::coerceBpm) }.all { sectionFileBpm ->
        val exact = sectionFileBpm.toDouble() * playedBpm / fileBpm
        exact >= MetronomePattern.BPM_RANGE.first && exact <= MetronomePattern.BPM_RANGE.last && (sectionFileBpm == fileBpm || exact.roundToInt() != playedBpm)
    }
}

/** Every reader a song file may be read by: as written, by nobody in particular, and by the player of each instrument. */
private val READERS: List<List<String>?> = listOf(null) + (UserPreferences.Instrument.entries.map { it.selectors } + listOf(emptyList())).distinct()

/**
 * Whether [reader] reads in [written] the capo and the tempo it read in [text], unless it read the one that changed from
 * the line the player of [selectors] read it from (or both read none), which the save changes for everyone reading it.
 */
private fun isKeptFor(reader: List<String>?, text: String, written: String, selectors: List<String>): Boolean {
    val before = PlayedValues.of(text, reader)
    val after = PlayedValues.of(written, reader)
    // Two readers reading no line at all share the one a save adds.
    fun isSharedLine(isValue: (ChordProMetadata) -> Boolean) = readLineOf(text, reader, isValue) == readLineOf(text, selectors, isValue)
    return (after.capo == before.capo || isSharedLine { it.capo != null }) && (after.tempo == before.tempo || isSharedLine { it.tempo != null })
}

/** The line of [text] [reader] reads a value from, the first that names one ([isValue]), as the library reads it. */
private fun readLineOf(text: String, reader: List<String>?, isValue: (ChordProMetadata) -> Boolean) =
    text.readBy(reader).lines().indexOfFirst { isValue(ChordProParser.parseMetadata(it)) }.takeIf { it >= 0 }

/** The changes of tempo in the body of [text] as [reader] reads them. */
private fun tempoChangesOf(text: String, reader: List<String>?) =
    ChordProParser.parse(text.readBy(reader)).blocks.filterIsInstance<ChordProBlock.Timing>().map { it.tempo }

/** The capo (0 for none) and the tempo a reader takes from a song's text, as the library reads them into `Song`. */
private data class PlayedValues(
    val capo: Int,
    val tempo: Int?,
) {
    companion object {
        fun of(text: String, selectors: List<String>?) = ChordProParser.parseMetadata(text.readBy(selectors)).let { metadata ->
            PlayedValues(capo = metadata.capo ?: 0, tempo = ChordProTempo.parse(metadata.tempo))
        }
    }
}

/** The song file [fileName] as the player of [selectors] reads its [text], see [WrittenSong]; read as the library reads it. */
fun writtenSongOf(fileName: String, text: String, selectors: List<String>): WrittenSong {
    val read = text.readBy(selectors)
    val metadata = ChordProParser.parseMetadata(read)
    val key = metadata.key?.takeIf { it.isNotBlank() }
    return WrittenSong(
        fileName = fileName,
        text = text,
        key = key,
        tempo = ChordProTempo.parse(metadata.tempo),
        capo = metadata.capo,
        capoChartKey = if (key == null || (metadata.capo ?: 0) == 0) null else SongKeys.capoChartKeyOf(ChordProParser.parse(read)),
    )
}
