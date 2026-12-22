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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_add
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_missing
import com.pandulapeter.campfire.presentation.resources.song_details_duration
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.opensPlayingSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/** The links and attachments beside song details' title, and the title's own press beside them. */
@OptIn(ExperimentalTestApi::class)
internal class AppBarLinksTest {

    @Test
    fun `a wide bar holds the links and attachments between the title and the key chip`() = runAppTest(window = WIDE, libraryFiles = LIBRARY) {
        openLinkedSong()
        val title = bounds(hasText(TITLE, substring = true) and hasClickAction())
        val link = bounds(hasText("Video lesson") and hasClickAction())
        val attachment = bounds(hasContentDescription(string(Res.string.song_details_attachment_missing)) and hasClickAction())
        val keyChip = bounds(opensPlayingSheet())
        assertTrue(title.right <= link.left && link.right <= attachment.left && attachment.right <= keyChip.left, "$title, $link, $attachment, $keyChip")
    }

    @Test
    fun `an attachment this device holds can be opened from beside the title`() = runAppTest(window = WIDE, libraryFiles = LIBRARY) {
        openLinkedSong()
        waitUntil { onAllNodes(hasText("Rehearsal") and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText("Rehearsal") and hasContentDescription(string(Res.string.song_details_attachment_missing))).assertDoesNotExist()
    }

    @Test
    fun `the empty part of the bar beside the links still opens About the song`() = runAppTest(window = WIDE, libraryFiles = LIBRARY) {
        openLinkedSong()
        tap(hasText(TITLE, substring = true) and hasClickAction())
        onNode(hasText(string(Res.string.song_details_duration), substring = true)).assertExists()
    }

    @Test
    fun `a missing attachment beside the title offers to add its file`() = runAppTest(window = WIDE, libraryFiles = LIBRARY) {
        openLinkedSong()
        tap(hasContentDescription(string(Res.string.song_details_attachment_missing)) and hasClickAction())
        onNode(hasText(string(Res.string.song_details_attachment_add))).assertExists()
    }

    @Test
    fun `the links leave the bar with their switch`() = runAppTest(window = WIDE, libraryFiles = LIBRARY) {
        openLinkedSong()
        runOnIdle { viewModel.preferencesController.setTitleLinksShown(false) }
        waitUntil { onAllNodes(hasText("Video lesson")).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `an upright phone keeps the links out of its bar`() = runAppTest(libraryFiles = LIBRARY) {
        openLinkedSong()
        onNode(hasText("Video lesson")).assertDoesNotExist()
    }

    private suspend fun AppTestScope.openLinkedSong() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
    }

    private fun AppTestScope.bounds(matcher: SemanticsMatcher) = onNode(matcher).fetchSemanticsNode().boundsInRoot
}

private const val TITLE = "A Linked Song"

/** Named as the library names its files, by their content: any other name in the folder is no attachment. */
private const val HELD_FILE = "fedcba9876543210.mp3"
private val WIDE = TestWindow(width = 1000.dp, height = 700.dp)
private val LIBRARY = mapOf(
    "songs/campfire_tests-a_linked_song.cho" to (
        "{title: $TITLE}\n{artist: Campfire Tests}\n{key: G}\n{duration: 3:20}\n{meta: link https://example.com/lesson Video lesson}\n" +
            "{meta: attachment missing.pdf Chart}\n{meta: attachment $HELD_FILE Rehearsal}\n[G]A line to [D]sing\n"
        ).encodeToByteArray(),
    "files/$HELD_FILE" to ByteArray(2_000),
)
