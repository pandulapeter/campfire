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
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlin.math.roundToInt
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.chordpro.scales.SongKeys

/**
 * The text of [file] with [this] written into it for the player it is read for, or null where that would not be true. Read
 * back as that player and as nobody in particular, the written text has to say the capo and the tempo the screen played,
 * the other readers' values left alone unless they read the same line: a file this writer cannot say them in
 * (`ChordProMetadataFields.set`) is never half written. Null too where nothing changes, and where the file does not say
 * what [song], which the screen played from, says: the file changed underneath it.
 */
fun SongAsPlayed.writtenInto(file: SongFileReadings, song: Song): String? {
    val before = file.ofPlayer.values
    if (before != PlayedValues(capo = song.capo ?: 0, tempo = song.tempo)) return null
    val written = applyTo(file.text, file.selectors) { file.ofPlayer.keyOfChords }.takeIf { it != file.text } ?: return null
    val target = PlayedValues(capo = capo ?: before.capo, tempo = tempo ?: before.tempo)
    // A change of tempo in the body is scaled as written, for every reader alike, so one only some instruments read is
    // not scaled for them: no tempo is written where the readers read different ones.
    return written.takeIf {
        PlayedValues.of(it, file.selectors) == target && file.isKeptForOthers(it) && (tempo == null || file.isTempoReadAlike) && isEveryRatioKept(file.ofPlayer)
    }
}

/**
 * Whether every change of tempo in the body keeps its ratio to the song's tempo once scaled from the one [player] reads
 * to [tempo] (`sectionBpm`): one the metronome's range would clamp, or that would land on the new tempo itself, would
 * say something else from then on, and a later save could not get the old ratio back.
 */
private fun SongAsPlayed.isEveryRatioKept(player: SongFileReading): Boolean {
    val playedBpm = tempo ?: return true
    val fileBpm = player.values.tempo?.let(MetronomePattern::coerceBpm)
    if (fileBpm == null || fileBpm == playedBpm) return true
    return player.tempoChanges.mapNotNull { ChordProTempo.parse(it)?.let(MetronomePattern::coerceBpm) }.all { sectionFileBpm ->
        val exact = sectionFileBpm.toDouble() * playedBpm / fileBpm
        exact >= MetronomePattern.BPM_RANGE.first && exact <= MetronomePattern.BPM_RANGE.last && (sectionFileBpm == fileBpm || exact.roundToInt() != playedBpm)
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
        transpose = metadata.transpose,
        tempo = ChordProTempo.parse(metadata.tempo),
        capo = metadata.capo,
        capoChartKey = if (key == null || (metadata.capo ?: 0) == 0) null else SongKeys.capoChartKeyOf(ChordProParser.parse(read)),
    )
}
