/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.state.asState
import com.pandulapeter.campfire.presentation.ui.state.setlistListPlaceholder
import com.pandulapeter.campfire.presentation.ui.state.isListBehind
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.itemCount
import com.pandulapeter.campfire.data.model.setlist.keepingSongs
import com.pandulapeter.campfire.data.model.setlist.withItemOrder
import com.pandulapeter.campfire.data.model.setlist.withSongsAtEnd
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.setlists.CreateSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.EditSetlistUseCase
import com.pandulapeter.campfire.domain.api.text.NormalizeSearchTextUseCase
import com.pandulapeter.campfire.domain.api.setlists.UpdateSetlistUseCase
import com.pandulapeter.campfire.presentation.ui.components.Placeholder
import com.pandulapeter.campfire.presentation.ui.components.ScrollPosition
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.setlists.withSongTicked
import com.pandulapeter.campfire.presentation.ui.state.setlists.withSongsAdded
import com.pandulapeter.campfire.presentation.ui.state.setlists.withSongsTakenOut
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.SETLISTS_SEARCH_KEY
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore.Companion.SETLIST_EXPANSION_KEY
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * The setlists screen: its search, its scroll position and the reorder mode, what the list shows, and every change
 * made to a setlist.
 *
 * @param setlists The library's setlists and the followed ones (`LibraryState.knownSetlists`).
 * @param isImporting Whether an import is running, which an empty library is waiting for.
 * @param changeUserPreferences See [PreferencesController.changeUserPreferences].
 */
