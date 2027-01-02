/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProRequirements
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProBackingLength
import com.pandulapeter.campfire.chordpro.grid.ChordProChartCopy
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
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
import kotlin.time.Duration

/**
 * A song file becomes a list entry: the directives win, and whatever they leave out falls back on the file name,
 * which is the one thing every file in the library is guaranteed to have.
 */
internal fun StoredFileInfo.toSong(summary: ChordProSummary, text: String): Song {
    val song = toSongAsWritten(summary, text)
    // Only a capo chart's key is read from the chords, which any condition may change, so only for such a song does a
    // condition that leaves the metadata and the grids alone still call for a reading of every instrument's.
    val hasReadings = ChordProConditionals.mayHold(text) &&
        (song.isCapoChart || ChordProConditionals.mayChangeMetadataOrGrids(text))
    return if (hasReadings) song.copy(instrumentReadings = instrumentReadingsOf(song, text)) else song
}

/**
 * [song] as each instrument's players read [text], for the instruments that read it another way, see
 * `Song.instrumentReadings`. Only what a song is played with is taken from the reading: the pictures and attachments a
 * directive for another instrument names are still the file's to keep. Players whose selectors the conditions name
 * alike read the text alike, so it is read once for each of them.
 */
private fun instrumentReadingsOf(song: Song, text: String): Map<UserPreferences.Instrument, Song> {
    val named = ChordProConditionals.selectorsIn(text)
    val readings = mutableMapOf<List<String>, Song>()
    return UserPreferences.Instrument.entries.mapNotNull { instrument ->
        val selectors = instrument.selectors.filter { it in named }
        val reading = readings.getOrPut(selectors) {
            val resolved = ChordProConditionals.resolved(text, selectors)
            if (resolved == text) song else song.playedAs(ChordProParser.summarize(resolved), resolved)
        }
        (instrument to reading).takeIf { reading != song }
    }.toMap()
}

/** [this] with what it is played with (its key, tempo, capo, chart, …) as [text], of [summary], writes it. */
private fun Song.playedAs(summary: ChordProSummary, text: String): Song {
    val key = summary.metadata.key?.takeIf { it.isNotBlank() }
    return copy(
        key = key,
        transpose = summary.metadata.transpose,
        duration = ChordProDuration.parse(summary.metadata.duration),
        tempo = ChordProTempo.parse(summary.metadata.tempo),
        time = summary.metadata.time?.takeIf { it.isNotBlank() },
        capo = summary.metadata.capo,
        capoChartKey = capoChartKeyOf(key, summary.metadata.capo, text),
        backingChart = backingChartOf(text, summary.metadata),
        needsNewerVersion = ChordProRequirements.needsNewerVersion(text),
    )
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
        backingDuration = backingDurationOf(summary.metadata, text),
        tempo = ChordProTempo.parse(summary.metadata.tempo),
        time = summary.metadata.time?.takeIf { it.isNotBlank() },
        capo = summary.metadata.capo,
        capoChartKey = capoChartKeyOf(key, summary.metadata.capo, text),
        hasSheetMusic = summary.hasSheetMusic,
        imageNames = summary.imageSources,
        attachmentNames = summary.attachmentSources,
        filedArtist = filedArtist,
        sortTitle = summary.metadata.sortTitle?.takeIf { it.isNotBlank() },
        sortArtist = summary.metadata.sortArtist?.takeIf { it.isNotBlank() },
        backingStyles = backingStylesOf(text),
        backingChart = backingChartOf(text, summary.metadata),
        needsNewerVersion = ChordProRequirements.needsNewerVersion(text),
    )
}

/**
 * Only a capo chart's key can mean the chords' or the sounding one, and only its chords tell which, so only such a file
 * is read whole: the scan of every other file stays the one walk the summary is.
 */
private fun capoChartKeyOf(key: String?, capo: Int?, text: String) =
    if (key == null || (capo ?: 0) == 0) null else SongKeys.capoChartKeyOf(ChordProParser.parse(text))

private val Song.isCapoChart get() = key != null && (capo ?: 0) != 0

/**
 * How long the backing of [text] plays, for a song writing no `{duration}` (one written but unreadable is still the
 * user's own, never replaced; an empty one is none), parsed only from a file that may have one, so that the scan of
 * every other file stays the one walk the summary is. It is the song as no instrument in particular reads it, so that a
 * part written for some players alone neither counts nor stands unplayed, and the list shows one length whatever the
 * instrument picked.
 */
private fun backingDurationOf(metadata: ChordProMetadata, text: String): Duration? {
    if (!metadata.duration.isNullOrBlank() || !ChordProBackingLength.mayHaveLength(text)) return null
    val read = if (ChordProConditionals.mayHold(text)) ChordProConditionals.resolved(text, emptyList()) else text
    return ChordProBackingLength.of(read)
}

private fun backingChartOf(text: String, metadata: ChordProMetadata) = if (ChordProChartCopy.mayHoldGrid(text)) ChordProChartCopy.chartOf(text, metadata) else null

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
