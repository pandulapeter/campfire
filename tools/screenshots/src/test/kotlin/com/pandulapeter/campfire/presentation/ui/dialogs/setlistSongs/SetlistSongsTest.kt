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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_open_setlist_songs
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.presentation.resources.song_details_up_next
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.StringResource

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

    @Test
    fun `a song picked is read from its first line, wherever it was left`() = runSetlistTest(count = 8, lines = 80) {
        val first = hasText("Line of 1")
        for (between in listOf(2, 6)) {
            pick(1)
            onNode(first).assertIsDisplayed()
            var steps = 0
            while (onAllNodes(hasText("Line 79 of 1")).fetchSemanticsNodes().none { it.boundsInRoot.height > 0f }) {
                check(steps++ < MAX_STEPS) { "The song's end was not reached." }
                onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                waitForIdle()
            }
            onNode(first).assertIsNotDisplayed()
            pick(between)
            pick(1)
            onNode(first).assertIsDisplayed()
            pick(0)
        }
    }

    @Test
    fun `the second tap of a double tap on the next song's prompt does not open the setlist's songs`() = runSetlistTest(count = 3) {
        val prompt = prompt(1)
        onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        waitUntil { onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNode(prompt).performTouchInput { doubleClick() }
        awaitSong(index = 1, count = 3)
        tap(place())
        onNode(row(1)).assertIsSelected()
    }

    @Test
    fun `the song still on screen picked while another is turned to is stayed on`() = runSetlistTest(count = 6) {
        val destination = viewModel.navigator.backStack.last() as CampfireDestination.SongDetails
        tap(place())
        mainClock.autoAdvance = false
        runOnUiThread { viewModel.navigator.setlistJump.turnTo(destination, fileNameOf(4)) }
        mainClock.advanceTimeByFrame()
        assertEquals(fileNameOf(0), viewModel.navigator.currentSongFileName(destination))
        onNode(row(0)).performTouchInput { click() }
        mainClock.autoAdvance = true
        awaitSong(index = 0, count = 6)
    }

    @Test
    fun `a song gone from the setlist is not turned to, and a finger on the pages ends the turn`() = runSetlistTest(count = 6) {
        val destination = viewModel.navigator.backStack.last() as CampfireDestination.SongDetails
        runOnIdle { viewModel.navigator.setlistJump.turnTo(destination, fileNameOf(6)) }
        awaitSong(index = 0, count = 6)
        mainClock.autoAdvance = false
        runOnUiThread { viewModel.navigator.setlistJump.turnTo(destination, fileNameOf(4)) }
        mainClock.advanceTimeByFrame()
        onRoot().performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(x = -width / 25f, y = 0f)) }
        }
        mainClock.autoAdvance = true
        waitForIdle()
        assertNull(viewModel.navigator.setlistJump.request)
        onRoot().performTouchInput { up() }
        awaitSong(index = 1, count = 6)
    }

    @Test
    fun `the place in a setlist deleted under the song opens nothing`() = runSetlistTest(count = 3) {
        onNode(place()).assertExists()
        runOnIdle { viewModel.setlistDeletionController.deleteSetlist(fileName = "friday.setlist.json", title = "Friday") }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.libraryState.setlists.value.isEmpty() }
        waitForIdle()
        assertIs<CampfireDestination.SongDetails>(viewModel.navigator.backStack.last())
        onNode(place()).assertDoesNotExist()
    }

    /**
     * With songs missing from the library, steps between and through the songs, a double tap where one ends, and the screen made
     * anew while it turns, as Android does with an activity.
     */
    @Test
    fun `the song picked is the one read from its first line whatever comes before and during the turn`() = runSetlistTest(count = COUNT, missing = MISSING, lines = 40) {
        val random = Random(SEED)
        val present = (0 until COUNT) - MISSING
        var page = 0
        // Only a song picked starts at its first line, one stepped to being where it was left.
        var isAtStart = true
        var leftFurtherDown = 0
        repeat(STEPS) { step ->
            val action = random.nextInt(7)
            when (action) {
                0 -> if (page < present.lastIndex) tap(barButton(Res.string.song_details_next_song)).also { page++ }.also { isAtStart = false }
                1 -> if (page > 0) tap(barButton(Res.string.song_details_previous_song)).also { page-- }.also { isAtStart = false }
                2 -> if (random.nextBoolean()) resizeWindow(360.dp, 640.dp) else resizeWindow(1024.dp, 720.dp)
                6 -> {
                    isAtStart = false
                    val prompt = present.getOrNull(page + 1)?.let { prompt(it) }
                    repeat(random.nextInt(1, 5)) {
                        if (prompt == null || onAllNodes(prompt).fetchSemanticsNodes().isEmpty()) onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                        waitForIdle()
                    }
                    if (prompt != null && onAllNodes(prompt).fetchSemanticsNodes().isNotEmpty()) onNode(prompt).performTouchInput { doubleClick() }.also { page++ } else leftFurtherDown = page
                }
                else -> {
                    val picked = if (random.nextBoolean()) leftFurtherDown else random.nextInt(present.size)
                    // The one being read is stayed on where it is.
                    isAtStart = isAtStart || picked != page
                    page = picked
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
            awaitSong(index = present[page], count = COUNT, note = "step $step, action $action", isAtStart = isAtStart)
        }
    }

    private fun runSetlistTest(count: Int, missing: Set<Int> = emptySet(), lines: Int = 1, test: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = ((0 until count) - missing).associate { "songs/${fileNameOf(it)}" to "{title: ${titleOf(it)}}\n{artist: Nobody}\n\n[C]Line of $it\n${(1 until lines).joinToString("") { line -> "\n[C]Line $line of $it\n" }}".encodeToByteArray() } +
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

    private fun AppTestScope.pick(index: Int) {
        tap(place())
        scrollIntoSheet(index)
        tap(row(index))
        waitForIdle()
    }

    /** What the pager bar says at a song's end, of the song at [index] coming next. */
    private fun AppTestScope.prompt(index: Int) = hasText(text(Res.string.song_details_up_next, titleOf(index)), substring = true) and hasClickAction()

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

    /** The song at [index] is on screen, numbered by its place among all [count], with the sheet closed, and at its first line where it [isAtStart]. */
    private fun AppTestScope.awaitSong(index: Int, count: Int, note: String = "", isAtStart: Boolean = true) {
        waitForIdle()
        val destination = viewModel.navigator.backStack.last() as CampfireDestination.SongDetails
        assertEquals(fileNameOf(index), viewModel.navigator.currentSongFileName(destination), note)
        assertNull(viewModel.dialogHost.visibleDialog.value, note)
        assertNull(viewModel.navigator.setlistJump.request, note)
        val shown = onNode(place()).fetchSemanticsNode().config.let { it.getOrNull(SemanticsProperties.Text).orEmpty().map { text -> text.text } + it.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        assertEquals("${index + 1} / $count", shown.last().filter { it.isLetterOrDigit() || it == ' ' || it == '/' }.removePrefix("Friday").trim(), note)
        if (!isAtStart) return
        val line = onNode(hasText("Line of $index", substring = false)).assertIsDisplayed()
        // Displayed says nothing of the opacity the pages are drawn at.
        val pixels = line.captureToImage().toPixelMap()
        val brightness = (0 until pixels.width).flatMap { x -> (0 until pixels.height).map { y -> pixels[x, y].luminance() } }
        assertTrue(brightness.max() - brightness.min() > 0.5f, "The song is faded out. $note")
    }

    private companion object {
        const val COUNT = 20
        const val STEPS = 60
        const val SEED = 7
        const val MAX_STEPS = 40
        const val TIMEOUT_MILLIS = 10_000L
        const val DOUBLE_TAP_MILLIS = 500L
        val MISSING = setOf(0, 3, 4, 11, 19)

        fun titleOf(index: Int) = "Jumped ${index.toString().padStart(3, '0')}"

        fun fileNameOf(index: Int) = "nobody-jumped_${index.toString().padStart(3, '0')}.cho"
    }
}
