/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.domain.api.library.GetScreenDataUseCase
import com.pandulapeter.campfire.domain.api.text.NormalizeSearchTextUseCase
import com.pandulapeter.campfire.presentation.ui.components.labels.LabelsOnEverySong
import com.pandulapeter.campfire.presentation.ui.components.labels.labelsOnEverySongOf
import com.pandulapeter.campfire.presentation.ui.state.songs.LyricsSearch
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups
import com.pandulapeter.campfire.presentation.ui.search.SongSearchIndex
import com.pandulapeter.campfire.presentation.ui.search.SongSearchSnapshot
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The library as the app shows it, read once into memory and kept in step with the files: the songs, the setlists and
 * the folded search keys of every song, from the one subscription to the domain layer.
 */
class LibraryState(
    private val scope: CoroutineScope,
    private val useCases: LibraryUseCases,
    songFilter: StateFlow<SongFilter>,
    private val normalizeSearchText: NormalizeSearchTextUseCase,
    libraryFileSizes: StateFlow<LibraryFileSizes?>,
) {

    /**
     * The single subscription to the domain layer: every state below maps over this instead of over
     * [GetScreenDataUseCase] directly, which would re-run the whole repository combine once per state. Started
     * eagerly so that the data is loaded into memory as the app starts, rather than when a screen first asks for it.
     */
    val screenData: StateFlow<DataState<ScreenData>> = useCases.getScreenData(songFilter).stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        // Loading, not Failure: nothing has been asked for yet, which is not something to show an error for.
        initialValue = DataState.Loading(null),
    )

    // Data
    /**
     * True while the library is being read for the first time, its partial batches included. A rescan of a library
     * that has been read once is not a loading state: it publishes no partial data, so what is on screen meanwhile is
     * the previous, complete library, and flipping this would only recompose every screen twice for nothing. A first
     * read that failed has not been read, so the retry after it still shows loading.
     */
    val isLoading = screenData
        .runningFold(LoadingLatch.Initial, LoadingLatch::next)
        .map { it.isLoading }
        .asState(scope, true)

    /**
     * Every setlist of the library and of the followed links in the order the setlists screen lists them, the library's
     * entries naming their songs as the library does ([setlistsSpeltAsLibrary]): what a screen looks a setlist up in to
     * show it, where [setlists] is what may be written.
     */
    val knownSetlists = screenData
        .runningFold(emptyList<Setlist>() to SongNames(emptyList())) { (_, names), state ->
            val songs = state.data?.unfilteredSongs.orEmpty()
            val currentNames = if (names.songs === songs) names else SongNames(songs)
            setlistsSpeltAsLibrary(setlists = state.data?.listedSetlists.orEmpty(), names = currentNames) to currentNames
        }
        .map { (setlists) -> setlists }
        .asState(scope, emptyList())

    /** Every setlist of the library itself. */
    val setlists = knownSetlists.map { setlists -> setlists.filterNot { FollowedName.isFollowed(it.fileName) } }.asState(scope, emptyList())

    /**
     * The file names of every song that is in at least one setlist, which is what decides whether the "add to
     * setlist" action is drawn as a filled star or an outlined one. Worked out once per change to the setlists
     * rather than per song shown, since every row of the song list asks the same question.
     */
    val songFileNamesInSetlists = setlists
        .map { setlists -> setlists.flatMapTo(mutableSetOf()) { setlist -> setlist.entries.map { it.songFileName } } }
        .asState(scope, emptySet())

    /** The whole library, whatever the filters hide, without the followed songs, which are in [songsByFileName]. */
    val allSongs = screenData.map { it.data?.unfilteredSongs.orEmpty() }.asState(scope, emptyList())

    /** The links the followed songs and setlists come from by their keys, which is what marks them (`FollowedMark.of`). */
    val followedLinks = screenData.map { it.data?.followedLinks.orEmpty() }.asState(scope, emptyMap())

    /**
     * The labels every song in the library carries, which the song rows leave off: a tag that is on every song tells
     * one song from no other, and a library that sings in one language has nothing to mark a song with. Counted over
     * the whole library rather than over what the filters leave, since a tag filter narrows the list to songs that
     * all carry that tag, and the rows would then lose the very label the reader narrowed them by. Tags are folded
     * to lowercase the way the filters count them, so two spellings of one word are one tag here too.
     */
    val labelsOnEverySong = allSongs.map(::labelsOnEverySongOf).flowOn(Dispatchers.Default).asState(scope, LabelsOnEverySong())

    /** Every tag the filter controls offer, the marks of the followed songs first (`ScreenData.tags`). */
    val tags = screenData.map { it.data?.tags.orEmpty() }.asState(scope, emptyList())

    /** Every tag of the library's own songs, most used first, as the tag sheets suggest them. */
    val libraryTags = screenData.map { it.data?.libraryTags.orEmpty() }.asState(scope, emptyList())

    /**
     * Every language the songs are sung in, most used first and the songs that declare none last, as the filter
     * controls offer them. Empty, or a single entry, is a library with nothing to filter by.
     */
    val languages = screenData.map { it.data?.languages.orEmpty() }.asState(scope, emptyList())

    /**
     * The library as the song list shows it and as the search reads it, taken from one [screenData] value: the sections
     * as the domain layer cut them, the filtered songs with their title, artist and tags normalized for searching, and
     * the whole library and every followed song by file name, which is what the setlists and the song details screen read - a setlist names its
     * songs whatever the song filters hide. Built from one value so that a library change can never pair a new filtered
     * list with an old lookup, and normalized once per library rather than once per keystroke, a song whose searchable
     * text did not change keeping what it was folded to.
     *
     * Distinct, because [screenData] also emits for every write to a setlist with the songs exactly as they were, and
     * each of those would otherwise have the whole library indexed again for nothing. Built on [Dispatchers.Default],
     * as the domain layer builds [screenData], since a whole library is too much to fold between two frames.
     */
    private val songSearchIndex = SongSearchIndex { normalizeSearchText(it) }

    val indexedSongs = screenData.runningFold(LoadingLatch.Initial, LoadingLatch::next).drop(1).map { latch ->
        // Folded here rather than shared with isLoading, which is collected on another dispatcher: the read state has to
        // arrive in the same value as the lookup built from it, see songLookup.
        val data = latch.state?.data
        IndexedSongInput(
            all = data?.run { if (followedSongs.isEmpty()) unfilteredSongs else unfilteredSongs + followedSongs }.orEmpty(),
            filtered = data?.songs.orEmpty(),
            sections = data?.songSections.orEmpty(),
            sorted = data?.sortedSongs.orEmpty(),
            filterKey = data?.let {
                "${it.sortingMode.name}|${it.songFilter.selectedTags.sorted()}|${it.tagMatchMode.name}|" +
                    "${it.songFilter.selectedLanguages.sorted()}|${it.languageMatchMode.name}"
            }.orEmpty(),
            orderKey = data?.sortingMode?.name.orEmpty(),
            isLibraryRead = !latch.isLoading,
        )
    }.distinctUntilChanged().map { input ->
        IndexedSongs(
            sections = input.sections,
            search = songSearchIndex.update(input.all, input.filtered),
            filterKey = input.filterKey,
            orderKey = input.orderKey,
            sorted = input.sorted,
            isLibraryRead = input.isLibraryRead,
        )
    }.flowOn(Dispatchers.Default).asState(
        scope,
        IndexedSongs(emptyList(), SongSearchSnapshot.Empty, filterKey = "", orderKey = "", emptyList(), isLibraryRead = false),
    )

    /**
     * The whole library and every followed song by file name, together with whether it has been read: one value, so that a screen resolving
     * songs from a destination never hears "read" before the songs it names are in the lookup (the index is built on
     * Dispatchers.Default and arrives after screenData, and with it isLoading).
     */
    val songLookup = indexedSongs.map { SongLookup(it.search.songsByFileName, it.isLibraryRead) }.asState(scope, SongLookup.Empty)

    /** Shared file-name lookup for screens that resolve songs from a destination or a setlist. */
    val songsByFileName = songLookup.map { it.songsByFileName }.asState(scope, emptyMap())

    /** The search through the songs' words, for the songs screen and the song picker alike. */
    val lyricsSearch = LyricsSearch(
        scope = scope,
        dispatcher = Dispatchers.Default,
        songLookup = songLookup,
        instrument = useCases.getUserPreferences().map { it.data?.instrument ?: UserPreferences.Instrument.GUITAR },
        getSungLyrics = useCases.getSungLyrics,
        normalizeSearchText = normalizeSearchText::invoke,
    )

    /**
     * Null until the library and its styles have actually been read and its files listed, so that the settings screen
     * never flashes a count of zero, nor a size that grows by its pictures or styles a moment later. The songs',
     * setlists', and styles' sizes are added up from what the reads took off every file, so they cost no listing of
     * their own and arrive in the same value as the counts.
     */
    val librarySummary = combine(screenData, libraryFileSizes, useCases.getStyles(), ::librarySummaryOf).asState(scope, null)

    /** When the last rescan started or, once it has finished, finished; see [refreshIfStale]. */
    private var lastRescanAt: TimeMark? = null

    fun refresh() = scope.launch {
        // Marked as it starts as well, so that the focus that follows a start, which comes right behind it on the
        // desktop, does not ask for a second rescan while the first is still running.
        lastRescanAt = TimeSource.Monotonic.markNow()
        useCases.loadScreenData(true)
        lastRescanAt = TimeSource.Monotonic.markNow()
    }

    /**
     * [refresh], unless the library has been read again within the last [MIN_RESCAN_INTERVAL]: for the desktop
     * window regaining the focus, which a user editing a song in another window next to it does often, and each time
     * of which re-reading the whole library would be a cost with nothing new to show for it.
     */
    fun refreshIfStale() {
        if (lastRescanAt?.let { it.elapsedNow() < MIN_RESCAN_INTERVAL } == true) return
        refresh()
    }

    /** Reads the library for the first time. */
    private fun startLoading() = scope.launch { useCases.loadScreenData(false) }

    /**
     * The state [isLoading] and [indexedSongs] are folded from.
     *
     * @param state The value of [screenData] this was folded with, null only for [Initial].
     */
    private data class LoadingLatch(
        val isLoading: Boolean,
        val hasBeenRead: Boolean,
        val state: DataState<ScreenData>?,
    ) {

        fun next(state: DataState<ScreenData>): LoadingLatch {
            val hasBeenRead = hasBeenRead || state is DataState.Idle
            return LoadingLatch(isLoading = state is DataState.Loading && !hasBeenRead, hasBeenRead = hasBeenRead, state = state)
        }

        companion object {
            val Initial = LoadingLatch(isLoading = true, hasBeenRead = false, state = null)
        }
    }

    /**
     * @param filterKey The filter and the preferences [filtered] was built for, see [SongGroups].
     * @param orderKey The part of [filterKey] that decides the order of the songs rather than which of them are in it.
     */
    private data class IndexedSongInput(
        val all: List<Song>,
        val filtered: List<Song>,
        val sections: List<SongSection>,
        val sorted: List<Song>,
        val filterKey: String,
        val orderKey: String,
        val isLibraryRead: Boolean,
    )

    /**
     * @param sorted The whole library in the songs screen's order, see [pickerSongs].
     * @param isLibraryRead False while the library is being read for the first time, as [isLoading] says.
     */
    data class IndexedSongs(
        val sections: List<SongSection>,
        val search: SongSearchSnapshot,
        val filterKey: String,
        val orderKey: String,
        val sorted: List<Song>,
        val isLibraryRead: Boolean,
    )

    private companion object {
        val MIN_RESCAN_INTERVAL = 10.seconds
    }

    init {
        startLoading()
    }
}
