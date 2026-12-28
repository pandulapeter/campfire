/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.song_details_draw
import com.pandulapeter.campfire.presentation.resources.song_details_fullscreen
import com.pandulapeter.campfire.presentation.resources.song_details_fullscreen_leave
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_song_position
import com.pandulapeter.campfire.presentation.resources.song_details_up_next
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.ui.handleKeyEvent
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The song's fullscreen mode: what it hides, what its strip says instead, and every way in and out of it. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
internal class SongFullscreenTest {

    @Test
    fun `the app bar makes the song fullscreen and Escape first leaves the mode and then the song`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        tap(hasContentDescription(string(Res.string.song_details_fullscreen)))
        assertFullscreen()
        assertTrue(count(hasText(RISING_SUN_TITLE, substring = true)) > 0, "The strip does not name the song.")
        assertTrue(count(hasContentDescription(string(Res.string.song_details_next_page))) > 0, "The step buttons are gone.")
        pressEscape()
        assertNotFullscreen()
        pressEscape()
        assertEquals(CampfireDestination.Songs, top())
    }

    @Test
    fun `the system's back gesture and the strip's button leave the mode and not the song`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        pressF()
        assertFullscreen()
        swipeBack()
        assertNotFullscreen()
        pressF()
        tap(hasContentDescription(string(Res.string.song_details_fullscreen_leave)))
        assertNotFullscreen()
    }

    @Test
    fun `a setlist played fullscreen has no pager bar and names its next song in the strip`() = runAppTest(window = TestWindow.DESKTOP, setlists = listOf(TWO_SONGS_SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        tap(hasText(FIRST_SONG_TITLE, substring = true) and hasClickAction())
        tap(hasContentDescription(string(Res.string.song_details_fullscreen)))
        assertFullscreen()
        assertEquals(0, count(hasContentDescription(string(Res.string.song_details_next_song))), "The pager bar is still there.")
        assertStripSays(string(Res.string.song_details_song_position, 1, 2))
        val upNext = hasText(text(Res.string.song_details_up_next, RISING_SUN_TITLE)) and hasClickAction()
        repeat(MAX_STEPS) {
            if (count(upNext) == 0) {
                onRoot().performKeyInput { pressKey(Key.DirectionDown) }
                waitForIdle()
            }
        }
        tap(upNext)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(upNext) == 0 }
        assertFullscreen()
        assertStripSays(string(Res.string.song_details_song_position, 2, 2))
        assertStripSays(RISING_SUN_TITLE)
    }

    @Test
    fun `a song drawn on is not made fullscreen`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_draw)) and hasClickAction())
        pressF()
        assertEquals(0, count(hasContentDescription(string(Res.string.song_details_fullscreen_leave))))
        pressEscape()
        pressF()
        assertFullscreen()
    }

    private fun AppTestScope.assertFullscreen() {
        assertEquals(1, count(hasContentDescription(string(Res.string.song_details_fullscreen_leave))), "The strip is not there.")
        assertEquals(0, count(hasContentDescription(string(Res.string.back))), "The app bar is still there.")
        assertEquals(0, count(opensTempoSheet()), "The dock is still there.")
    }

    private fun AppTestScope.assertNotFullscreen() {
        assertIs<CampfireDestination.SongDetails>(top())
        assertEquals(0, count(hasContentDescription(string(Res.string.song_details_fullscreen_leave))), "The strip is still there.")
        assertEquals(1, count(hasContentDescription(string(Res.string.back))), "The app bar is not back.")
        assertEquals(1, count(opensTempoSheet()), "The dock is not back.")
    }

    /** The strip's text is one line with the parts isolated, so each is looked for on its own. */
    private fun AppTestScope.assertStripSays(part: String) = assertTrue(count(hasText(part, substring = true)) > 0, "The strip does not say \"$part\".")

    private fun AppTestScope.count(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun AppTestScope.top() = runOnIdle { viewModel.navigator.backStack.last() }

    private fun AppTestScope.pressF() {
        onRoot().performKeyInput { pressKey(Key.F) }
        waitForIdle()
    }

    /** Escape as the desktop's window hears it. */
    private fun AppTestScope.pressEscape() {
        runOnIdle { viewModel.handleKeyEvent(KeyEvent(key = Key.Escape, type = KeyEventType.KeyDown), onExit = {}) }
        waitForIdle()
    }
}

private const val FIRST_SONG_TITLE = "Home on the Range"
private const val TWO_SONGS_SETLIST = "campfire_tests-two_songs.setlist.json"
private const val MAX_STEPS = 20
private const val TIMEOUT_MILLIS = 5_000L
