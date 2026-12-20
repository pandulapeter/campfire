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

import com.pandulapeter.campfire.presentation.ui.LowercaseSearchText
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.search.SearchableSong
import com.pandulapeter.campfire.presentation.ui.search.SongSearchSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import com.pandulapeter.campfire.domain.api.songs.GetSungLyricsUseCase
import com.pandulapeter.campfire.domain.api.songs.SungLyrics
import com.pandulapeter.campfire.presentation.ui.state.SongLookup
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongListStateTest {

    private val songFilter = MutableStateFlow(SongFilter())
    private val tags = MutableStateFlow(listOf(Tag(name = "Rock", songCount = 1)))
    private val languages = MutableStateFlow(listOf(SongLanguage(code = "en", songCount = 1)))

    @Test
    fun `a tag is toggled off whatever case it was selected in`() = runTest {
        val state = songListState()
        songFilter.value = SongFilter(selectedTags = setOf("Rock"))
        state.toggleTagFilter("rock")
        assertEquals(emptySet(), songFilter.value.selectedTags)
        state.toggleTagFilter("Pop")
        assertEquals(setOf("Pop"), songFilter.value.selectedTags)
    }

    @Test
    fun `clearing the tags keeps a selected tag the library no longer has`() = runTest {
        val state = songListState()
        songFilter.value = SongFilter(selectedTags = setOf("ROCK", "Gone"))
        state.clearTagFilter()
        assertEquals(setOf("Gone"), songFilter.value.selectedTags)
    }

    @Test
    fun `the songs without a tag are toggled and cleared like a tag`() = runTest {
        tags.value += Tag(name = Tag.NONE, songCount = 2)
        val state = songListState()
        state.toggleTagFilter(Tag.NONE)
        runCurrent()
        assertEquals(setOf(Tag.NONE), songFilter.value.selectedTags)
        assertTrue(state.isSongFilterActive.value)
        state.toggleTagFilter(Tag.NONE)
        assertEquals(emptySet(), songFilter.value.selectedTags)
        state.toggleTagFilter(Tag.NONE)
        state.clearSongFilter()
        assertEquals(emptySet(), songFilter.value.selectedTags)
    }

    @Test
    fun `no tags and no language are dropped once no song of the library is without one - a real tag is kept`() = runTest {
        val selected = SongFilter(selectedTags = setOf(Tag.NONE, "Gone"), selectedLanguages = setOf(SongLanguage.UNKNOWN, "ru"))
        val labelled = screenDataOf(tags = listOf(Tag("Rock", 2)), languages = listOf(SongLanguage("en", 2)))
        val screenData = MutableStateFlow<DataState<ScreenData>>(DataState.Loading(labelled))
        songFilter.value = selected
        songListState(screenData = screenData)
        runCurrent()
        assertEquals(selected, songFilter.value, "A library still being read")

        screenData.value = DataState.Failure(labelled.copy(isWholeLibrary = false))
        runCurrent()
        assertEquals(selected, songFilter.value, "A library not read whole")

        screenData.value = DataState.Idle(
            screenDataOf(
                tags = listOf(Tag("Rock", 1), Tag(Tag.NONE, 1)),
                languages = listOf(SongLanguage("en", 1), SongLanguage(SongLanguage.UNKNOWN, 1)),
            ),
        )
        runCurrent()
        assertEquals(selected, songFilter.value, "A song without either")

        screenData.value = DataState.Idle(labelled)
        runCurrent()
        assertEquals(SongFilter(selectedTags = setOf("Gone"), selectedLanguages = setOf("ru")), songFilter.value)
    }

    @Test
    fun `the filter is active only for what the filter controls show as selected`() = runTest {
        val state = songListState()
        songFilter.value = SongFilter(selectedTags = setOf("Gone"))
        runCurrent()
        assertFalse(state.isSongFilterActive.value, "A tag the library no longer has")

        songFilter.value = SongFilter(selectedLanguages = setOf("en"))
        runCurrent()
        assertFalse(state.isSongFilterActive.value, "A language when the library has only that one")

        languages.value = listOf(SongLanguage(code = "en", songCount = 1), SongLanguage(code = "hu", songCount = 1))
        runCurrent()
        assertTrue(state.isSongFilterActive.value, "A language out of two")

        songFilter.value = SongFilter(selectedTags = setOf("rock"))
        runCurrent()
        assertTrue(state.isSongFilterActive.value, "A tag of the library, in another case")
    }

    @Test
    fun `an empty normalized query keeps the sections`() {
        val first = searchable("first", "first", "a", emptyList())
        val second = searchable("second", "second", "b", emptyList())
        val sections = listOf(
            SongSection(header = SongSection.Header.Letter('F'), songs = listOf(first.song)),
            SongSection(header = SongSection.Header.Letter('S'), songs = listOf(second.song)),
        )
        assertEquals(
            listOf(
                SongGroup(header = SongGroupHeader.Section(SongSection.Header.Letter('F')), songs = listOf(first.song)),
                SongGroup(header = SongGroupHeader.Section(SongSection.Header.Letter('S')), songs = listOf(second.song)),
            ),
            songGroupsFor(sections, listOf(first, second), "", randomPicksSeed = 1L, isRandomPicksQuestionAsked = true),
        )
        assertEquals(
            listOf(SongGroup(header = null, songs = listOf(second.song))),
            songGroupsFor(sections, listOf(first, second), "sec", randomPicksSeed = null, isRandomPicksQuestionAsked = false),
        )
        assertEquals(emptyList(), songGroupsFor(sections, listOf(first, second), "nothing", randomPicksSeed = null, isRandomPicksQuestionAsked = false))
    }

    @Test
    fun `a long list is led by its random picks and their question - a search by neither`() {
        val songs = (1..21).map { song("song$it") }
        val sections = listOf(SongSection(header = SongSection.Header.Letter('S'), songs = songs))
        val searchable = songs.map { SearchableSong(song = it, title = it.title, artist = "", tags = emptyList()) }

        val groups = songGroupsFor(sections, searchable, "", randomPicksSeed = 7L, isRandomPicksQuestionAsked = true)
        assertEquals(
            SongGroup(header = SongGroupHeader.RandomPicks, songs = randomPicks(songs, seed = 7L), isRandomPicksQuestionAfter = true),
            groups.first(),
        )
        assertEquals(songs, groups.last().songs)

        assertEquals(1, songGroupsFor(sections, searchable, "", randomPicksSeed = null, isRandomPicksQuestionAsked = true).size, "Switched off")
        assertTrue(songGroupsFor(sections, searchable, "song", randomPicksSeed = 7L, isRandomPicksQuestionAsked = true).none { it.isRandomPicks })
    }

    @Test
    fun `a library still being read shows no random picks and awaits them`() = runTest {
        val songs = (1..30).map { song("song$it") }
        val indexed = MutableStateFlow(indexed(songs, isLibraryRead = false))
        val state = songListState(indexedSongs = indexed, userPreferences = MutableStateFlow(testPreferences()))
        val partial = state.songGroups.first { it.librarySongCount == songs.size }
        assertTrue(partial.groups.none { it.isRandomPicks }, "Picks from a partial read")
        assertTrue(partial.areRandomPicksAwaited)

        indexed.value = indexed(songs, isLibraryRead = true)
        val whole = state.songGroups.first { it.isLibraryRead }
        assertTrue(whole.groups.first().isRandomPicks, "The whole library leads with its picks")
        assertFalse(whole.areRandomPicksAwaited)
    }

    /** The list is built on another dispatcher, so each step waits for the answer to change rather than reading it. */
    @Test
    fun `the random picks are awaited only while they could show`() = runTest {
        val songs = (1..30).map { song("song$it") }
        val preferences = MutableStateFlow<UserPreferences?>(null)
        val state = songListState(indexedSongs = MutableStateFlow(indexed(songs, isLibraryRead = false)), userPreferences = preferences)
        assertTrue(state.songGroups.first { it.librarySongCount == songs.size }.areRandomPicksAwaited, "Preferences not read yet")

        preferences.value = testPreferences().copy(isRandomPicksEnabled = false)
        state.songGroups.first { !it.areRandomPicksAwaited }
        preferences.value = testPreferences()
        state.songGroups.first { it.areRandomPicksAwaited }
        preferences.value = testPreferences().copy(areSongsEnabled = false)
        state.songGroups.first { !it.areRandomPicksAwaited }
        preferences.value = testPreferences()
        state.songGroups.first { it.areRandomPicksAwaited }

        state.songsSearch.open()
        state.songsSearch.textFieldState.setTextAndPlaceCursorAtEnd("song")
        Snapshot.sendApplyNotifications()
        assertFalse(state.songGroups.first { it.groups.size == 1 && it.groups.single().header == null }.areRandomPicksAwaited, "A search open")
    }

    private fun screenDataOf(tags: List<Tag>, languages: List<SongLanguage>) = ScreenData(
        setlists = emptyList(),
        songs = emptyList(),
        songSections = emptyList(),
        tags = tags,
        languages = languages,
        libraryTags = tags,
        libraryLanguages = languages,
        unfilteredSongs = emptyList(),
    )

    private fun indexed(songs: List<Song>, isLibraryRead: Boolean) = LibraryState.IndexedSongs(
        sections = listOf(SongSection(header = SongSection.Header.Letter('S'), songs = songs)),
        search = SongSearchSnapshot(
            filtered = songs.map { SearchableSong(song = it, title = it.title, artist = "", tags = emptyList()) },
            byFileName = songs.associate { it.fileName to SearchableSong(song = it, title = it.title, artist = "", tags = emptyList()) },
            songsByFileName = songs.associateBy { it.fileName },
        ),
        filterKey = "",
        orderKey = "",
        sorted = songs,
        isLibraryRead = isLibraryRead,
    )

    private fun searchable(name: String, title: String, artist: String, tags: List<String>) = SearchableSong(
        song = song(name), title = title, artist = artist, tags = tags,
    )

    private fun song(name: String) = Song(
        fileName = "$name.cho", title = name, artist = "", key = null, transpose = 0,
        tags = emptyList(), languages = emptyList(), coverArtUrl = null, hasChords = false,
        canUpdateFileName = false, lastModified = 0L, size = 0L,
    )

    private fun TestScope.songListState(
        indexedSongs: MutableStateFlow<LibraryState.IndexedSongs> = MutableStateFlow(
            LibraryState.IndexedSongs(sections = emptyList(), search = SongSearchSnapshot.Empty, filterKey = "", orderKey = "", sorted = emptyList(), isLibraryRead = true),
        ),
        userPreferences: MutableStateFlow<UserPreferences?> = MutableStateFlow(null),
        screenData: MutableStateFlow<DataState<ScreenData>> = MutableStateFlow(DataState.Loading(null)),
    ) = SongListState(
        scope = backgroundScope,
        savedStateStore = SavedStateStore(SavedStateHandle(), backgroundScope),
        mutableSongFilter = songFilter,
        screenData = screenData,
        indexedSongs = indexedSongs,
        tags = tags,
        languages = languages,
        isImporting = MutableStateFlow(false),
        lyricsSearch = LyricsSearch(
            scope = backgroundScope,
            dispatcher = UnconfinedTestDispatcher(testScheduler),
            songLookup = MutableStateFlow(SongLookup.Empty),
            instrument = MutableStateFlow(UserPreferences.Instrument.GUITAR),
            getSungLyrics = object : GetSungLyricsUseCase {
                override fun invoke(fileNames: List<String>, instrument: UserPreferences.Instrument) = emptyFlow<SungLyrics>()
            },
            normalizeSearchText = LowercaseSearchText::invoke,
        ),
        changeUserPreferences = {},
        userPreferences = userPreferences,
        randomPicksSeed = MutableStateFlow(0L),
    )
}
