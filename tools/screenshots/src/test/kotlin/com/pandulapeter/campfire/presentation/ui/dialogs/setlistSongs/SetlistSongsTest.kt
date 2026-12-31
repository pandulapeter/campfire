/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.setlistSongs

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_open_setlist_songs
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Going to another song of the setlist by its name, from the pager bar's place in it. */
@OptIn(ExperimentalTestApi::class)
internal class SetlistSongsTest {

    @Test
    fun `the setlist’s place opens its songs on the one being read, and one picked is gone to, in read only mode as elsewhere`() = runSetlistTest(count = 12) {
        runOnIdle { viewModel.preferencesController.setPerformanceModeEnabled(true) }
        waitForIdle()
        tap(place())
        onNode(row(0)).assertIsSelected()
        tap(row(4))
        awaitSong(index = 4, count = 12)
        tap(place())
        onNode(row(4)).assertIsSelected()
        // The one being read, which only closes the sheet.
        tap(row(4))
        awaitSong(index = 4, count = 12)
    }

    @Test
    fun `a setlist of 500 songs opens on the one being read, however far down it is`() = runSetlistTest(count = 500) {
        val destination = viewModel.navigator.backStack.last() as CampfireDestination.SongDetails
        runOnIdle { viewModel.navigator.setlistJump.turnTo(destination, fileNameOf(420)) }
        awaitSong(index = 420, count = 500)
        tap(place())
        onNode(row(420)).assertIsDisplayed()
        onNode(row(420)).assertIsSelected()
        onNode(row(418)).assertIsDisplayed()
    }

    @Test
    fun `a setlist of one song has nowhere to go`() = runSetlistTest(count = 1) {
        onNode(place()).assertDoesNotExist()
    }

    /** With songs missing from the library, steps between, and the screen made anew while it turns, as Android does with an activity. */
    @Test
    fun `the song picked is the one read whatever comes before and during the turn`() = runSetlistTest(count = COUNT, missing = MISSING) {
        val random = Random(SEED)
        val present = (0 until COUNT) - MISSING
        var page = 0
        repeat(STEPS) { step ->
            val action = random.nextInt(6)
            when (action) {
                0 -> if (page < present.lastIndex) tap(barButton(Res.string.song_details_next_song)).also { page++ }
                1 -> if (page > 0) tap(barButton(Res.string.song_details_previous_song)).also { page-- }
                2 -> if (random.nextBoolean()) resizeWindow(360.dp, 640.dp) else resizeWindow(1024.dp, 720.dp)
                else -> {
                    page = random.nextInt(present.size)
                    tap(place())
                    scrollIntoSheet(present[page])
                    if (action == 3) {
                        // The frames of the fade, any of which the screen may go in.
                        mainClock.autoAdvance = false
                        onNode(row(present[page])).performTouchInput { click() }
                        repeat(random.nextInt(0, 12)) { mainClock.advanceTimeByFrame() }
                        mainClock.autoAdvance = true
                        recreate()
                    } else {
                        onNode(row(present[page])).performTouchInput { click() }
                    }
                }
            }
            awaitSong(index = present[page], count = COUNT, note = "step $step, action $action")
        }
    }

    private fun runSetlistTest(count: Int, missing: Set<Int> = emptySet(), test: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = ((0 until count) - missing).associate { "songs/${fileNameOf(it)}" to "{title: ${titleOf(it)}}\n{artist: Nobody}\n\n[C]Line of $it\n".encodeToByteArray() } +
            ("setlists/friday.setlist.json" to """{"title": "Friday", "songs": [${(0 until count).joinToString { """{"file": "${fileNameOf(it)}"}""" }}]}""".encodeToByteArray()),
    ) {
        val setlist = "friday.setlist.json"
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.libraryState.songLookup.value.isLibraryRead && viewModel.setlistsController.setlistsWithSongs.value.setlists.any { it.setlist.fileName == setlist } }
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        val listed = viewModel.setlistsController.setlistsWithSongs.value.setlists.first { it.setlist.fileName == setlist }
        runOnIdle { viewModel.navigator.openSongInSetlist(listed, listed.songs.first()) }
        waitForIdle()
        test()
    }

    /** The pager bar's pill. */
    private fun AppTestScope.place() = hasClickLabel(string(Res.string.song_details_open_setlist_songs))

    /** A step button of the pager bar, which goes at once, where the page's own of that name asks first. */
    private fun AppTestScope.barButton(label: StringResource) = hasContentDescription(string(label)) and hasAnySibling(hasAnyDescendant(place()))

    private fun row(index: Int) = hasText(titleOf(index)) and isSelectable()

    /** The list holds only the rows in sight, and what has just come up takes a press for the second of a double tap. */
    private fun AppTestScope.scrollIntoSheet(index: Int) {
        mainClock.advanceTimeBy(DOUBLE_TAP_MILLIS)
        onNode(hasScrollToNodeAction() and hasAnyAncestor(isDialog())).performScrollToNode(row(index))
        waitForIdle()
    }

    /** The song at [index] is on screen, numbered by its place among all [count], with the sheet closed. */
    private fun AppTestScope.awaitSong(index: Int, count: Int, note: String = "") {
        waitForIdle()
        val destination = viewModel.navigator.backStack.last() as CampfireDestination.SongDetails
        assertEquals(fileNameOf(index), viewModel.navigator.currentSongFileName(destination), note)
        assertNull(viewModel.dialogHost.visibleDialog.value, note)
        assertNull(viewModel.navigator.setlistJump.request, note)
        val shown = onNode(place()).fetchSemanticsNode().config.let { it.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } + it.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        assertEquals("${index + 1} / $count", shown.last().filter { it.isLetterOrDigit() || it == ' ' || it == '/' }.removePrefix("Friday").trim(), note)
        onNode(hasText("Line of $index", substring = false)).assertIsDisplayed()
    }

    private companion object {
        const val COUNT = 20
        const val STEPS = 40
        const val SEED = 7
        const val TIMEOUT_MILLIS = 10_000L
        const val DOUBLE_TAP_MILLIS = 500L
        val MISSING = setOf(0, 3, 4, 11, 19)

        fun titleOf(index: Int) = "Jumped ${index.toString().padStart(3, '0')}"

        fun fileNameOf(index: Int) = "nobody-jumped_${index.toString().padStart(3, '0')}.cho"
    }
}
