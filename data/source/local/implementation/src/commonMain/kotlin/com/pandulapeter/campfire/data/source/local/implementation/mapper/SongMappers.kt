/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProChartCopy
import com.pandulapeter.campfire.chordpro.model.ChordProSummary
import com.pandulapeter.campfire.chordpro.model.displayTitle
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.normalizedTags
import com.pandulapeter.campfire.data.source.local.implementation.isNamed
import com.pandulapeter.campfire.data.source.local.implementation.knownExtension
import com.pandulapeter.campfire.data.source.local.implementation.songFileName
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StoredFileInfo
import com.pandulapeter.campfire.data.source.local.implementation.withoutExtension

/**
 * A song file becomes a list entry: the directives win, and whatever they leave out falls back on the file name,
 * which is the one thing every file in the library is guaranteed to have.
 */
internal fun StoredFileInfo.toSong(summary: ChordProSummary, text: String): Song {
    val song = toSongAsWritten(summary, text)
    return if (ChordProConditionals.mayHold(text)) song.copy(instrumentReadings = instrumentReadingsOf(song, text)) else song
}

/**
 * [song] as each instrument's players read [text], for the instruments that read it another way, see
 * `Song.instrumentReadings`. Only what a song is played with is taken from the reading: the pictures and attachments a
 * directive for another instrument names are still the file's to keep.
 */
private fun StoredFileInfo.instrumentReadingsOf(song: Song, text: String): Map<UserPreferences.Instrument, Song> {
    val readings = mutableMapOf<String, Song>()
    return UserPreferences.Instrument.entries.mapNotNull { instrument ->
        val resolved = ChordProConditionals.resolved(text, instrument.selectors)
        val reading = readings.getOrPut(resolved) {
            val read = toSongAsWritten(ChordProParser.summarize(resolved), resolved)
            song.copy(
                key = read.key,
                transpose = read.transpose,
                duration = read.duration,
                tempo = read.tempo,
                time = read.time,
                capo = read.capo,
                capoChartKey = read.capoChartKey,
                backingChart = read.backingChart,
            )
        }
        (instrument to reading).takeIf { reading != song }
    }.toMap()
}

private fun StoredFileInfo.toSongAsWritten(summary: ChordProSummary, text: String): Song {
    val key = summary.metadata.key?.takeIf { it.isNotBlank() }
    val title = summary.metadata.displayTitle(fallback = name.withoutExtension())
    val filedArtist = summary.metadata.artists.firstOrNull().orEmpty()
    return Song(
        fileName = name,
        title = title,
        artist = summary.metadata.artist.orEmpty(),
        key = key,
        transpose = summary.metadata.transpose,
        // Composed, so that a tag written on a Mac and the same tag typed anywhere else are one tag to the filter:
        // the two forms look the same and every comparison above this is by case only. See normalizedToNfc.
        tags = normalizedTags(summary.metadata.tags),
        languages = summary.metadata.languages,
        coverArtUrl = summary.metadata.coverArt,
        hasChords = summary.hasChords,
        // A file that names no title of its own is titled by its file name, so there is nothing better to rename it
        // to: deriving a name from the name would only fold the user's own spelling of it.
        canUpdateFileName = summary.metadata.title?.isNotBlank() == true &&
            !name.isNamed(songFileName(title = title, artist = filedArtist, extension = name.knownExtension())),
        lastModified = lastModified,
        size = size,
        duration = ChordProDuration.parse(summary.metadata.duration),
        tempo = ChordProTempo.parse(summary.metadata.tempo),
        time = summary.metadata.time?.takeIf { it.isNotBlank() },
        capo = summary.metadata.capo,
        // Only a capo chart's key can mean the chords' or the sounding one, and only its chords tell which, so only such a
        // file is read whole: the scan of every other file stays the one walk the summary is.
        capoChartKey = if (key == null || (summary.metadata.capo ?: 0) == 0) null else SongKeys.capoChartKeyOf(ChordProParser.parse(text)),
        hasSheetMusic = summary.hasSheetMusic,
        imageNames = summary.imageSources,
        attachmentNames = summary.attachmentSources,
        filedArtist = filedArtist,
        sortTitle = summary.metadata.sortTitle?.takeIf { it.isNotBlank() },
        sortArtist = summary.metadata.sortArtist?.takeIf { it.isNotBlank() },
        backingStyles = backingStylesOf(text),
        backingChart = if (ChordProChartCopy.mayHoldGrid(text)) ChordProChartCopy.chartOf(text, key) else null,
    )
}

/**
 * The styles [text] defines that a picker could offer (a name and a track each), as a style file holds them, or null.
 * The summary keeps the style lines out (`:libs:chordpro`'s `backing/CLAUDE.md`), so a file holding one is walked again,
 * and only such a file: a case-blind search for the directive's name is all the rest cost (`mayDefineStyles`).
 */
private fun backingStylesOf(text: String) = if (!ChordProBacking.mayDefineStyles(text)) {
    null
} else {
    ChordProBacking.stylesIn(text)
        .filter { it.name.isNotBlank() && it.tracks.isNotEmpty() }
        .takeIf { it.isNotEmpty() }
        ?.joinToString(separator = "\n", postfix = "\n") { style -> ChordProBacking.linesOf(style).joinToString("\n") }
}
