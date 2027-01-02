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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.chordpro.model.displayTitle
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.source.local.implementation.model.DeletedSetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.DeletedSongDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.MovedSetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.withoutExtension
import kotlinx.datetime.LocalDate

/** The deleted song as a list shows it, titled as the library titled it. */
internal fun DeletedSong.toRecentlyDeleted(id: String, deletedAt: Long, size: Long): RecentlyDeleted.Song {
    val summary = ChordProParser.summarize(text)
    return RecentlyDeleted.Song(
        id = id,
        deletedAt = deletedAt,
        title = summary.metadata.displayTitle(fallback = fileName.withoutExtension()),
        artist = summary.metadata.artist.orEmpty(),
        size = size,
        song = this,
        libraryFileNames = summary.librarySources + unsavedTexts.flatMap { libraryFilesNamedBy(it.text) },
    )
}

internal fun DeletedSongDocument.toModel(listedNameOf: (String) -> String) = DeletedSong(
    fileName = listedNameOf(fileName),
    text = text,
    setlists = setlists.map { (setlistFileName, text) -> DeletedSong.Place(setlistFileName = setlistFileName, entries = text.toEntries()) } +
        movedSetlists.map { DeletedSong.Place(setlistFileName = it.fileName, entries = it.text.toEntries(), since = it.since) },
    overrides = SongOverrides(
        transposition = transposition,
        tempo = tempo,
        capo = capo,
        autoScrollSpeed = autoScrollSpeed,
        beatLevels = beatLevels,
        foldedSections = foldedSections,
        midiNumbers = midiNumbers,
    ),
    unsavedTexts = unsavedTexts.map { it.toModel(listedNameOf) },
)

internal fun DeletedSong.toDocument() = DeletedSongDocument(
    fileName = fileName,
    text = text,
    setlists = setlists.filter { it.since == null }.associate { it.setlistFileName to it.entries.toText() },
    movedSetlists = setlists.mapNotNull { place ->
        place.since?.let { MovedSetlistDocument(fileName = place.setlistFileName, since = it, text = place.entries.toText()) }
    },
    transposition = overrides.transposition,
    tempo = overrides.tempo,
    capo = overrides.capo,
    autoScrollSpeed = overrides.autoScrollSpeed,
    beatLevels = overrides.beatLevels,
    foldedSections = overrides.foldedSections,
    midiNumbers = overrides.midiNumbers,
    unsavedTexts = unsavedTexts.map { it.toEditorDraftDocument() },
)

private fun String.toEntries() = SetlistDocumentFormat.decode(this).songs.map { it.toModel() }

private fun List<Setlist.Entry>.toText() = SetlistDocumentFormat.encode(SetlistDocument(songs = map { it.toDocument() }))

/** @param undatedDay The day of a setlist naming none, which only a record edited by hand holds. */
internal fun DeletedSetlistDocument.toModel(undatedDay: LocalDate) =
    SetlistDocumentFormat.decode(text).toModel(fileName = fileName, size = 0, undatedDay = undatedDay)

internal fun Setlist.toDeletedSetlistDocument() = DeletedSetlistDocument(fileName = fileName, text = SetlistDocumentFormat.encode(toDocument()))
