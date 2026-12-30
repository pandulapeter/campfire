/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_draw
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_set_aside_text
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.ui.navigation.AppLinks
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.openAppLink
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What becomes of strokes nobody saved when the app is gone at once. */
@OptIn(ExperimentalTestApi::class)
internal class DrawingKilledTest {

    @Test
    fun `strokes nobody saved are in the song after the app is killed, which they were not before`() = runAppTest(libraryFiles = LIBRARY) {
        drawOnSong()
        // Long after the first, which is on the device by now: every stroke is kept, not only what is drawn at once.
        drawLine(fromTop = 4f)
        waitForLibrary { draft().readText().split(MARK).size == 3 }
        assertEquals(SONG, songFile().readText())
        kill()
        waitForLibrary { songFile().readText().split(MARK).size == 3 && !draft().exists() }
        assertEquals(SONG.trim(), songFile().readLines().filterNot { MARK in it }.joinToString("\n").trim())
    }

    @Test
    fun `strokes given up do not come back after the app is killed`() = runAppTest(libraryFiles = LIBRARY) {
        drawOnSong()
        pressBack()
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction())
        waitForLibrary { !draft().exists() }
        kill()
        openSong()
        assertEquals(SONG, songFile().readText())
        assertFalse(draft().exists())
    }

    @Test
    fun `strokes on a song that changed since are asked about and open nothing`() = runAppTest(
        libraryFiles = LIBRARY,
        preferenceFiles = mapOf("editor-draft.json" to """{"fileName":"$HOUSE_OF_THE_RISING_SUN","text":"{title: Drawn}","startingTextHash":"0","isSetAside":true,"isDrawing":true}"""),
    ) {
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(string(Res.string.song_editor_set_aside_text))).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasSetTextAction() and hasText("Drawn", substring = true)).fetchSemanticsNodes().isEmpty())
        assertEquals(SONG, songFile().readText())
        assertTrue(draft().exists())
    }

    @Test
    fun `strokes saved before a link left the song do not come back once they are taken out of it`() = runAppTest(libraryFiles = LIBRARY) {
        drawOnSong()
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { MARK in songFile().readText() && !draft().exists() }
        openLink()
        openSong()
        runBlocking { viewModel.songTextStore.editSongText(HOUSE_OF_THE_RISING_SUN) { SONG } }
        waitForIdle()
        restart()
        openSong()
        assertEquals(SONG, songFile().readText())
        assertFalse(draft().exists())
    }

    @Test
    fun `strokes on a song gone as a link leaves it are not put into the one that comes by its name`() = runAppTest(libraryFiles = LIBRARY) {
        drawOnSong()
        songFile().delete()
        openLink()
        waitForLibrary { !draft().exists() }
        val other = SONG.replace("New Orleans", "another town")
        songFile().writeText(other)
        openSong()
        restart()
        openSong()
        assertEquals(other, songFile().readText())
        assertFalse(draft().exists())
    }

    /** Leaves the song for the songs screen as a launcher shortcut does, until its text is let go of. */
    private fun AppTestScope.openLink() {
        runOnIdle { viewModel.openAppLink(link = AppLinks.of("songs"), clipboard = { error("No link here pastes.") }, renamedSetlists = { emptyMap() }) }
        waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.navigator.backStack.lastOrNull() == CampfireDestination.Songs && viewModel.songTextStore.songTexts.value.isEmpty() }
        waitForIdle()
    }

    /** Draws a line under the song's first words, and waits until the device has it. */
    private fun AppTestScope.drawOnSong() {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_draw)) and hasAnyAncestor(isPopup()))
        waitForIdle()
        drawLine(fromTop = 20f)
        waitForLibrary { draft().exists() && MARK in draft().readText() }
    }

    /** Draws a line over the song's first words, [fromTop] below the top of theirs. */
    private fun AppTestScope.drawLine(fromTop: Float) {
        val line = onAllNodes(hasContentDescription("There", substring = true)).fetchSemanticsNodes().first().boundsInRoot
        val y = line.top + fromTop
        onRoot().performTouchInput { swipe(start = Offset(line.left + 10f, y), end = Offset(line.left + 110f, y), durationMillis = 200) }
        waitForIdle()
    }

    private fun AppTestScope.songFile() = File(songsFolder, HOUSE_OF_THE_RISING_SUN)

    private fun AppTestScope.draft() = File(dataDirectory, "preferences/editor-draft.json")

    private companion object {
        const val SONG = "{title: House of the Rising Sun}\n{artist: Traditional American}\n\n{start_of_verse}\n[Am]There is a [C]house\nIn New Orleans\n{end_of_verse}\n"
        val LIBRARY = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())
        const val MARK = "{x_campfire_mark:"
        const val WAIT_MILLIS = 10_000L
    }
}
