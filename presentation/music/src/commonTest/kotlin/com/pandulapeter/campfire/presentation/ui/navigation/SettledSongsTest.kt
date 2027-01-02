/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import kotlin.random.Random
import androidx.lifecycle.SavedStateHandle
import androidx.compose.runtime.mutableIntStateOf
import com.pandulapeter.campfire.presentation.ui.chords.ChordLibraryState
import com.pandulapeter.campfire.presentation.ui.components.SearchState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.scales.ScaleLibraryState
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Which songs the player has opened, told of by [SettledSongs] as the back stack and the pagers move. */
class SettledSongsTest {

    private val savedStateHandle = SavedStateHandle()
    private val opened = mutableListOf<String>()

    private fun TestScope.navigator(scope: CoroutineScope = backgroundScope) = Navigator(
        savedStateStore = SavedStateStore(savedStateHandle, scope),
        dialogHost = DialogHost(scope),
        songsSearch = { SearchState() },
        setlistsSearch = { SearchState() },
        importReportSearch = { SearchState() },
        chordLibrary = { ChordLibraryState(keyIndex = mutableIntStateOf(0)) },
        scaleLibrary = { ScaleLibraryState(keyIndex = mutableIntStateOf(0)) },
        onboardingSteps = { emptyList() },
        topLevelDestinations = { CampfireDestination.TopLevel.entries },
        userPreferences = { null },
        hasUnsavedEditorText = { false },
        unsavedChangesQuestion = { null },
        isSetlistReordering = { false },
        endSetlistReordering = {},
        isSongSelecting = { false },
        endSongSelection = {},
        onTransitionEnded = {},
    ).also { it.settledSongs.onSongOpened = opened::add }

    private fun screen(vararg songs: String, initialIndex: Int = 0, importPreview: ImportPreview? = null) =
        CampfireDestination.SongDetails(songFileNames = songs.toList(), setlistFileName = null, initialIndex = initialIndex, importPreview = importPreview)

    /** What the screen does once its pager rests on [songFileName]. */
    private fun Navigator.open(screen: CampfireDestination.SongDetails, songFileName: String) {
        updateBackStack { add(screen) }
        onSongDetailsPageSettled(screen, songFileName)
    }

    @Test
    fun `a song is opened as its screen settles on it and each song paged to after it`() = runTest {
        val navigator = navigator()
        val pager = screen("a.cho", "b.cho", "c.cho")
        navigator.updateBackStack { add(pager) }
        assertTrue(opened.isEmpty())
        navigator.onSongDetailsPageSettled(pager, "a.cho")
        // b is swiped past: a pager settles on no page it does not rest on.
        navigator.onSongDetailsPageSettled(pager, "c.cho")
        navigator.onSongDetailsPageSettled(pager, "a.cho")
        assertEquals(listOf("a.cho", "c.cho", "a.cho"), opened)
    }

    @Test
    fun `the same song opened again is opened again`() = runTest {
        val navigator = navigator()
        navigator.open(screen("a.cho"), "a.cho")
        navigator.popBackStack()
        navigator.open(screen("a.cho"), "a.cho")
        assertEquals(listOf("a.cho", "a.cho"), opened)
    }

    @Test
    fun `coming back to a song from Settings or the editor or settling on it again opens nothing`() = runTest {
        val navigator = navigator()
        val pager = screen("a.cho", "b.cho")
        navigator.open(pager, "b.cho")
        navigator.updateBackStack { add(CampfireDestination.SongEditor(fileName = "b.cho")) }
        navigator.popBackStack()
        navigator.updateBackStack { add(CampfireDestination.Settings) }
        navigator.popBackStack()
        navigator.onSongDetailsPageSettled(pager, "b.cho")
        assertEquals(listOf("b.cho"), opened)
    }

    @Test
    fun `closing a song’s screen opens the song it uncovers`() = runTest {
        val navigator = navigator()
        navigator.open(screen("a.cho"), "a.cho")
        navigator.open(screen("b.cho"), "b.cho")
        navigator.popBackStack()
        assertEquals(listOf("a.cho", "b.cho", "a.cho"), opened)
    }

    @Test
    fun `a stack restored opens nothing until the player turns to another song`() = runTest {
        navigator().updateBackStack { add(screen("a.cho", "b.cho")) }
        val restored = navigator()
        val pager = restored.backStack.last() as CampfireDestination.SongDetails
        // Where it rests first need not be the page it was opened on.
        restored.onSongDetailsPageSettled(pager, "b.cho")
        assertTrue(opened.isEmpty())
        restored.onSongDetailsPageSettled(pager, "a.cho")
        assertEquals(listOf("a.cho"), opened)
    }

    @Test
    fun `a stack restored under the editor opens nothing as the editor is left`() = runTest {
        navigator().updateBackStack {
            add(screen("a.cho"))
            add(CampfireDestination.SongEditor(fileName = "a.cho"))
        }
        val restored = navigator()
        restored.popBackStack()
        restored.onSongDetailsPageSettled(restored.backStack.last() as CampfireDestination.SongDetails, "a.cho")
        assertTrue(opened.isEmpty())
    }

    @Test
    fun `a song taken from under the player opens nothing and the next one they turn to does`() = runTest {
        val navigator = navigator()
        val pager = screen("a.cho", "b.cho", "c.cho")
        navigator.open(pager, "b.cho")
        navigator.onSongDetailsPageSettled(pager, "c.cho", shown = listOf("a.cho", "c.cho"))
        navigator.updateBackStack { add(CampfireDestination.Settings) }
        navigator.popBackStack()
        navigator.onSongDetailsPageSettled(pager, "c.cho", shown = listOf("a.cho", "c.cho"))
        assertEquals(listOf("b.cho"), opened)
        navigator.onSongDetailsPageSettled(pager, "a.cho", shown = listOf("a.cho", "c.cho"))
        assertEquals(listOf("b.cho", "a.cho"), opened)
    }

