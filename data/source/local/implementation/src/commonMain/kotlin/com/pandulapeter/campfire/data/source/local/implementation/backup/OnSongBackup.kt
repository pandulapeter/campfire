/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistSongDocument
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Writes an OnSong library ([OnSongDatabase]) as the files an import of Campfire's own would have brought: one ChordPro
 * song per song, but for one OnSong shows as the PDF or Word file it was imported from, which is that file, and one
 * setlist per set with a song in it.
 *
 * The archive around the database is known from other importers and OnSong's manual rather than from a backup seen: a zip
 * of `OnSong.sqlite3` and the files songs were imported from, among them a file for every song typed or converted into
 * the database too. So the database says what the songs are, and an entry is only read where a song has nothing else
 * ([entriesToRead]).
 */
internal class OnSongBackup(private val library: OnSongDatabase, entryNames: List<String>, private val timeZone: TimeZone) {

    /** The archive's entry each song is read from, by the song's id, for those whose text the database does not hold or show. */
    private val entryBySong: Map<String, String>

    init {
        val namesByKey = entryNames.groupBy { fileKey(it.substringAfterLast('/')) }
        entryBySong = library.songs.mapNotNull { song ->
            val entry = song.filePath?.let { entryOf(song.id, it, namesByKey) } ?: return@mapNotNull null
            val takesFile = !song.isTooLarge && (song.content == null || (song.shownAsFile && isDocument(entry)))
            if (takesFile && ImportLimits.maxSizeOf(entry) > 0) song.id to entry else null
        }.toMap()
    }

    val entriesToRead: Set<String> get() = entryBySong.values.toSet()

    /** The library's files, [entries] being those of [entriesToRead] that were read and [tooLarge] those left out for their size. */
    fun files(entries: Map<String, ByteArray>, tooLarge: Set<String>): List<ImportedFile> {
        val usedNames = BatchNames()
        val songsById = mutableMapOf<String, SongFile>()
        val songs = library.songs.map { song ->
            val entry = entryBySong[song.id]
            val bytes = entry?.let(entries::get)
            val document = bytes?.takeIf { isDocument(entry) }
            val text = if (document == null) song.content ?: bytes?.takeIf(LibraryFiles::holdsText)?.decodeLibraryText() else null
            val base = song.title ?: "untitled"
            val name = ForeignSongHeader.uniqueName(
                base = base,
                extension = if (document == null) LibraryFiles.SONG_EXTENSION else "." + entry.substringAfterLast('.').lowercase(),
                usedNames = usedNames,
            )
            when {
                document != null -> ImportedFile(name = name, bytes = document).also { songsById[song.id] = SongFile(name, read = null) }
                text != null -> {
                    val read = OnSongFile.read(text = text, fallbackTitle = base, details = detailsOf(song))
                    songsById[song.id] = SongFile(name, read)
                    ImportedFile(name = name, bytes = read.text.encodeToByteArray())
                }
                else -> ImportedFile.unread(
                    name = name,
                    reason = if (song.isTooLarge || entry in tooLarge) ImportedFile.UnreadReason.TOO_LARGE else ImportedFile.UnreadReason.COULD_NOT_READ,
                )
            }
        }
        val playingById = library.songs.associate { it.id to it.playing }
        val setlists = library.sets.mapIndexedNotNull { index, set ->
            val entriesOfSet = set.entries.mapNotNull { entry ->
                songsById[entry.songId]?.let { setlistSong(it, song = playingById.getValue(entry.songId), entry = entry.playing) }
            }
            if (entriesOfSet.isEmpty()) return@mapIndexedNotNull null
            val date = set.date?.let(::dateOf)
            // OnSong shows an untitled set by its date.
            val title = set.title ?: date ?: set.created?.let(::dateOf) ?: "#${index + 1}"
            ImportedFile(
                name = ForeignSongHeader.uniqueName(base = title, extension = LibraryFiles.SETLIST_EXTENSION, usedNames = usedNames),
                bytes = SetlistDocumentFormat.encode(
                    SetlistDocument(title = title, description = set.summary.orEmpty(), date = date, songs = entriesOfSet),
                ).encodeToByteArray(),
            )
        }
        return songs + setlists
    }

    private fun detailsOf(song: OnSongDatabase.Song): OnSongFile.Details {
        val notes = song.notes?.let(ShallowJson::parse) as? JsonObject
        fun note(name: String) = (notes?.get(name) as? JsonPrimitive)?.content
        return OnSongFile.Details(
            title = song.title,
            artist = song.artist,
            key = song.playing.key,
            capo = song.playing.capo,
            isCapoOff = song.playing.capoSwitch == false,
            tempo = note("tempo")?.toDoubleOrNull()?.toInt()?.takeIf { it in MetronomeSettings.TEMPO_RANGE },
            time = note("timeSignature")?.takeIf { ChordProTime.parse(it) != null },
            duration = song.duration?.takeIf { it > 0 }?.seconds,
            keywords = song.keywords,
        )
    }

