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

import com.pandulapeter.campfire.data.formats.sqlite.SqliteDatabase
import com.pandulapeter.campfire.data.formats.sqlite.SqliteRow
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.song.Song as ModelSong

/**
 * The songs and sets of OnSong's library, as the rows of its database, `OnSong.sqlite3`, hold them. Only what an import
 * uses is read: annotations, styles, media, MIDI, books, and topics stay behind.
 *
 * OnSong publishes nothing about the database. Its tables are as the app made them in December 2026 and in libraries of
 * 2017, and what other versions wrote may differ, so a column that is missing or holds something else only loses its own value.
 */
internal class OnSongDatabase private constructor(val songs: List<Song>, val sets: List<Set>, val textSize: Long) {

    /**
     * @param content The song's text, null where it has none or [isTooLarge].
     * @param filePath The file the song was imported from, and which it is shown as where it is [shownAsFile].
     */
    class Song(
        val id: String,
        val title: String?,
        val artist: String?,
        val content: String?,
        val isTooLarge: Boolean,
        val filePath: String?,
        val shownAsFile: Boolean,
        val keywords: String?,
        val duration: Long?,
        val notes: OnSongNotes,
        val playing: Playing,
    )

    /**
     * How a song is played, as the song says or as an entry of a set does for itself; null where it does not say.
     *
     * @param capoSwitch Whether the capo moves the chords OnSong shows.
     */
    class Playing(val key: String?, val transposedKey: String?, val transpose: Int?, val capo: Int?, val capoSwitch: Boolean?, val tempo: Int?)

    /**
     * @param date The moment it is played, in seconds.
     * @param created The moment it was made, in seconds.
     */
    class Set(val title: String?, val summary: String?, val date: Double?, val created: Double?, val entries: List<Entry>)

    class Entry(val songId: String, val playing: Playing)

    /**
     * What is read held to what the import has room for: the songs' texts to [maxTextSize], which one too many only leaves
     * out itself, and what is said about songs and sets to a fixed amount no real library comes near.
     */
    private class Room(private val maxTextSize: Long) {
        var textSize = 0L
            private set
        private var detailsSize = 0L
        private var rows = 0

        /** Whether a song's [text] fits, which it is then charged for. */
        fun takesText(text: String): Boolean {
            if (text.length > ImportLimits.MAX_TEXT_FILE_SIZE || textSize + text.length > maxTextSize) return false
            textSize += text.length
            return true
        }

        fun takeDetails(vararg details: String?) {
            detailsSize += details.sumOf { it?.length?.toLong() ?: 0L }
            if (++rows > ImportLimits.MAX_ARCHIVE_ENTRIES || detailsSize > MAX_DETAILS_SIZE) {
                throw DamagedLibraryException("The library says more about its songs and sets than an import reads.")
            }
        }
    }

    /** One song, set, or entry of a set, as the database's row of it or an [OnSongArchive]'s object, which name their values alike. */
    interface Fields {

        fun text(name: String): String?

        fun long(name: String): Long?

        val notes: OnSongNotes
    }

    private class RowFields(private val row: SqliteRow) : Fields {

        override fun text(name: String) = row.text(name)

        override fun long(name: String) = row.long(name)

        override val notes get() = OnSongNotes.read(row.text("notes")?.trim())
    }