    @Test
    fun `a song taken out before the one read opens nothing though the pager finds its page again only after`() = runTest {
        val navigator = navigator()
        val pager = screen("a.cho", "b.cho", "c.cho")
        navigator.open(pager, "b.cho")
        navigator.onSongDetailsPageSettled(pager, "c.cho", shown = listOf("b.cho", "c.cho"))
        navigator.onSongDetailsPageSettled(pager, "b.cho", shown = listOf("b.cho", "c.cho"))
        assertEquals(listOf("b.cho"), opened)
        navigator.onSongDetailsPageSettled(pager, "c.cho", shown = listOf("b.cho", "c.cho"))
        assertEquals(listOf("b.cho", "c.cho"), opened)
    }

    /** Songs taken out and put in around the player, who pages and looks into Settings: only a page they turned is an opening. */
    @Test
    fun `whatever the library does only the pages the player turns open songs`() = runTest {
        repeat(300) { seed ->
            val random = Random(seed)
            val navigator = navigator()
            opened.clear()
            val songs = MutableList(8) { "$it.cho" }
            val pager = screen(*songs.toTypedArray())
            var isOn = songs.random(random)
            val isReopened = random.nextBoolean()
            navigator.updateBackStack { add(pager) }
            if (isReopened) navigator.settledSongs.takeAsOpened()
            fun settle(songFileName: String) = navigator.onSongDetailsPageSettled(pager, songFileName, shown = songs.toList())
            settle(isOn)
            val turnedTo = if (isReopened) mutableListOf() else mutableListOf(isOn)
            repeat(12) { step ->
                when (random.nextInt(4)) {
                    0 -> {
                        isOn = songs.random(random).also { if (it != isOn) turnedTo += it }
                        settle(isOn)
                    }
                    1 -> {
                        navigator.updateBackStack { add(CampfireDestination.Settings) }
                        navigator.popBackStack()
                    }
                    else -> {
                        val page = songs.indexOf(isOn)
                        if (random.nextBoolean() || songs.size < 2) songs.add(random.nextInt(songs.size + 1), "new $step.cho") else songs.removeAt(random.nextInt(songs.size))
                        // The pager stays on the page's number for a moment, and then finds its song where that is still there.
                        val atPage = songs[page.coerceAtMost(songs.lastIndex)]
                        settle(atPage)
                        if (isOn in songs) settle(isOn) else isOn = atPage
                    }
                }
                assertEquals(turnedTo, opened, "Seed $seed, step $step")
            }
        }
    }

    @Test
    fun `a song uncovered later than by the closing of one that is gone is opened`() = runTest {
        val navigator = navigator()
        navigator.open(screen("a.cho"), "a.cho")
        navigator.updateBackStack { add(CampfireDestination.Settings) }
        navigator.open(screen("b.cho"), "b.cho")
        navigator.settledSongs.closeByItself { navigator.popBackStack() }
        assertEquals(listOf("a.cho", "b.cho"), opened)
        navigator.popBackStack()
        assertEquals(listOf("a.cho", "b.cho", "a.cho"), opened)
    }

    @Test
    fun `a screen closing as its song is gone opens nothing under it`() = runTest {
        val navigator = navigator()
        navigator.open(screen("a.cho"), "a.cho")
        navigator.open(screen("b.cho"), "b.cho")
        navigator.settledSongs.closeByItself { navigator.popBackStack() }
        navigator.onSongDetailsPageSettled(navigator.backStack.last() as CampfireDestination.SongDetails, "a.cho")
        assertEquals(listOf("a.cho", "b.cho"), opened)
    }

    @Test
    fun `the song a start goes back to by itself is not opened`() = runTest {
        val navigator = navigator()
        val pager = screen("a.cho", "b.cho")
        navigator.updateBackStack { add(pager) }
        navigator.settledSongs.takeAsOpened()
        navigator.onSongDetailsPageSettled(pager, "a.cho")
        navigator.onSongDetailsPageSettled(pager, "b.cho")
        assertEquals(listOf("b.cho"), opened)
    }

    @Test
    fun `a browser’s Back opens the song of the screen it leads to`() = runTest {
        val navigator = navigator()
        navigator.open(screen("a.cho"), "a.cho")
        val first = navigator.navigationState
        navigator.popBackStack()
        navigator.open(screen("b.cho"), "b.cho")
        assertTrue(navigator.restoreNavigationState(first))
        navigator.onSongDetailsPageSettled(navigator.backStack.last() as CampfireDestination.SongDetails, "a.cho")
        assertEquals(listOf("a.cho", "b.cho", "a.cho"), opened)
    }

    @Test
    fun `a renamed song is still the one opened`() = runTest {
        val navigator = navigator()
        val pager = screen("a.cho")
        navigator.open(pager, "a.cho")
        navigator.followSongRename(from = "a.cho", to = "b.cho")
        navigator.onSongDetailsPageSettled(pager, "b.cho")
        assertEquals(listOf("a.cho"), opened)
    }

    @Test
    fun `an import preview opens no song and the song imported from it does`() = runTest {
        val navigator = navigator()
        navigator.open(screen(importPreview = ImportPreview.singleSong(reviewId = "review")), "staged.cho")
        assertTrue(opened.isEmpty())
        navigator.popBackStack()
        navigator.open(screen("a.cho"), "a.cho")
        assertEquals(listOf("a.cho"), opened)
    }
}
