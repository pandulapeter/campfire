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

import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.state.asState
import com.pandulapeter.campfire.presentation.ui.state.songListPlaceholder
import com.pandulapeter.campfire.presentation.ui.state.isListBehind
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.tagKey
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.library.SongFilter
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.components.SearchState
import com.pandulapeter.campfire.presentation.ui.search.LyricsMatch
import com.pandulapeter.campfire.presentation.ui.search.LyricsQuery
import com.pandulapeter.campfire.presentation.ui.search.SearchableSong
import com.pandulapeter.campfire.presentation.ui.search.rankSongs
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.SONGS_SEARCH_KEY
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The songs screen: its search, its scroll position, the tag and language filters and what the list shows.
 *
 * @param mutableSongFilter The filter, shared with [LibraryState], which builds the library from it.
 * @param isImporting Whether an import is running, which an empty library is waiting for.
 * @param lyricsSearch What finds the songs by their words, which come after the ones found by their names, and the
 *   folding the names are searched with.
 * @param changeUserPreferences See [PreferencesController.changeUserPreferences].
 * @param randomPicksSeed What the random picks are drawn with, see [RandomPicksDraw].
 */
class SongListState(
    scope: CoroutineScope,
    savedStateStore: SavedStateStore,
    private val mutableSongFilter: MutableStateFlow<SongFilter>,
    screenData: StateFlow<DataState<ScreenData>>,
    indexedSongs: StateFlow<LibraryState.IndexedSongs>,
    private val tags: StateFlow<List<Tag>>,
    private val languages: StateFlow<List<SongLanguage>>,
    isImporting: StateFlow<Boolean>,
    private val lyricsSearch: LyricsSearch,
    private val changeUserPreferences: (UserPreferences.() -> UserPreferences) -> Unit,
    userPreferences: StateFlow<UserPreferences?>,
    randomPicksSeed: StateFlow<Long?>,
) {

    val songsScrollPosition = ScrollPosition()

    val songsSearchOpening = RetainedSearchOpening()

    /**
     * The search of each of the two list screens, held here for the same reason their scroll positions are, see
     * [SearchState]. They are separate because the two lists are searched for different things.
     */
    val songsSearch = savedStateStore.restoreSearch(SONGS_SEARCH_KEY)

    val songFilter = mutableSongFilter.asStateFlow()

    /**
     * Whether the filter controls have anything to offer: a tag, or a choice between two languages. Without either,
     * the songs screen leaves out both the controls and the action that opens them rather than showing an empty sheet.
     *
     * Read from [screenData] itself rather than from [tags] and [languages], which are states of it already: one hop
     * further, the answer for the last batch of the library would land after the songs of the whole library,
     * and the filter action would slide in as if somebody had tagged a song.
     */
    val hasSongFilters = screenData.map { state ->
        state.data.let { data -> data?.tags.orEmpty().isNotEmpty() || data?.languages.orEmpty().size > 1 }
    }.asState(scope, false)

    /**
     * Whether the song list is narrowed by anything the filter controls show as selected, which is what the badge on
     * their app bar action says while they are out of sight. It asks the chips rather than [songFilter]: a selected
     * tag the library no longer has is kept but narrows nothing, and the language group is only offered at all once
     * there are two languages to choose between, so a badge counting either would point at a filter that cannot be
     * found in the controls it opens.
     */
    val isSongFilterActive = combine(songFilter, tags, languages) { filter, tags, languages ->
        val selectedTags = filter.selectedTags.mapTo(mutableSetOf(), ::tagKey)
        tags.any { tagKey(it.name) in selectedTags } || (languages.size > 1 && languages.any { it.code in filter.selectedLanguages })
    }.asState(scope, false)

    // The sections arrive cut, from the same pass that sorted them. Cutting them here would take the sorting mode
    // from the preferences, which change before the list sorted by them arrives.
    val songGroups = combine(
        indexedSongs,
        songsSearch.activeQuery,
        userPreferences.map { RandomPicksPreferences.of(it) }.distinctUntilChanged(),
        randomPicksSeed,
        lyricsSearch.matchesOf(songsSearch.activeQuery),
    ) { indexed, query, randomPicksPreferences, seed, lyrics ->
        val normalizedQuery = lyricsSearch.normalizeSearchText(query)
        // The matches for the letters before the last one stay until the new ones arrive, a moment later: taken out
        // meanwhile, their cards would go and come back with every letter typed.
        val lyricsMatches = lyrics.withoutSongsFoundByName(normalizedQuery, indexed.search.byFileName)
        val groups = songGroupsFor(
            sections = indexed.sections,
            filtered = indexed.search.filtered,
            normalizedQuery = normalizedQuery,
            lyricsMatches = lyricsMatches,
            randomPicksSeed = seed?.takeIf { randomPicksPreferences.isEnabled && indexed.isLibraryRead },
            isRandomPicksQuestionAsked = !randomPicksPreferences.isQuestionAnswered,
        )
        // The picks are a draw over the whole library, and a first read publishes it in growing batches: drawn from
        // each, they would be swapped under the reader as each larger batch arrived.
        SongGroups(
            filterKey = indexed.filterKey?.let { "$normalizedQuery|$it" },
            orderKey = indexed.orderKey?.let { "$normalizedQuery|$it" },
            groups = groups,
            isLibraryRead = indexed.isLibraryRead,
            areRandomPicksAwaited = randomPicksPreferences.isAwaited && !indexed.isLibraryRead && normalizedQuery.isEmpty(),
            librarySongCount = indexed.search.byFileName.size,
            filteredSongCount = indexed.search.filtered.size,
            lyricsMatches = lyricsMatches,
            areLyricsAwaited = groups.isEmpty() && normalizedQuery.isNotEmpty() && lyrics.query != LyricsQuery.of(query, lyricsSearch.normalizeSearchText),
        )
    }.flowOn(Dispatchers.Default).asState(
        scope,
        SongGroups(filterKey = null, orderKey = null, groups = emptyList(), isLibraryRead = false, areRandomPicksAwaited = true, librarySongCount = 0, filteredSongCount = 0),
    )

    /**
     * What the song list has to show instead of songs, null while it has songs. A library that is empty because
     * the search matched nothing is told apart from one that is empty because the load has not finished (or has
     * failed) here, so that a list without data never sits on a loading indicator that nothing will ever replace.
     *
     * The list carries the counts it was built from, and while it is behind the library ([isListBehind]) the
     * placeholder keeps the value it had: the list is put together on another dispatcher and lands frames after the
     * library, and a placeholder answering for the old list in between would say "no songs match" as the first songs
     * arrive, or that the library is empty as an import into an empty one ends. So it does while the lyrics are still
     * searched for a query no name answers, which would otherwise say that nothing matches just before something does.
     */
    val songsPlaceholder = combine(screenData, songGroups, isImporting) { screenData, songGroups, isImporting -> Triple(screenData, songGroups, isImporting) }
        .filterNot { (screenData, songGroups, _) -> isListBehind(screenData = screenData, listedCount = songGroups.librarySongCount) { it.unfilteredSongs.size + it.followedSongs.size } || songGroups.areLyricsAwaited }
        .map { (screenData, songGroups, isImporting) -> songListPlaceholder(screenData = screenData, songGroups = songGroups, isImporting = isImporting) }
        .asState(scope, Placeholder.LOADING)

    /** A selected tag is matched the way the filter itself matches it, by `tagKey`. */
    fun toggleTagFilter(tag: String) = mutableSongFilter.update { filter ->
        val without = filter.selectedTags.filterNotTo(mutableSetOf()) { tagKey(it) == tagKey(tag) }
        filter.copy(selectedTags = if (without.size == filter.selectedTags.size) filter.selectedTags + tag else without)
    }

    /** Only the tags the library still has are cleared: a selection this screen never showed is not a tap's to lose. */
    fun clearTagFilter() = mutableSongFilter.update { filter ->
        val libraryTags = tags.value.mapTo(mutableSetOf()) { tagKey(it.name) }
        filter.copy(selectedTags = filter.selectedTags.filterNotTo(mutableSetOf()) { tagKey(it) in libraryTags })
    }

    fun setTagMatchMode(value: MatchMode) = changeUserPreferences { copy(tagMatchMode = value) }

    fun setLanguageMatchMode(value: MatchMode) = changeUserPreferences { copy(languageMatchMode = value) }

    /** The codes are normalized by the parser, so a selected language is the string the filter chip carries. */
    fun toggleLanguageFilter(code: String) = mutableSongFilter.update { filter ->
        filter.copy(
            selectedLanguages = if (code in filter.selectedLanguages) filter.selectedLanguages - code else filter.selectedLanguages + code,
        )
    }

    /** Only the languages the library still has are cleared, for the same reason [clearTagFilter] is careful. */
    fun clearLanguageFilter() = mutableSongFilter.update { filter ->
        val libraryLanguages = languages.value.mapTo(mutableSetOf()) { it.code }
        filter.copy(selectedLanguages = filter.selectedLanguages.filterNotTo(mutableSetOf()) { it in libraryLanguages })
    }

    /**
     * Both groups at once, each as careful as its own clear action, so that what is reset is what [isSongFilterActive]
     * counted. One update rather than the two clear actions in a row, which would filter the list twice and could show
     * it with only the tags reset for a frame.
     */
    fun clearSongFilter() = mutableSongFilter.update { filter ->
        val libraryTags = tags.value.mapTo(mutableSetOf()) { tagKey(it.name) }
        val libraryLanguages = languages.value.mapTo(mutableSetOf()) { it.code }
        filter.copy(
            selectedTags = filter.selectedTags.filterNotTo(mutableSetOf()) { tagKey(it) in libraryTags },
            selectedLanguages = filter.selectedLanguages.filterNotTo(mutableSetOf()) { it in libraryLanguages },
        )
    }

    init {
        scope.launch {
            screenData.offeredNone().collect { none ->
                mutableSongFilter.update { filter ->
                    filter.copy(selectedTags = none.tagsKeptOf(filter.selectedTags), selectedLanguages = none.languagesKeptOf(filter.selectedLanguages))
                }
            }
        }
    }
}

