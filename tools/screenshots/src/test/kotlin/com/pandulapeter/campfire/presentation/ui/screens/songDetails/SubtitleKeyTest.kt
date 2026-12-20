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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key_short
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_key
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The key in song details' subtitle, read on every frame of the navigation into the screen with the clock in the test's
 * hands: it is what the settled screen shows from the first frame, never a key that appears and leaves as the page says
 * what its key chip names, nor one that arrives late.
 */
@OptIn(ExperimentalTestApi::class)
internal class SubtitleKeyTest {

    @Test
    fun `a song whose key chip names its key never shows it in the subtitle as it opens on a phone`() = runAppTest(
        window = TestWindow.PHONE,
    ) {
        // House of the Rising Sun is in Am, which its key chip names.
        assertSubtitleKeyHolds(RISING_SUN_TITLE, key = "Am", isShown = false)
        // Opened again, its page's model is read ahead and its text known.
        pressBack()
        assertSubtitleKeyHolds(RISING_SUN_TITLE, key = "Am", isShown = false)
    }

    @Test
    fun `a song whose key chip names its key never shows it in the subtitle as it opens in the desktop window`() = runAppTest(
        window = TestWindow.DESKTOP,
    ) {
        assertSubtitleKeyHolds(RISING_SUN_TITLE, key = "Am", isShown = false)
    }

    @Test
    fun `a song naming no key never shows the key found in its chords in the subtitle as it opens`() = runAppTest(
        libraryFiles = mapOf(NO_KEY_SONG_PATH to NO_KEY_SONG.encodeToByteArray()),
    ) {
        assertSubtitleKeyHolds(NO_KEY_SONG_TITLE, key = "C", isShown = false)
    }

    @Test
    fun `a song played above a capo shows the key that sounds in the subtitle from its first frame`() = runAppTest(
        libraryFiles = mapOf(CAPO_SONG_PATH to CAPO_SONG.encodeToByteArray()),
    ) {
        // Em shapes above the second fret sound in F#m, which the key chip leaves to the subtitle.
        assertSubtitleKeyHolds(CAPO_SONG_TITLE, key = "F♯m", isShown = true)
    }

    /**
     * Opens [title] from the songs list with the clock stopped, reads whether the subtitle names [key] on every frame of
     * the opening, then lets the screen settle by itself: the settled screen names it where [isShown] says, and every
     * frame before said the same.
     */
    private fun AppTestScope.assertSubtitleKeyHolds(title: String, key: String, isShown: Boolean) {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
        waitForIdle()
        val frames = mutableListOf<Boolean>()
        mainClock.autoAdvance = false
        try {
            onNode(hasText(title) and hasClickAction()).performTouchInput { click() }
            repeat(OPENING_FRAMES) {
                mainClock.advanceTimeByFrame()
                // From the first frame the screen's bar is there: before it the list is all there is to see.
                if (frames.isNotEmpty() || isTitleShown()) frames += isSubtitleKeyShown(key)
            }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForIdle()
        check(frames.isNotEmpty()) { "Song details never opened." }
        val settled = isSubtitleKeyShown(key)
        assertEquals(isShown, settled, "The settled subtitle ${if (isShown) "lacked" else "named"} $key.")
        val wrongFrames = frames.withIndex().filter { it.value != settled }.map { it.index }
        assertEquals(emptyList(), wrongFrames, "The subtitle ${if (settled) "lacked" else "named"} $key on these frames of the opening, unlike the settled screen.")
    }

    /** Whether song details' bar is composed: its title, the one control whose press is said as opening About the song. */
    private fun AppTestScope.isTitleShown() = runWithoutImplicitWait {
        onAllNodes(
            SemanticsMatcher("opens About the song") { it.config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.song_details_song_info) },
        ).fetchSemanticsNodes().isNotEmpty()
    }

    /** Whether the subtitle names [key]: its words ("Key of Am") with the description a screen reader hears ("Key: Am"). */
    private fun AppTestScope.isSubtitleKeyShown(key: String) = runWithoutImplicitWait {
        onAllNodes(
            hasText(text(Res.string.song_details_dock_key_short, key), substring = true) and
                hasContentDescription(text(Res.string.songs_key, key), substring = true),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().isNotEmpty()
    }

    private companion object {
        const val OPENING_FRAMES = 90
        const val NO_KEY_SONG_TITLE = "Chords Without a Key"
        const val NO_KEY_SONG_PATH = "songs/campfire_tests-chords_without_a_key.cho"
        const val NO_KEY_SONG = "{title: $NO_KEY_SONG_TITLE}\n{artist: Campfire Tests}\n\n[C]Words over [G]chords that [Am]name no [F]key\n" +
            "[C]Sung again [F]and they [G]end at [C]home\n"
        const val CAPO_SONG_TITLE = "Shapes Above a Capo"
        const val CAPO_SONG_PATH = "songs/campfire_tests-shapes_above_a_capo.cho"
        const val CAPO_SONG = "{title: $CAPO_SONG_TITLE}\n{artist: Campfire Tests}\n{key: Em}\n{capo: 2}\n\n[Em]Words over [C]shapes a[G]bove a [D]capo\n"
    }
}
