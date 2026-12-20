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
import com.pandulapeter.campfire.domain.api.songs.SungLyrics
import com.pandulapeter.campfire.presentation.ui.search.LyricsMatches
import com.pandulapeter.campfire.presentation.ui.state.SongLookup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

class LyricsSearchTest {

    private val files = mutableMapOf<String, String>()
    private val reads = mutableListOf<String>()
    private val songs = MutableStateFlow(SongLookup(emptyMap(), isLibraryRead = true))
    private val instrument = MutableStateFlow(UserPreferences.Instrument.GUITAR)

    private val getSungLyrics = object : GetSungLyricsUseCase {
        override fun invoke(fileNames: List<String>, instrument: UserPreferences.Instrument) = flow {
            fileNames.forEach { fileName ->
                reads += fileName
                val text = files[fileName] ?: return@forEach
                emit(SungLyrics(fileName, text.lines().filter { line -> line.startsWith("${instrument.id}:") || ':' !in line }))
            }
        }
    }

    private fun TestScope.search() = LyricsSearch(
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        songLookup = songs,
        instrument = instrument,
        getSungLyrics = getSungLyrics,
        normalizeSearchText = { it.lowercase() },
    )

    private var edits = 0L

    /** Writes [text] into [fileName], whose song is then a new one, as the library's scan makes it after an edit. */
    private fun put(fileName: String, text: String) {
        files[fileName] = text
        edits++
        songs.value = SongLookup(songs.value.songsByFileName + (fileName to song(fileName, lastModified = edits)), isLibraryRead = true)
    }

    /**
     * Collects [queries] for a while of virtual time, a newer query reaching it while the older one is searched. Not until
     * idle: the search runs in `backgroundScope`, whose work `advanceUntilIdle` does not wait for.
     */
    private fun TestScope.answersOf(search: LyricsSearch, queries: Flow<String>): List<LyricsMatches> {
        val answers = mutableListOf<LyricsMatches>()
        val collecting = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { search.matchesOf(queries).collect { answers += it } }
        testScheduler.advanceTimeBy(1.minutes)
        testScheduler.runCurrent()
        collecting.cancel()
        return answers
    }

    private fun TestScope.foundBy(search: LyricsSearch, query: String) = answersOf(search, flowOf(query)).last().byFileName.keys

    @Test
    fun `nothing is read before something is typed and only a changed song is read again`() = runTest {
        put("a.cho", "the house of the rising sun")
        put("b.cho", "hotel california")
        val search = search()
        assertEquals(emptyList(), reads)

        assertEquals(setOf("a.cho"), foundBy(search, "rising sun"))
        put("b.cho", "the rising sun again")

        assertEquals(setOf("a.cho", "b.cho"), foundBy(search, "rising sun"))
        assertEquals(listOf("a.cho", "b.cho", "b.cho"), reads)
        assertEquals(emptySet(), foundBy(search, "hotel"))
    }

    @Test
    fun `a deleted song is found no more`() = runTest {
        put("a.cho", "the rising sun")
        val search = search()
        assertEquals(setOf("a.cho"), foundBy(search, "rising"))

        songs.value = SongLookup(emptyMap(), isLibraryRead = true)

        assertEquals(emptySet(), foundBy(search, "rising"))
    }

    @Test
    fun `the lyrics are read again as the instrument changes`() = runTest {
        put("a.cho", "everybody\nukulele: only for ukuleles")
        val search = search()
        assertEquals(emptySet(), foundBy(search, "only for"))

        instrument.value = UserPreferences.Instrument.UKULELE

        assertEquals(setOf("a.cho"), foundBy(search, "only for"))
    }

    @Test
    fun `a newer query replaces the answer to an older one and a short one finds nothing`() = runTest {
        put("a.cho", "the rising sun")
        put("b.cho", "a rising tide")
        val search = search()
        assertEquals(emptyMap(), answersOf(search, flowOf("ri")).last().byFileName)

        val answers = answersOf(
            search,
            flow {
                emit("rising")
                emit("rising ti")
            },
        )

        assertEquals("rising ti", answers.last().query.phrase)
        assertEquals(setOf("b.cho"), answers.last().byFileName.keys)
        assertEquals(emptyList(), answers.filter { it.query.phrase == "rising" })
    }

    private fun song(fileName: String, lastModified: Long) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = false, canUpdateFileName = false, lastModified = lastModified, size = 0L,
    )
}