/**
 * What the song list shows for [normalizedQuery]: the [sections] as they are when there is nothing to search for, led
 * by the [randomPicks] of their songs for [randomPicksSeed] (none while it is null, the picks switched off), and
 * otherwise the ranked matches of [filtered], the songs [lyricsMatches] found included, as one headerless group. The decision is made on the normalized query
 * rather than on the typed one, since a query of punctuation, symbols or emoji alone folds to nothing and would
 * otherwise "rank" the whole list in its own order, without its headers.
 *
 * No groups at all when nothing matches, rather than one empty group: a search with no results has to look empty to
 * whoever decides between the list and a placeholder, not like a list with one section.
 */
internal fun songGroupsFor(
    sections: List<SongSection>,
    filtered: List<SearchableSong>,
    normalizedQuery: String,
    lyricsMatches: Map<String, LyricsMatch> = emptyMap(),
    randomPicksSeed: Long?,
    isRandomPicksQuestionAsked: Boolean,
): List<SongGroup> = if (normalizedQuery.isEmpty()) {
    val picks = randomPicksSeed?.let { seed -> randomPicks(songs = sections.flatMap { it.songs }, seed = seed) }.orEmpty()
    val picksGroup = picks.takeIf { it.isNotEmpty() }?.let {
        SongGroup(header = SongGroupHeader.RandomPicks, songs = it, isRandomPicksQuestionAfter = isRandomPicksQuestionAsked)
    }
    listOfNotNull(picksGroup) + sections.map { SongGroup(header = SongGroupHeader.Section(it.header), songs = it.songs) }
} else {
    rankSongs(filtered, normalizedQuery, lyricsMatches).takeIf { it.isNotEmpty() }?.let { listOf(SongGroup(header = null, songs = it)) }.orEmpty()
}

/**
 * The preferences the random picks are built from, so that no other change of the preferences rebuilds the list.
 *
 * @param isAwaited Whether picks could lead a songs list once the library is read: switched on with Songs on, or the
 * preferences not read yet. Unknown preferences count, since a first batch landing before them would otherwise let the
 * launch screen go before the picks arrive at the end of the read and push the list down.
 */
private data class RandomPicksPreferences(val isEnabled: Boolean, val isQuestionAnswered: Boolean, val isAwaited: Boolean) {
    companion object {
        fun of(preferences: UserPreferences?) = RandomPicksPreferences(
            isEnabled = preferences?.isRandomPicksEnabled == true,
            isQuestionAnswered = preferences?.isRandomPicksQuestionAnswered != false,
            isAwaited = preferences == null || preferences.isRandomPicksEnabled && preferences.areSongsEnabled,
        )
    }
}
