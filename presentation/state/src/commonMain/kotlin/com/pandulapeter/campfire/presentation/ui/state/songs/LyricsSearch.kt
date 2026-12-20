/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songs

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.songs.GetSungLyricsUseCase
import com.pandulapeter.campfire.presentation.ui.search.LyricsMatches
import com.pandulapeter.campfire.presentation.ui.search.LyricsQuery
import com.pandulapeter.campfire.presentation.ui.search.SongLyrics
import com.pandulapeter.campfire.presentation.ui.state.SongLookup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The search through the words of the library's songs, which the library itself is not read with: its files are read
 * again once something is typed into a search ([matchesOf]), and what they sing is kept in memory from then on, never
 * stored. Only the songs that changed since are read again, as a search next asks.
 *
 * @param dispatcher Where the lyrics are read and searched: `Dispatchers.Default`, which on the web is the one thread.
 * @param instrument Whose reading of the songs is searched, see [GetSungLyricsUseCase].
 * @param normalizeSearchText The folding every search of the library compares with (`NormalizeSearchTextUseCase`), so
 *   that a list searching names and lyrics at once folds its query as this does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LyricsSearch(
    scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher,
    songLookup: StateFlow<SongLookup>,
    instrument: Flow<UserPreferences.Instrument>,
    private val getSungLyrics: GetSungLyricsUseCase,
    val normalizeSearchText: (String) -> String,
) {

    private class ReadSong(val song: Song, val lyrics: SongLyrics)

    /** What was read so far, kept when a reading is cut short. Touched by the one reading [lyrics] runs at a time only. */
    private val readSongs = HashMap<String, ReadSong>()
    private var readFor: UserPreferences.Instrument? = null

    /**
     * The lyrics of every song by file name, null until they were read once; the last ones stay while a changed song is
     * read again. Started by a search rather than eagerly, so that neither the start nor a library nobody searches pays
     * for it, and kept going for a while after, since every letter typed collects it anew.
     */
    private val lyrics: StateFlow<Map<String, SongLyrics>?> = combine(songLookup, instrument.distinctUntilChanged(), ::Pair)
        .transformLatest { (lookup, instrument) ->
            // The batches of a first read come one after the other, and the scan is reading the same files meanwhile.
            if (lookup.isLibraryRead) {
                readChanged(lookup.songsByFileName, instrument)
                emit(readSongs.mapValues { (_, read) -> read.lyrics })
            }
        }
        .flowOn(dispatcher)
        .stateIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis = KEPT_READING.inWholeMilliseconds), null)

    private suspend fun readChanged(songs: Map<String, Song>, instrument: UserPreferences.Instrument) {
        if (instrument != readFor) readSongs.clear()
        readFor = instrument
        readSongs.keys.retainAll(songs.keys)
        val changed = songs.filter { (fileName, song) -> readSongs[fileName]?.song !== song }
        if (changed.isEmpty()) return
        val started = TimeSource.Monotonic.markNow()
        val slices = WorkSlices()
        getSungLyrics(changed.keys.toList(), instrument).collect { sung ->
            readSongs[sung.fileName] = ReadSong(song = changed.getValue(sung.fileName), lyrics = SongLyrics.of(sung.lines, normalizeSearchText))
            slices.pauseIfDue()
        }
        // A file that could not be read has nothing to find in it until it changes.
        changed.forEach { (fileName, song) -> if (readSongs[fileName]?.song !== song) readSongs[fileName] = ReadSong(song, SongLyrics.Empty) }
        println("Read the lyrics of ${changed.size} songs to search them in ${started.elapsedNow().inWholeMilliseconds} ms")
    }

    /**
     * What [queries], the text of a search field as it is typed, finds in the lyrics: nothing to start with and for a query
     * too short for them ([LyricsQuery.isLongEnough]), and otherwise the matches once they are found, a newer query ending
     * the search for the one before it. A value says what it answers ([LyricsMatches.query]), since until the next one
     * arrives it is the answer to an older query.
     */
    fun matchesOf(queries: Flow<String>): Flow<LyricsMatches> = queries
        .map { LyricsQuery.of(it, normalizeSearchText) }
        .distinctUntilChanged()
        .flatMapLatest { query ->
            when {
                query.phrase.isEmpty() -> flowOf(LyricsMatches.None)
                // Collected for the first letters too, which find nothing but have the lyrics read by the time they can.
                !query.isLongEnough -> lyrics.map { LyricsMatches(query, emptyMap()) }.distinctUntilChanged()
                else -> lyrics.transformLatest { lyrics -> if (lyrics != null) emit(LyricsMatches(query, find(query, lyrics))) }
            }
        }
        .onStart { emit(LyricsMatches.None) }
        .flowOn(dispatcher)

    private suspend fun find(query: LyricsQuery, lyrics: Map<String, SongLyrics>) = buildMap {
        val slices = WorkSlices()
        lyrics.forEach { (fileName, songLyrics) ->
            songLyrics.find(query)?.let { put(fileName, it) }
            slices.pauseIfDue()
        }
    }

    /**
     * Cuts a long piece of work into slices no longer than a frame. A delay rather than a `yield`, since on the web, whose
     * one thread also draws, the dispatcher runs many yielded pieces in a row before it lets the browser draw.
     */
    private class WorkSlices {
        private var started = TimeSource.Monotonic.markNow()

        suspend fun pauseIfDue() {
            if (started.elapsedNow() < SLICE) return
            delay(1.milliseconds)
            started = TimeSource.Monotonic.markNow()
        }
    }

    private companion object {
        val SLICE = 8.milliseconds
        val KEPT_READING = 5.seconds
    }
}
