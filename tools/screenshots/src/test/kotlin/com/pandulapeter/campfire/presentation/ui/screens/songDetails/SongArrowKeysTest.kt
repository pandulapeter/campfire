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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Shift + the arrow keys turn to the song of the setlist lying that way in the pager. The setlist has Home on the Range before
 * House of the Rising Sun, so the song before the one opened lies on the left in a left-to-right layout and on the right
 * in a right-to-left one, and nothing lies past it. Home takes the song read back to its top, and the plain arrows step through it.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongArrowKeysTest {

    @Test
    fun `Shift + Left turns to the previous song in a left-to-right layout`() = runAppTest(setlists = listOf(TWO_SONGS_SETLIST)) {
        openRisingSunFromSetlist()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionLeft) } }
        waitForIdle()
        assertTrue(isTitleOnScreen(PREVIOUS_SONG_TITLE), "Shift + Left did not turn to the song before the one opened.")
        assertTrue(!isTitleOnScreen(RISING_SUN_TITLE), "The song opened is still on screen after Shift + Left.")
    }

    @Test
    fun `Shift + Right turns to the previous song in a right-to-left layout`() = runAppTest(
        setlists = listOf(TWO_SONGS_SETLIST),
        appearance = TestAppearance(language = AppLanguage.HEBREW),
    ) {
        openRisingSunFromSetlist()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionLeft) } }
        waitForIdle()
        assertTrue(isTitleOnScreen(RISING_SUN_TITLE), "Shift + Left turned away from the last song, towards nothing on its left.")
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionRight) } }
        waitForIdle()
        assertTrue(isTitleOnScreen(PREVIOUS_SONG_TITLE), "Shift + Right did not turn to the song before the one opened.")
        assertTrue(!isTitleOnScreen(RISING_SUN_TITLE), "The song opened is still on screen after Shift + Right.")
    }

    @Test
    fun `Home takes a song stepped down through back to its top, and Right and Left step through it too`() = runAppTest(songs = listOf(LONG_SONG_FILE)) {
        tap(hasText(LONG_SONG_TITLE) and hasClickAction())
        waitUntil { isTextShown(FIRST_SECTION) }
        repeat(4) {
            onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            waitForIdle()
        }
        waitUntil { !isTextShown(FIRST_SECTION) }
        onRoot().performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        waitUntil { isTextShown(FIRST_SECTION) }
        // A pedal sending Left and Right steps through the song as Up and Down do, Right towards its end.
        repeat(4) {
            onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle()
        }
        waitUntil { !isTextShown(FIRST_SECTION) }
        repeat(4) {
            onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
            waitForIdle()
        }
        waitUntil { isTextShown(FIRST_SECTION) }
    }

    /** Whether [text] lies within the window from top to bottom. */
    private fun AppTestScope.isTextShown(text: String): Boolean {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().any { node ->
            node.boundsInRoot.top >= window.top && node.boundsInRoot.bottom <= window.bottom && !node.boundsInRoot.isEmpty
        }
    }

    private fun AppTestScope.openRisingSunFromSetlist() {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        // A setlist's row is numbered, which its text starts with.
        tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
    }

    /** Whether a text naming the song with [title] lies within the window, which the pages next to the one shown do not. */
    private fun AppTestScope.isTitleOnScreen(title: String): Boolean {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return onAllNodes(hasText(title, substring = true), useUnmergedTree = true).fetchSemanticsNodes().any { node ->
            node.boundsInRoot.left >= window.left && node.boundsInRoot.right <= window.right && !node.boundsInRoot.isEmpty
        }
    }
}

private const val LONG_SONG_FILE = "campfire_tests-the_long_road_north.cho"
private const val LONG_SONG_TITLE = "The Long Road North"

/** The heading of the long song's first section. */
private const val FIRST_SECTION = "Intro riff"
private const val PREVIOUS_SONG_TITLE = "Home on the Range"
private const val TWO_SONGS_SETLIST = "campfire_tests-two_songs.setlist.json"
