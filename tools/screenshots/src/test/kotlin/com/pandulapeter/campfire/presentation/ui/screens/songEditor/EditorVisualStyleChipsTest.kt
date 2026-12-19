/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bars_style
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Which style each part of the editor's Visual pane plays is named on its head, the one place it is picked: a chip beside its
 * play button, beside the name in a desktop's window and under it on a phone, opening the song's styles for that part;
 * a hidden grid has the play button alone.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualStyleChipsTest {

    @Test
    fun `on a phone each part played over the hidden grid names its own style under its name and the chip opens its styles`() =
        runStyleChipsTest(window = TestWindow.PHONE, platform = ImpersonatedPlatform.ANDROID) { isBeside -> assertTrue(!isBeside, "The chips stood beside the name on a phone.") }

    @Test
    fun `in a desktop’s window each part played over the hidden grid names its own style beside its name and the chip opens its styles`() =
        runStyleChipsTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS) { isBeside -> assertTrue(isBeside, "The chips stood under the name in a desktop's window.") }

    private fun runStyleChipsTest(window: TestWindow, platform: ImpersonatedPlatform, checkPlace: (isBeside: Boolean) -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = window,
        platform = platform,
    ) {
        openVisualPane()
        val chip = hasContentDescription(text(Res.string.song_details_backing_style, PAD)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chip).fetchSemanticsNodes().size == 2 }
        // The verses' play buttons and the hidden grid's, which names no style of its own.
        assertEquals(3, onAllNodes(hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()).fetchSemanticsNodes().size)
        val first = onAllNodes(chip)[0].performScrollTo()
        val name = onAllNodes(hasText(VERSE_1), useUnmergedTree = true).fetchSemanticsNodes().first { it.boundsInRoot.width > 0f }.boundsInRoot
        val chipBounds = first.fetchSemanticsNode().boundsInRoot
        checkPlace(chipBounds.top < name.bottom && chipBounds.left > name.left)
        first.performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.backing_bars_style)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        // Picking the bars' own style clears the first verse's, which the field and then the file lose.
        tap(hasText(string(Res.string.backing_bars_style)) and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chip).fetchSemanticsNodes().size == 1 }
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction())
        waitForLibrary { File(library, SONG_PATH).readText().split("{x_campfire_style: $PAD}").size == 2 }
    }

    private fun AppTestScope.openVisualPane() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire visual style chips test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_style_chips.cho"
        const val PAD = "Arpeggio Pad"
        const val VERSE_1 = "Verse 1"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {x_campfire_start_of_style: label="$PAD"}
            {x_campfire_track: pad: ~}
            {x_campfire_end_of_style}

            {start_of_grid: label="Verse"}
            {x_campfire_hidden}
            | G . . . | C . . . |
            {end_of_grid}

            {start_of_verse: $VERSE_1}
            {x_campfire_over: Verse}
            {x_campfire_style: $PAD}
            [G]Amazing grace, how [C]sweet the sound
            {end_of_verse}

            {start_of_verse: Verse 2}
            {x_campfire_over: Verse}
            {x_campfire_style: $PAD}
            [G]'Twas grace that [C]taught my heart
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