    /**
     * A song as a set plays it: in the key the set, or else the library, moved it to, its own capo keeping what sounds as
     * a song's does. The file's shapes are the song's key lowered by its capo, so another capo moves them by as much the
     * other way, but for shapes a text's own `{capo}` left as written.
     */
    private fun setlistSong(file: SongFile, song: OnSongDatabase.Playing, entry: OnSongDatabase.Playing): SetlistSongDocument {
        val read = file.read ?: return SetlistSongDocument(file = file.name)
        val capo = if ((entry.capoSwitch ?: song.capoSwitch) == false) 0 else entry.capo ?: read.capo
        val playedAt = capo.takeIf { read.areShapesMoved && it != read.capo }
        return SetlistSongDocument(
            file = file.name,
            transposition = intervalOf(read, song, entry) + (playedAt?.let { read.capo - it } ?: 0),
            capo = playedAt,
        )
    }

    /**
     * How far the set moves the song from the key its text is written in, in semitones, the shorter way. Told by the two
     * keys, which leave no doubt; a number of semitones, whose meaning is not documented, counts only without them. Where
     * they do not fit together (another mode, a text in another key than the library thinks) the song stays as written.
     */
    private fun intervalOf(read: OnSongFile.Read, song: OnSongDatabase.Playing, entry: OnSongDatabase.Playing): Int {
        val target = entry.transposedKey ?: song.transposedKey ?: return entry.transpose ?: song.transpose ?: 0
        val written = tonicOf(read.soundingKey) ?: return 0
        val played = tonicOf(target) ?: return 0
        val known = tonicOf(song.key) ?: written
        if (known != written || played.second != written.second) return 0
        val interval = (played.first - written.first).mod(OCTAVE)
        return if (interval > OCTAVE / 2) interval - OCTAVE else interval
    }

    /** The pitch class of a [key] and whether it is minor, or null for one that does not read as a key. */
    private fun tonicOf(key: String?): Pair<Int, Boolean>? =
        key?.let { ChordProChords.parse(SongKeys.standardNameOf(it)) }?.let { it.root to (MINOR_THIRD in it.intervals) }

    /**
     * The day of a moment in [seconds] since 1970, or since 2001 as Apple counts and older versions may have: the first
     * kind passed a billion in 2001, before there was an OnSong, and the second does in 2032.
     */
    private fun dateOf(seconds: Double): String? {
        val sinceEpoch = seconds.takeIf { it > 0 && it < LAST_MOMENT }?.toLong() ?: return null
        return Instant.fromEpochSeconds(if (sinceEpoch < 1_000_000_000) sinceEpoch + APPLE_EPOCH else sinceEpoch).toLocalDateTime(timeZone).date.toString()
    }

    /**
     * The entry [filePath] names: one of the same file name, or of it with `.pdf` after it, as OnSong keeps a Word file it
     * converted. Of several, the one in the song's own folder (`Songs/<id>/`), or at the path itself, and none in doubt.
     */
    private fun entryOf(songId: String, filePath: String, namesByKey: Map<String, List<String>>): String? {
        val key = fileKey(filePath.substringAfterLast('/'))
        val found = namesByKey[key] ?: namesByKey["$key.pdf"] ?: return null
        return found.singleOrNull()
            ?: found.filter { songId in it.split('/') }.singleOrNull()
            ?: found.filter { fileKey(it).endsWith(fileKey(filePath)) }.singleOrNull()
    }

    /** A file name as it is compared: Unicode forms, letter case, and apostrophes differ between the database and the disk. */
    private fun fileKey(name: String) = name.normalizedToNfc().lowercase().filterNot { it == '\'' || it == '’' }

    private fun isDocument(entry: String) = LibraryFiles.DOCUMENT_EXTENSIONS.any { entry.endsWith(it, ignoreCase = true) }

    /** @param read The song's text as it was read, null for a document. */
    private class SongFile(val name: String, val read: OnSongFile.Read?)

    companion object {

        /** The names OnSong's database is known by in a backup. */
        private val DATABASE_NAMES = setOf("onsong.sqlite3", "onsong.backup.sqlite3")

        /** Whether [name], a file name without its path, is OnSong's database, which is what tells its library apart from any other archive. */
        fun isDatabaseName(name: String) = name.lowercase() in DATABASE_NAMES

        private const val OCTAVE = 12
        private const val MINOR_THIRD = 3
        private const val APPLE_EPOCH = 978_307_200L
        private const val LAST_MOMENT = 1e11
    }
}