class SetlistsController(
    private val scope: CoroutineScope,
    private val savedStateStore: SavedStateStore,
    private val backStack: List<CampfireDestination>,
    private val userPreferences: StateFlow<UserPreferences?>,
    private val setlists: StateFlow<List<Setlist>>,
    private val allSongs: StateFlow<List<Song>>,
    indexedSongs: StateFlow<LibraryState.IndexedSongs>,
    screenData: StateFlow<DataState<ScreenData>>,
    isImporting: StateFlow<Boolean>,
    private val dialogHost: DialogHost,
    private val messageSink: MessageSink,
    private val createSetlist: CreateSetlistUseCase,
    private val editSetlist: EditSetlistUseCase,
    private val updateSetlist: UpdateSetlistUseCase,
    private val normalizeSearchText: NormalizeSearchTextUseCase,
    private val changeUserPreferences: (UserPreferences.() -> UserPreferences) -> Unit,
) {

    val setlistsScrollPosition = ScrollPosition()

    val setlistsSearch = savedStateStore.restoreSearch(SETLISTS_SEARCH_KEY)

    private var chosenExpansion by mutableStateOf(savedStateStore.restore<SetlistExpansion>(SETLIST_EXPANSION_KEY) ?: SetlistExpansion.Unchosen)

    /**
     * Which setlist the screen holds open; see [ListedSetlists.openSetlistFileName]. Saved with the list's position, which
     * says nothing in a list folded another way.
     */
    var setlistExpansion: SetlistExpansion
        get() = chosenExpansion
        set(value) {
            chosenExpansion = value
            savedStateStore.persist(SETLIST_EXPANSION_KEY, value)
        }

    private var reorderingFileName by mutableStateOf<String?>(null)

    /**
     * Transient mode shared with desktop Escape and browser history; never restored after leaving the screen. The
     * setlist being reordered is the open one, and stays open once the mode ends.
     */
    var reorderingSetlistFileName: String?
        get() = reorderingFileName
        set(value) {
            reorderingFileName = value
            if (value != null) setlistExpansion = SetlistExpansion.Chosen(value)
        }

    /** The setlists' breaks, and the notes on their songs. */
    val breakEditing = SetlistBreakEditing(messageSink, ::updateEditableSetlist)

    val isSetlistReordering: Boolean
        get() = backStack.lastOrNull() == CampfireDestination.Setlists && reorderingSetlistFileName != null

    /** The setlist the screen is to bring into sight once it lists it, see [revealSetlist]. */
    var revealedSetlist by mutableStateOf<SetlistReveal?>(null)

    /**
     * Brings the setlist [fileName] into sight on the screen: the one an import brought or found in the library. Everything that would keep it off the list goes first: the reorder mode, which shows one setlist
     * alone, the search, and the archive filter, which the toggle at the end of the list shows switched on.
     *
     * @param isArchived Told by an import, whose setlist [setlists] may not hold yet, or still hold as it was.
     */
    fun revealSetlist(
        fileName: String,
        isAnimated: Boolean,
        isArchived: Boolean = setlists.value.any { it.fileName == fileName && it.isArchived },
    ) {
        reorderingSetlistFileName = null
        setlistsSearch.close()
        if (isArchived) setShouldShowArchivedSetlists(true)
        setlistExpansion = SetlistExpansion.Chosen(fileName)
        revealedSetlist = SetlistReveal(fileName = fileName, isAnimated = isAnimated)
    }

    private val shouldShowArchivedSetlists = userPreferences.map { it?.shouldShowArchivedSetlists == true }.distinctUntilChanged()

    /**
     * The setlists the screen would list if nothing had been typed into its search, with every song they name: the
     * song filters are about the song list and a setlist is answerable to nobody but whoever wrote it down, so a
     * setlist shows what it holds whether or not the library screen next door is narrowed to something else. The
     * archived ones are the one thing left out, and only until the user asks for them, see
     * [UserPreferences.shouldShowArchivedSetlists].
     *
     * Kept apart from the search below so that the placeholder can tell a setlist list emptied by the archive filter
     * from one emptied by the search ([ListedSetlists.unsearchedCount], counted here), the way the song list tells its
     * own two empty states apart.
     */
    private val visibleSetlists = combine(setlists, indexedSongs, shouldShowArchivedSetlists) { setlists, indexed, shouldShowArchivedSetlists ->
        val songsByFileName = indexed.search.byFileName
        val visible = setlists.filter { shouldShowArchivedSetlists || !it.isArchived }.map { setlist ->
            SetlistWithSongs(
                setlist = setlist,
                entries = setlist.entries.mapIndexed { index, entry ->
                    when (val song = songsByFileName[entry.songFileName]) {
                        null -> SetlistWithSongs.Entry.Missing(index = index, songFileName = entry.songFileName)
                        else -> SetlistWithSongs.Entry.Present(index = index, song = song.song)
                    }
                },
            )
        }
        ListedSetlists(
            setlists = visible,
            isLibraryRead = indexed.isLibraryRead,
            filterKey = "",
            libraryCount = setlists.size,
            unsearchedCount = visible.size,
        )
    }.flowOn(Dispatchers.Default).asState(scope, ListedSetlists.Empty)

    /**
     * The setlists as the screen lists them, narrowed by its search: a setlist answers it by what it says about
     * itself - its title and its description - or by holding a song that does.
     *
     * A setlist that answers is shown **whole**. The search finds setlists rather than songs inside them: a setlist
     * is the list somebody wrote down, and three of its twelve songs is not that list.
     */
    val setlistsWithSongs = combine(visibleSetlists, indexedSongs, setlistsSearch.activeQuery) { setlists, indexed, query ->
        // Branched on the folded query, as the song list is: one of punctuation or symbols alone is no search.
        val normalizedQuery = normalizeSearchText(query)
        if (normalizedQuery.isEmpty()) {
            setlists
        } else {
            setlists.copy(
                filterKey = normalizedQuery,
                setlists = setlists.setlists.filter {
                    it.setlist.matchesSearch(normalizedQuery = normalizedQuery, songs = indexed.search.byFileName, normalizeSearchText = normalizeSearchText)
                },
            )
        }
    }.flowOn(Dispatchers.Default).asState(scope, ListedSetlists.Empty)

    /** The setlist the screen shows open, which is on screen while the screen is; see [ListedSetlists.openSetlistFileName]. */
    val openSetlistFileName = combine(setlistsWithSongs, snapshotFlow { setlistExpansion to reorderingFileName }) { listed, (expansion, reordering) ->
        listed.openSetlistFileName(expansion, reordering)
    }.distinctUntilChanged()

    init {
        // A search narrowed to one setlist opens it as the one listed alone, and it is kept the open one once the search
        // is closed or widened: it is the setlist the user went looking for. Not while the library is read, when the one
        // listed may be only the first found, and the one open before the process ended would be lost to it.
        scope.launch {
            setlistsWithSongs.collect { listed ->
                if (listed.isLibraryRead && !listed.filterKey.isNullOrEmpty()) listed.setlists.singleOrNull()?.let { setlistExpansion = SetlistExpansion.Chosen(it.setlist.fileName) }
            }
        }
    }

    /**
     * What the setlists screen shows instead of setlists, null while it has some. Same reasoning as
     * [songsPlaceholder]: without it a load in progress is indistinguishable from a user who has no setlists, and
     * the screen claims there are none for as long as reading the library takes. A library whose every setlist is
     * archived is told apart from one with no setlists at all, and from one whose setlists the search did not
     * match, for the same reason the song list tells its empty states apart: each of the three is answered by
     * something different, and only one of them by making a setlist.
     *
     * The list carries the counts it was built from, and while it is behind the library ([isListBehind]) the
     * placeholder keeps the value it had: the list is put together on another dispatcher and lands frames after the
     * library, and a placeholder answering for the old list in between would say every setlist is archived as the
     * first one arrives, or that there are none as an import into an empty library ends.
     */
    val setlistsPlaceholder = combine(screenData, setlistsWithSongs, isImporting) { screenData, listed, isImporting -> Triple(screenData, listed, isImporting) }
        .filterNot { (screenData, listed, _) -> isListBehind(screenData = screenData, listedCount = listed.libraryCount) { it.listedSetlists.size } }
        .map { (screenData, listed, isImporting) -> setlistListPlaceholder(screenData = screenData, listed = listed, isImporting = isImporting) }
        .asState(scope, Placeholder.LOADING)

    /**
     * A new setlist is followed by the song picker for it, since a setlist is created to have songs put into it and
     * the setlists screen offers no other way of doing that in one place. The picker takes the place of the form, only
     * where nothing else has been opened while the file was being written ([DialogHost.following]) and the library has
     * songs to pick from.
     */
    fun createSetlist(title: String, description: String, date: LocalDate, isCountdownShown: Boolean): Deferred<Boolean> {
        val openPicker = dialogHost.following<Setlist> { dialogHost.showDialog(DialogType.SongPicker(it)) }
        return messageSink.launchLibraryChange("create a setlist") {
            val setlist = createSetlist.invoke(title = title, description = description, date = date, isCountdownShown = isCountdownShown)
            // Open before the picker comes up over it, so the list behind the sheet is the one being filled.
            setlistExpansion = SetlistExpansion.Chosen(setlist.fileName)
            if (allSongs.value.isNotEmpty()) openPicker(setlist)
        }
    }

    /**
     * Creating a setlist from a setlist picker - of one song, or of the songs ticked in the selection mode - where the
     * only reason it is being created at that moment is that the songs should go into it. A song that is gone from the
     * library since the picker was opened is left out.
     */
    fun createSetlistWithSongs(title: String, description: String, date: LocalDate, isCountdownShown: Boolean, songFileNames: List<String>) =
        messageSink.launchLibraryChange("create a setlist with songs") {
            val entries = songFileNames.distinct().listed().map { newSetlistEntry(it, userPreferences.value) }
            createSetlist.invoke(title = title, description = description, date = date, isCountdownShown = isCountdownShown, entries = entries)
        }

    /**
     * Adds every one of [songFileNames] the setlist does not name yet to its end, as one write: the selection's Choose
     * setlists sheet, ticking a setlist for the songs. The ones it names already keep their places and their keys, and one
     * gone from the library since the sheet was opened is left out.
     */
    fun addSongsToSetlist(songFileNames: List<String>, setlistFileName: String) = messageSink.launchLibraryChange("add ${songFileNames.size} songs to a setlist") {
        updateEditableSetlist(setlistFileName) { it.withSongsAdded(songFileNames.listed(), userPreferences.value) } ?: messageSink.sendMessage(Message.OperationFailed)
    }

    private fun List<String>.listed() = allSongs.value.mapTo(mutableSetOf()) { it.fileName }.let { listed -> filter { it in listed } }

    /** Takes back what the selection's sheet added to the setlist, and nothing else, see [addSongsToSetlist]. */
    fun takeSongsOutOfSetlist(songFileNames: Collection<String>, setlistFileName: String) = messageSink.launchLibraryChange("take ${songFileNames.size} songs out of a setlist") {
        updateEditableSetlist(setlistFileName) { it.withSongsTakenOut(songFileNames) } ?: messageSink.sendMessage(Message.OperationFailed)
    }

    fun addSongToSetlist(songFileName: String, setlistFileName: String) = messageSink.launchLibraryChange("add a song to a setlist") {
        updateEditableSetlist(setlistFileName) { setlist ->
            if (setlist.entries.none { LibraryFiles.isSameLibraryName(it.songFileName, songFileName) }) {
                setlist.withSongsAtEnd(listOf(newSetlistEntry(songFileName, userPreferences.value)))
            } else {
                setlist
            }
        } ?: messageSink.sendMessage(Message.OperationFailed)
    }

    /**
     * Ticks one song of the song picker into the setlist or out of it. Each tick is that one song and nothing else,
     * applied to the setlist as the library has it at the time of the write rather than to the picker's copy: the
     * picker is ticked a row at a time, quickly and all into the same file, and the writes go through
     * [UpdateSetlistUseCase], which makes them one at a time and in the order they were asked for, so each tick is
     * applied to what the one before it left and none of them is lost. Nothing the picker did not touch is written back
     * from its snapshot, so a song another device added to the setlist while the sheet was open, or the order it was
     * given there, stays.
     *
     * A setlist that is gone by now - deleted by a sync run while the sheet was open, or unreadable - is not brought
     * back from the sheet's copy: that copy is the setlist as it was when the sheet opened, and nothing else in the app
     * recreates a setlist by changing it.
     */
    fun setSetlistSong(setlistFileName: String, songFileName: String, isTicked: Boolean) = messageSink.launchLibraryChange(if (isTicked) "tick a song in a setlist" else "untick a song in a setlist") {
        updateEditableSetlist(setlistFileName) { it.withSongTicked(songFileName, isTicked, userPreferences.value) } ?: messageSink.sendMessage(Message.OperationFailed)
    }

    /**
     * The title, the description, the date and its countdown are written together, since they are the whole of what
     * the user gets to say about a setlist. Only the title reaches the file name, so the setlist that comes back may be under a name
     * this one has never seen. Only the fields the sheet changed from what it [offered] are written; the rest are the
     * library's as they are now, since the dialog has held its copy since it was opened and a sync run may have
     * brought another device's description or date in since. One that is gone by now is not brought back, and saying
     * so is a failed operation rather than a sheet that closes as if it had saved.
     */
    fun editSetlist(offered: Setlist, title: String, description: String, date: LocalDate, isCountdownShown: Boolean) = messageSink.launchLibraryChange("edit a setlist") {
        val current = setlists.value.firstOrNull { it.fileName == offered.fileName }
            ?: error("The setlist to edit is gone.")
        if (current.isArchived) return@launchLibraryChange
        val details = mergedSetlistDetails(
            offered = offered.details,
            chosen = SetlistDetails(title = title, description = description, date = date, isCountdownShown = isCountdownShown),
            current = current.details,
        )
        if (details == current.details) return@launchLibraryChange
        val edited = editSetlist.invoke(
            fileName = offered.fileName,
            title = details.title,
            description = details.description,
            date = details.date,
            isCountdownShown = details.isCountdownShown,
        ) ?: error("The setlist to edit is gone.")
        // A new title renames the file, which the open setlist is known by.
        if (setlistExpansion == SetlistExpansion.Chosen(offered.fileName)) setlistExpansion = SetlistExpansion.Chosen(edited.fileName)
    }

    /**
     * A copy of the setlist under a title and a date of its own: it goes through [CreateSetlistUseCase] rather than
     * through a copied file name, so the copy gets its own name and none of the original's archived state - a copy is
     * made to be worked on.
     */
    fun duplicateSetlist(setlist: Setlist, title: String, description: String, date: LocalDate, isCountdownShown: Boolean) = messageSink.launchLibraryChange("duplicate a setlist") {
        reorderingSetlistFileName = null
        // An archived setlist is copied too, since a set that has been played is the likeliest start for the next one.
        // The sheet's copy is the setlist as it was when the sheet opened; a sync run or a song rename since then has moved
        // the entries on, and the copy is made of the setlist as it is.
        val current = setlists.value.firstOrNull { it.fileName == setlist.fileName }
            ?: error("The setlist to duplicate is gone.")
        createSetlist.invoke(title = title, description = description, date = date, isCountdownShown = isCountdownShown, entries = current.entries, closingBreaks = current.closingBreaks)
    }

    /** Archiving is the way a setlist that has been played is put away without the songs in it being lost. */
    fun setSetlistArchived(setlist: Setlist, isArchived: Boolean) = messageSink.launchLibraryChange(if (isArchived) "archive a setlist" else "restore an archived setlist") {
        reorderingSetlistFileName = null
        updateSetlist(setlist.fileName) { it.copy(isArchived = isArchived) } ?: messageSink.sendMessage(Message.OperationFailed)
    }

    /** The transposition of the song travels in the entry, so removing it takes the transposition with it. */
    fun removeSongFromSetlist(songFileName: String, setlistFileName: String) = messageSink.launchLibraryChange("remove a song from a setlist") {
        updateEditableSetlist(setlistFileName) { setlist ->
            setlist.keepingSongs { !LibraryFiles.isSameLibraryName(it.songFileName, songFileName) }
        } ?: messageSink.sendMessage(Message.OperationFailed)
    }

    /**
     * Writes the order a drag ended on, as one write rather than one per row the finger crossed: a move worked out
     * from [setlists], which only catches up once the previous write has been round tripped through the repository,
     * would be recomputed from an order one or more moves out of date.
     *
     * [itemIds] is the order of songs and breaks the screen was showing (`SetlistItem.id`), which a sync run or another write
     * may have overtaken by the time this one runs, so it is merged into the setlist as the library has it then ([withItemOrder]).
     *
     * [onNotWritten] is called when nothing was written: the write failed, the setlist is gone, or it is archived and
     * so refused the order. A drag's screen holds the order it drew until the library agrees with it, which a write
     * that never happened would leave it waiting for.
     */
    fun reorderSetlist(setlistFileName: String, itemIds: List<String>, onNotWritten: () -> Unit = {}) = messageSink.launchLibraryChange("reorder a setlist") {
        var isWritten = false
        try {
            isWritten = updateEditableSetlist(setlistFileName) { it.withItemOrder(itemIds) }?.isArchived == false
        } finally {
            if (!isWritten) onNotWritten()
        }
    }

    /** Read the current archived state inside the serialized update, including for already-open dialogs. */
    suspend fun updateEditableSetlist(fileName: String, transform: (Setlist) -> Setlist): Setlist? =
        updateSetlist(fileName) { setlist ->
            if (setlist.isArchived) setlist else transform(setlist)
        }.also { setlist ->
            if (reorderingSetlistFileName == fileName && (setlist == null || setlist.isArchived || setlist.itemCount < 2)) {
                reorderingSetlistFileName = null
            }
        }

    fun setShouldShowArchivedSetlists(value: Boolean) = changeUserPreferences { copy(shouldShowArchivedSetlists = value) }

    fun setSetlistSortingMode(value: SetlistSortingMode) = changeUserPreferences { copy(setlistSortingMode = value) }
}