    companion object {

        /**
         * The one set [set] with its [entries], each with the song it plays, within [maxSize] of text, a song that is there twice
         * read once.
         */
        fun ofSet(set: Fields, entries: List<Pair<Fields, Fields>>, maxSize: Long): OnSongDatabase {
            val room = Room(maxSize)
            val songs = LinkedHashMap<String, Song>()
            val ordered = entries.mapIndexed { index, (entry, song) ->
                val id = song.value("ID") ?: "#$index"
                room.takeDetails(id)
                if (id !in songs) songs[id] = songOf(song, id, room)
                (entry.long("orderIndex") ?: Long.MAX_VALUE) to Entry(songId = id, playing = playingOf(entry, entry.notes))
            }
            return OnSongDatabase(songs = songs.values.toList(), sets = listOf(setOf(set, ordered, room)), textSize = room.textSize)
        }

        /** Reads the library within [maxSize] of text; a song past it is there without its text. */
        suspend fun read(database: SqliteDatabase, maxSize: Long): OnSongDatabase {
            if (!database.hasTable(SONGS)) throw DamagedLibraryException("The database has no table of songs.")
            val room = Room(maxSize)
            val songs = mutableListOf<Song>()
            database.readRows(SONGS, SONG_COLUMNS) { row ->
                val id = row.text("ID")?.trim()?.takeIf { it.isNotEmpty() }
                if (id != null && id !in BUILT_IN_SONGS && row.long("deleted").let { it == null || it == 0L }) songs += songOf(RowFields(row), id, room)
            }
            val entries = mutableMapOf<String, MutableList<Pair<Long, Entry>>>()
            database.readRows(SET_ENTRIES, ENTRY_COLUMNS) {
                val row = RowFields(it)
                val setId = row.value("setID")
                val songId = row.value("songID")
                if (setId != null && songId != null) {
                    room.takeDetails(setId, songId)
                    entries.getOrPut(setId) { mutableListOf() } += (row.long("orderIndex") ?: Long.MAX_VALUE) to Entry(songId = songId, playing = playingOf(row, row.notes))
                }
            }
            val sets = mutableListOf<Pair<Long, Set>>()
            database.readRows(SETS, SET_COLUMNS) {
                val row = RowFields(it)
                sets += (row.long("orderIndex") ?: Long.MAX_VALUE) to setOf(row, row.value("ID")?.let(entries::get).orEmpty(), room)
            }
            return OnSongDatabase(songs = songs, sets = sets.sortedBy { it.first }.map { it.second }, textSize = room.textSize)
        }

        private fun setOf(row: Fields, entries: List<Pair<Long, Entry>>, room: Room): Set {
            val title = row.value("title")
            val summary = row.value("summary")
            room.takeDetails(title, summary)
            return Set(
                title = title,
                summary = summary,
                date = row.value("datetime")?.toDoubleOrNull(),
                created = row.value("created")?.toDoubleOrNull(),
                entries = entries.sortedBy { it.first }.map { it.second },
            )
        }

        private fun songOf(row: Fields, id: String, room: Room): Song {
            // Untrimmed: the spaces before a first chord row say which words its chords stand over.
            val content = row.text("content")?.takeIf { it.isNotBlank() }
            val title = row.value("title")
            val notes = row.notes
            room.takeDetails(id, title, row.value("byline"), row.value("keywords"), row.value("filepath"), notes.copyright)
            val isTooLarge = content != null && !room.takesText(content)
            return Song(
                id = id,
                title = title,
                artist = row.value("byline"),
                content = content.takeUnless { isTooLarge },
                isTooLarge = isTooLarge,
                filePath = row.value("filepath"),
                shownAsFile = row.long("usefile").let { it != null && it != 0L },
                keywords = row.value("keywords"),
                duration = row.long("duration"),
                notes = notes,
                playing = playingOf(row, notes),
            )
        }

        private fun playingOf(row: Fields, notes: OnSongNotes) = Playing(
            key = row.value("key")?.take(MAX_KEY_LENGTH),
            transposedKey = row.value("transposedKey")?.take(MAX_KEY_LENGTH),
            transpose = row.long("transpose")?.takeIf { it in -OCTAVE..OCTAVE }?.toInt(),
            capo = row.long("capo")?.takeIf { it in CAPO_RANGE }?.toInt(),
            capoSwitch = notes.isCapoOn,
            tempo = notes.tempo?.takeIf { it in MetronomeSettings.TEMPO_RANGE },
        )

        private fun Fields.value(name: String) = text(name)?.trim()?.takeIf { it.isNotEmpty() }

        /** The welcome song and the template of a new song, which every library has. */
        private val BUILT_IN_SONGS = setOf("welcome_to_onsong", "template_sample_song")

        private const val SONGS = "Song"
        private const val SETS = "SongSet"
        private const val SET_ENTRIES = "SongSetItem"
        private val SONG_COLUMNS = listOf(
            "ID", "title", "byline", "content", "keywords", "key", "filepath", "usefile", "transpose", "transposedKey", "capo", "duration", "notes", "deleted",
        )
        private val SET_COLUMNS = listOf("ID", "title", "summary", "created", "datetime", "orderIndex")
        private val ENTRY_COLUMNS = listOf("setID", "songID", "orderIndex", "transpose", "transposedKey", "capo", "notes")
        private val CAPO_RANGE = 0L..ModelSong.CAPO_RANGE.last
        private const val OCTAVE = 11L
        private const val MAX_DETAILS_SIZE = ImportLimits.MAX_TEXT_FILE_SIZE
        private const val MAX_KEY_LENGTH = 32
    }
}
