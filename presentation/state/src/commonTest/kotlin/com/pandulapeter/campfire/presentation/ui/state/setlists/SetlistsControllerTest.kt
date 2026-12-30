/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.presentation.ui.LowercaseSearchText
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import com.pandulapeter.campfire.presentation.ui.search.SongSearchSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SetlistsControllerTest {

    private val gig = setlist("gig.setlist.json", "a.cho", "b.cho", "c.cho")
    private val played = setlist("played.setlist.json", "a.cho", "b.cho", isArchived = true)
    private val rehearsal = setlist("rehearsal.setlist.json", "d.cho")
    private val files = FakeSetlistFiles(gig, played, rehearsal)
    private val indexedSongs = MutableStateFlow(
        LibraryState.IndexedSongs(sections = emptyList(), search = SongSearchSnapshot.Empty, filterKey = "", orderKey = "", sorted = emptyList(), isLibraryRead = true),
    )

    @Test
    fun `an archived setlist is not changed by an edit of its songs`() = runTest {
        val controller = controller()
        controller.addSongToSetlist(songFileName = "d.cho", setlistFileName = played.fileName)
        controller.removeSongFromSetlist(songFileName = "a.cho", setlistFileName = played.fileName)
        runCurrent()
        assertEquals(played, files[played.fileName])
    }

    @Test
    fun `a song is added to a setlist once`() = runTest {
        val controller = controller()
        controller.addSongToSetlist(songFileName = "d.cho", setlistFileName = gig.fileName)
        controller.addSongToSetlist(songFileName = "a.cho", setlistFileName = gig.fileName)
        controller.addSongToSetlist(songFileName = "d.cho", setlistFileName = gig.fileName)
        runCurrent()
        assertEquals(listOf("a.cho", "b.cho", "c.cho", "d.cho"), songsOf(gig.fileName))
    }

    @Test
    fun `a song gone from the library while its selection’s sheet is open goes into no setlist`() = runTest {
        val controller = controller()
        controller.addSongsToSetlist(songFileNames = listOf("gone.cho", "d.cho"), setlistFileName = gig.fileName)
        controller.createSetlistWithSongs(title = "New", description = "", date = gig.date, isCountdownShown = false, songFileNames = listOf("d.cho", "gone.cho"))
        runCurrent()
        assertEquals(listOf("a.cho", "b.cho", "c.cho", "d.cho"), songsOf(gig.fileName))
        assertEquals(listOf("d.cho"), songsOf("new.setlist.json"))
    }

    @Test
    fun `removing a song takes every entry of it out of the setlist`() = runTest {
        files.write(gig.copy(entries = gig.entries + Setlist.Entry(songFileName = "a.cho", transposition = 2)))
        val controller = controller()
        controller.removeSongFromSetlist(songFileName = "a.cho", setlistFileName = gig.fileName)
        runCurrent()
        assertEquals(listOf("b.cho", "c.cho"), songsOf(gig.fileName))
    }

    @Test
    fun `a duplicate copies the setlist’s songs as the library has them not as the sheet saw them`() = runTest {
        val controller = controller()
        val offered = played.copy(entries = listOf(Setlist.Entry(songFileName = "old.cho")))
        controller.duplicateSetlist(offered, title = "Encore", description = "Again", date = LocalDate(2026, 5, 1), isCountdownShown = false)
        runCurrent()
        val copy = files.setlists.value.single { it.title == "Encore" }
        assertEquals(played.entries, copy.entries)
        assertEquals("Again", copy.description)
        assertFalse(copy.isArchived)
        assertEquals(played, files[played.fileName])
    }

    @Test
    fun `a setlist made of songs is never written without them`() = runTest {
        val controller = controller()
        val date = LocalDate(2026, 5, 1)
        controller.createSetlistWithSongs(title = "Encore", description = "", date = date, isCountdownShown = false, songFileNames = listOf("a.cho", "b.cho", "a.cho"))
        controller.duplicateSetlist(gig, title = "Again", description = "", date = date, isCountdownShown = false)
        runCurrent()
        assertEquals(listOf(listOf("a.cho", "b.cho"), listOf("a.cho", "b.cho", "c.cho")), files.writes.map { setlist -> setlist.entries.map { it.songFileName } })
    }

    @Test
    fun `a reorder is written where the setlist takes it`() = runTest {
        var isNotWritten = false
        controller().reorderSetlist(gig.fileName, listOf("c.cho", "a.cho", "b.cho")) { isNotWritten = true }
        runCurrent()
        assertEquals(listOf("c.cho", "a.cho", "b.cho"), songsOf(gig.fileName))
        assertFalse(isNotWritten)
    }

    @Test
    fun `a reorder an archived or missing setlist refuses says it was not written`() = runTest {
        val controller = controller()
        var notWritten = 0
        controller.reorderSetlist(played.fileName, listOf("b.cho", "a.cho")) { notWritten++ }
        controller.reorderSetlist("gone.setlist.json", listOf("b.cho", "a.cho")) { notWritten++ }
        runCurrent()
        assertEquals(2, notWritten)
        assertEquals(listOf("a.cho", "b.cho"), songsOf(played.fileName))
    }

    @Test
    fun `a change of a setlist that is gone says that it failed`() = runTest {
        val messageSink = MessageSink(backgroundScope)
        val controller = controller(messageSink)
        val gone = gig.copy(fileName = "gone.setlist.json")
        val changes = listOf<() -> Unit>(
            { controller.addSongToSetlist(songFileName = "d.cho", setlistFileName = gone.fileName) },
            { controller.removeSongFromSetlist(songFileName = "a.cho", setlistFileName = gone.fileName) },
            { controller.takeSongsOutOfSetlist(songFileNames = listOf("a.cho"), setlistFileName = gone.fileName) },
            { controller.setSetlistArchived(gone, isArchived = true) },
        )
        changes.forEachIndexed { index, change ->
            change()
            runCurrent()
            assertEquals(List(index + 1) { Message.OperationFailed }, messageSink.messageQueue.value.map { it.value })
        }
        // One that is there but refuses the change, being archived, is no failure.
        controller.addSongToSetlist(songFileName = "d.cho", setlistFileName = played.fileName)
        runCurrent()
        assertEquals(changes.size, messageSink.messageQueue.value.size)
    }

    @Test
    fun `the reorder mode ends once its setlist is archived`() = runTest {
        val controller = controller()
        controller.reorderingSetlistFileName = played.fileName
        controller.updateEditableSetlist(played.fileName) { it.copy(entries = emptyList()) }
        assertEquals(null, controller.reorderingSetlistFileName)
        assertTrue(files[played.fileName]?.entries?.isNotEmpty() == true)
    }

    @Test
    fun `a new setlist a reordered one and a revealed one are opened`() = runTest {
        val controller = controller()
        assertEquals(SetlistExpansion.Unchosen, controller.setlistExpansion)
        controller.createSetlist(title = "Encore", description = "", date = LocalDate(2026, 5, 1), isCountdownShown = false)
        runCurrent()
        assertEquals(SetlistExpansion.Chosen("encore.setlist.json"), controller.setlistExpansion)
        controller.reorderingSetlistFileName = gig.fileName
        controller.reorderingSetlistFileName = null
        assertEquals(SetlistExpansion.Chosen(gig.fileName), controller.setlistExpansion)
        controller.revealSetlist(rehearsal.fileName, isAnimated = false)
        assertEquals(SetlistExpansion.Chosen(rehearsal.fileName), controller.setlistExpansion)
    }

    @Test
    fun `the open setlist or none is still open in a restored process`() = runTest {
        val savedState = SavedStateHandle()
        listOf(SetlistExpansion.Chosen(gig.fileName), SetlistExpansion.Chosen(null)).forEach { chosen ->
            controller(savedState = savedState).setlistExpansion = chosen
            assertEquals(chosen, controller(savedState = savedState).setlistExpansion)
        }
    }

    @Test
    fun `an edit that renames the open setlist keeps it open`() = runTest {
        val controller = controller()
        controller.setlistExpansion = SetlistExpansion.Chosen(gig.fileName)
        controller.editSetlist(gig, title = "Renamed", description = "", date = gig.date, isCountdownShown = false)
        runCurrent()
        assertEquals(SetlistExpansion.Chosen("renamed.setlist.json"), controller.setlistExpansion)
    }

    @Test
    fun `the listed setlists carry the query they were narrowed by not the text of a closed search`() = runTest {
        val controller = controller()
        // The listing is combined on another thread, so a query typed before the setlists are read would narrow the empty
        // listing the state starts with.
        controller.setlistsWithSongs.first { it.setlists.isNotEmpty() }
        val search = controller.setlistsSearch
        search.open()
        search.textFieldState.setTextAndPlaceCursorAtEnd("GIG")
        Snapshot.sendApplyNotifications()
        val narrowed = controller.setlistsWithSongs.first { !it.filterKey.isNullOrEmpty() }
        assertEquals("gig", narrowed.filterKey)
        assertEquals(listOf(gig.fileName), narrowed.setlists.map { it.setlist.fileName })
        search.close()
        Snapshot.sendApplyNotifications()
        controller.setlistsWithSongs.first { it.filterKey == "" }
        search.textFieldState.setTextAndPlaceCursorAtEnd("rehearsal")
        Snapshot.sendApplyNotifications()
        indexedSongs.value = indexedSongs.value.copy(isLibraryRead = false)
        val unnarrowed = controller.setlistsWithSongs.first { !it.isLibraryRead }
        assertEquals("", unnarrowed.filterKey)
        assertEquals(listOf(gig.fileName, rehearsal.fileName), unnarrowed.setlists.map { it.setlist.fileName }.sorted())
    }

    @Test
    fun `the setlist a search narrows to stays open once the search is closed`() = runTest {
        val controller = controller()
        controller.setlistsWithSongs.first { it.setlists.isNotEmpty() }
        controller.setlistExpansion = SetlistExpansion.Chosen(gig.fileName)
        controller.setlistsSearch.open()
        controller.setlistsSearch.textFieldState.setTextAndPlaceCursorAtEnd("rehearsal")
        Snapshot.sendApplyNotifications()
        controller.setlistsWithSongs.first { it.filterKey == "rehearsal" }
        runCurrent()
        controller.setlistsSearch.close()
        Snapshot.sendApplyNotifications()
        val unnarrowed = controller.setlistsWithSongs.first { it.filterKey == "" }
        assertEquals(rehearsal.fileName, unnarrowed.openSetlistFileName(controller.setlistExpansion, reorderingFileName = null))
    }

    @Test
    fun `a search that has found one setlist so far leaves the open one alone until the library is read`() = runTest {
        indexedSongs.value = indexedSongs.value.copy(isLibraryRead = false)
        val controller = controller()
        controller.setlistExpansion = SetlistExpansion.Chosen(rehearsal.fileName)
        controller.setlistsSearch.open()
        controller.setlistsSearch.textFieldState.setTextAndPlaceCursorAtEnd("gig")
        Snapshot.sendApplyNotifications()
        controller.setlistsWithSongs.first { it.filterKey == "gig" }
        runCurrent()
        assertEquals(SetlistExpansion.Chosen(rehearsal.fileName), controller.setlistExpansion)
        indexedSongs.value = indexedSongs.value.copy(isLibraryRead = true)
        controller.setlistsWithSongs.first { it.isLibraryRead }
        runCurrent()
        assertEquals(SetlistExpansion.Chosen(gig.fileName), controller.setlistExpansion)
    }

    @Test
    fun `the search keeps whether the library has been read`() = runTest {
        indexedSongs.value = indexedSongs.value.copy(isLibraryRead = false)
        val controller = controller()
        controller.setlistsSearch.open()
        controller.setlistsSearch.textFieldState.setTextAndPlaceCursorAtEnd("gig")
        Snapshot.sendApplyNotifications()
        assertFalse(controller.setlistsWithSongs.first { it.filterKey == "gig" }.isLibraryRead)
        indexedSongs.value = indexedSongs.value.copy(isLibraryRead = true)
        val read = controller.setlistsWithSongs.first { it.isLibraryRead }
        assertEquals("gig", read.filterKey)
        assertEquals(listOf(gig.fileName), read.setlists.map { it.setlist.fileName })
    }

    private fun songsOf(fileName: String) = files[fileName]?.entries?.map { it.songFileName }

    private fun song(fileName: String) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0L, size = 0L,
    )

    private fun setlist(fileName: String, vararg songs: String, isArchived: Boolean = false) = Setlist(
        fileName = fileName,
        title = fileName.removeSuffix(".setlist.json"),
        description = "",
        date = LocalDate(2026, 1, 1),
        isArchived = isArchived,
        entries = songs.map { Setlist.Entry(songFileName = it) },
        size = 0L,
    )

    private fun TestScope.controller(messageSink: MessageSink = MessageSink(backgroundScope), savedState: SavedStateHandle = SavedStateHandle()) = SetlistsController(
        scope = backgroundScope,
        savedStateStore = SavedStateStore(savedState, backgroundScope),
        backStack = emptyList(),
        userPreferences = MutableStateFlow(null),
        setlists = files.setlists,
        allSongs = MutableStateFlow(listOf("a.cho", "b.cho", "c.cho", "d.cho").map(::song)),
        indexedSongs = indexedSongs,
        screenData = MutableStateFlow<DataState<ScreenData>>(DataState.Loading(null)),
        isImporting = MutableStateFlow(false),
        dialogHost = DialogHost(backgroundScope),
        messageSink = messageSink,
        createSetlist = files,
        editSetlist = files,
        updateSetlist = files,
        normalizeSearchText = LowercaseSearchText,
        changeUserPreferences = {},
    )
}
