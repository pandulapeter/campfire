/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.domain.api.library.GetScreenDataUseCase
import com.pandulapeter.campfire.domain.api.text.NaturalOrder
import com.pandulapeter.campfire.domain.api.text.NormalizeTextUseCase
import com.pandulapeter.campfire.domain.implementation.importing.ImportPlanner
import kotlin.concurrent.Volatile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Factory

@Factory
internal class GetScreenDataUseCaseImpl(
    private val normalizeText: NormalizeTextUseCase,
    private val setlistRepository: SetlistRepository,
    private val songRepository: SongRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val songContentRepository: SongContentRepository,
    private val followedRepository: FollowedRepository,
) : GetScreenDataUseCase {

    /**
     * Written from the transform of the last [combine], which runs one emission at a time, so a collection never races
     * itself over it. It is marked volatile because that transform runs on [Dispatchers.Default] rather than on the
     * main thread, and a second collection of this use case (the demo library waits on one) may read it from another
     * thread.
     */
    @Volatile
    private var cache: ScreenData? = null

    /**
     * The library sorted for the last list of songs and sorting mode it was asked for, so that a change of the filters
     * sorts nothing. One reference to one immutable holder rather than a field per value: the view model collects this
     * use case twice at once, on [Dispatchers.Default] threads, and two fields written one after the other could be
     * read torn from another thread - one library paired with another library's order.
     */
    @Volatile
    private var sortMemo: SortMemo? = null

    /**
     * Built on [Dispatchers.Default] rather than wherever it is collected, which for the view model is the main thread:
     * normalizing, filtering, sorting and counting the whole library is one full pass per emission, and the first scan
     * of a large library publishes a partial list as it goes, each of which would be one more pass before the first
     * frame could respond.
     *
     * The songs and the setlists are built in two halves that are only put together at the end, so that each is built
     * again only when what it is made of changes: every tick in a setlist's song picker, every reorder and every step
     * of a transposition played from a setlist is a setlist write, and it must not have the whole library filtered and
     * sorted again for it.
     */
    override operator fun invoke(songFilter: Flow<SongFilter>): Flow<DataState<ScreenData>> {
        val preferences = userPreferencesRepository.userPreferences
        val instrument = preferences.map { state -> state.data?.instrument ?: DEFAULT_INSTRUMENT }.distinctUntilChanged()
        // Each song as the player's instrument reads it, put together apart from the list, so that a change of the
        // filters is handed the same songs and sorts nothing.
        val songs = combine(
            songRepository.songs,
            instrument,
        ) { songsDataState, instrument ->
            songsDataState.mapData { songs ->
                if (songs.none { it.instrumentReadings.isNotEmpty() }) songs else songs.map { it.readBy(instrument) }
            }
        }
        val versions = FollowedSongVersions(normalize = normalizeText::invoke, readText = ::readText, comparable = ImportPlanner::formattedComparable)
        // How a followed song is played is on its link's record, and a step of it changes nothing the lists are built from.
        val followedItems = followedRepository.followed
            .map { state -> state.mapData { items -> items.map { it.copy(link = it.link.copy(songSettings = emptyMap())) } } }
            .distinctUntilChanged()
        // The list is one instance for as long as neither side of it changes, since its sorting is remembered by that.
        val listedSongs = combine(songs, followedItems, instrument) { songsDataState, followedDataState, instrument ->
            listOf(songsDataState, followedDataState).combinedState(
                songsDataState.data?.let { library ->
                    val followed = versions.contentOf(items = followedDataState.data.orEmpty(), library = library, instrument = instrument)
                    ListedSongs(library = library, all = if (followed.listed.isEmpty()) library else library + followed.listed, followed = followed)
                },
            )
        }
        val songPart = combine(
            listedSongs,
            // Only the preferences the list is built from: a preference that changes on every step of a transposition
            // (or on every frame of a pinch, once the debounce lets it through) must not have the whole library
            // filtered and sorted again for it.
            preferences.map { state -> state.mapData { it.toSongListPreferences() }.orWhenUnreadable(DEFAULT_SONG_LIST_PREFERENCES) }
                .distinctUntilChanged(),
            songFilter.distinctUntilChanged(),
        ) { songsDataState, songListPreferencesDataState, filter ->
            listOf(songsDataState, songListPreferencesDataState).combinedState(
                songsDataState.data?.let { songs ->
                    songListPreferencesDataState.data?.let { songListPreferences -> songs.toSongPart(songListPreferences, filter) }
                },
            )
        }
        val setlistPart = combine(
            setlistRepository.setlists,
            followedItems,
            preferences.map { state -> state.mapData { it.setlistSortingMode }.orWhenUnreadable(DEFAULT_SETLIST_SORTING_MODE) }
                .distinctUntilChanged(),
        ) { setlistsDataState, followedDataState, sortingModeDataState ->
            listOf(setlistsDataState, followedDataState, sortingModeDataState).combinedState(
                setlistsDataState.data?.let { setlists ->
                    sortingModeDataState.data?.let { sortingMode -> setlists.toSetlistPart(followedDataState.data.orEmpty().mapNotNull { it.bundle?.setlist }, sortingMode) }
                },
            )
        }
        return combine(setlistPart, songPart) { setlistsDataState, songsDataState ->
            val setlistPart = setlistsDataState.data
            val songPart = songsDataState.data
            val screenData = if (setlistPart != null && songPart != null) {
                screenDataOf(setlistPart, songPart, isWholeLibrary = true).also {
                    cache = it
                }
            } else {
                null
            }
            listOf(setlistsDataState, songsDataState).combinedState(
                screenData ?: cache ?: partialScreenData(setlistsDataState, songsDataState),
            )
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    /**
     * The part that was read, with the part whose first read failed standing in empty, so that one unreadable
     * directory does not keep the other one's screen empty. Null while either part is still being read for the
     * first time: filling that in would put something on screen that the real data then replaces. Never cached,
     * since it is not the library.
     */
    private fun partialScreenData(setlistsDataState: DataState<SetlistPart>, songsDataState: DataState<SongPart>): ScreenData? {
        val setlistPart = setlistsDataState.data ?: EMPTY_SETLIST_PART.takeIf { setlistsDataState is DataState.Failure } ?: return null
        val songPart = songsDataState.data ?: EMPTY_SONG_PART.takeIf { songsDataState is DataState.Failure } ?: return null
        return screenDataOf(setlistPart, songPart, isWholeLibrary = false)
    }

    private fun screenDataOf(setlistPart: SetlistPart, songPart: SongPart, isWholeLibrary: Boolean) = ScreenData(
        setlists = setlistPart.setlists,
        songs = songPart.songs,
        songSections = songPart.songSections,
        tags = songPart.tags,
        languages = songPart.languages,
        libraryTags = songPart.libraryTags,
        libraryLanguages = songPart.libraryLanguages,
        unfilteredSongs = songPart.listed.library,
        sortedSongs = songPart.sortedSongs,
        followedSongs = songPart.listed.followed.songs,
        listedSetlists = setlistPart.listedSetlists,
        followedLinks = songPart.listed.followed.links,
        isWholeLibrary = isWholeLibrary,
        songFilter = songPart.songFilter,
        sortingMode = songPart.sortingMode,
        tagMatchMode = songPart.tagMatchMode,
        languageMatchMode = songPart.languageMatchMode,
    )

    /** The text of a song of the library, read past the cache, which is for the songs on screen, or of a followed link. */
    private suspend fun readText(fileName: String) = when (val followed = FollowedName.parse(fileName)) {
        null -> songContentRepository.loadSongContent(fileName, useCache = false)?.text
        else -> followedRepository.loadSongText(followed)
    }

    /** @param all [library] itself where no followed song is listed. */
    private class ListedSongs(val library: List<Song>, val all: List<Song>, val followed: FollowedContent)

    private fun ListedSongs.toSongPart(songListPreferences: SongListPreferences, filter: SongFilter): SongPart {
        val markOf = followed::markOf
        // What the list holds, whatever is selected: the two filter groups are counted over the songs the other one
        // leaves, but both of them decide what is still a tag and what is still a language from here, or narrowing by
        // one would quietly switch the other one off.
        val availableTags = all.toTags(normalizeText::invoke, markOf)
        val availableLanguages = all.toLanguages()
        // The filters are predicates over the list in its order, so what they leave is already sorted.
        val sorted = all.sorted(songListPreferences.sortingMode)
        val isLibraryAlone = all === library
        val songsByTag = sorted.songs.filterTags(filter, songListPreferences.tagMatchMode, availableTags, markOf)
        val songsByLanguage = sorted.songs.filterLanguages(filter, songListPreferences.languageMatchMode, availableLanguages)
        val songSections = songsByTag
            .filterLanguages(filter, songListPreferences.languageMatchMode, availableLanguages)
            .map { sorted.byFileName.getValue(it.fileName) }
            .cutIntoSections(songListPreferences.sortingMode)
        return SongPart(
            listed = this,
            songs = songSections.flatMap { it.songs },
            songSections = songSections,
            tags = availableTags.recountedTagsOver(songsByLanguage, normalizeText::invoke, markOf),
            languages = availableLanguages.recountedLanguagesOver(songsByTag),
            libraryTags = if (isLibraryAlone) availableTags else library.toTags(normalizeText::invoke),
            libraryLanguages = if (isLibraryAlone) availableLanguages else library.toLanguages(),
            sortedSongs = if (isLibraryAlone) sorted.songs else sorted.songs.filter { FollowedName.parse(it.fileName) == null },
            songFilter = filter,
            sortingMode = songListPreferences.sortingMode,
            tagMatchMode = songListPreferences.tagMatchMode,
            languageMatchMode = songListPreferences.languageMatchMode,
        )
    }

    /** The song half of [ScreenData], see there. */
    private class SongPart(
        val listed: ListedSongs,
        val songs: List<Song>,
        val songSections: List<SongSection>,
        val tags: List<Tag>,
        val languages: List<SongLanguage>,
        val libraryTags: List<Tag>,
        val libraryLanguages: List<SongLanguage>,
        val sortedSongs: List<Song>,
        val songFilter: SongFilter,
        val sortingMode: SortingMode,
        val tagMatchMode: MatchMode,
        val languageMatchMode: MatchMode,
    )

    /** The setlist half of [ScreenData], see there. */
    private class SetlistPart(val setlists: List<Setlist>, val listedSetlists: List<Setlist>)

    private fun List<Setlist>.toSetlistPart(followed: List<Setlist>, sortingMode: SetlistSortingMode): SetlistPart {
        val setlists = sortSetlists(sortingMode)
        return SetlistPart(setlists = setlists, listedSetlists = if (followed.isEmpty()) setlists else (this + followed).sortSetlists(sortingMode))
    }

    /**
     * The setlists in the order the screen lists them. The archived ones come last whichever order that is: they are
     * only on the screen at all because the user asked to see what has been put away, and mixing them in among the
     * setlists still in use would undo the putting away.
     *
     * By date the latest day is on top, and the setlists of one day are in the order of their titles, as they are in
     * the other order. Both orders end in the file name, which never ties. Titles do, and what decides a tie otherwise is the order of the repository's list, where a setlist
     * moves to the end every time it is written: the two would trade places on the screen whenever one of them was
     * touched.
     */
    private fun List<Setlist>.sortSetlists(sortingMode: SetlistSortingMode) = sortedWith(
        when (sortingMode) {
            SetlistSortingMode.BY_DATE -> compareBy<Setlist> { it.isArchived }
                .thenByDescending { it.date }

            SetlistSortingMode.BY_TITLE -> compareBy<Setlist> { it.isArchived }
        }.thenBy(NaturalOrder) { normalizeText(it.title) }.thenBy { it.fileName }
    )

    /** The library sorted for [sortingMode], sorted again only when the library or the mode has changed (see [sortMemo]). */
    private fun List<Song>.sorted(sortingMode: SortingMode): SortMemo =
        sortMemo?.takeIf { it.input === this && it.sortingMode == sortingMode }
            ?: sortedFor(sortingMode, normalizeText::invoke).also { sortMemo = it }

    /** The part of the preferences the song list depends on. */
    private data class SongListPreferences(
        val sortingMode: SortingMode,
        val tagMatchMode: MatchMode,
        val languageMatchMode: MatchMode,
    )

    private fun UserPreferences.toSongListPreferences() = SongListPreferences(
        sortingMode = sortingMode,
        tagMatchMode = tagMatchMode,
        languageMatchMode = languageMatchMode,
    )

    private companion object {

        /** What `UserPreferencesDocument().toModel()` gives a device that has never saved any, see `:data:source:local`. */
        val DEFAULT_SONG_LIST_PREFERENCES = SongListPreferences(
            sortingMode = SortingMode.BY_ARTIST,
            tagMatchMode = MatchMode.ANY,
            languageMatchMode = MatchMode.ANY,
        )
        val DEFAULT_INSTRUMENT = UserPreferences.Instrument.GUITAR
        val DEFAULT_SETLIST_SORTING_MODE = SetlistSortingMode.BY_DATE
        val EMPTY_SETLIST_PART = SetlistPart(setlists = emptyList(), listedSetlists = emptyList())
        val EMPTY_SONG_PART = SongPart(
            listed = ListedSongs(library = emptyList(), all = emptyList(), followed = FollowedContent.Empty),
            songs = emptyList(),
            songSections = emptyList(),
            tags = emptyList(),
            languages = emptyList(),
            libraryTags = emptyList(),
            libraryLanguages = emptyList(),
            sortedSongs = emptyList(),
            songFilter = SongFilter(),
            sortingMode = DEFAULT_SONG_LIST_PREFERENCES.sortingMode,
            tagMatchMode = DEFAULT_SONG_LIST_PREFERENCES.tagMatchMode,
            languageMatchMode = DEFAULT_SONG_LIST_PREFERENCES.languageMatchMode,
        )
    }
}
