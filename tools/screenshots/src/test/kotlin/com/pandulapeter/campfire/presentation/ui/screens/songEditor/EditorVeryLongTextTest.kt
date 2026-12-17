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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * A text larger than the bounds Compose can hand a child as a fixed size (a width over 8,191 pixels leaves 65,535 of
 * height) is edited like any other, since nothing over the field is laid out as large as the text.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVeryLongTextTest {

    @Test
    fun `a song of thousands of lines holding a very wide one opens on the Text pane`() = runAppTest(
        window = TestWindow.DESKTOP,
        libraryFiles = mapOf("songs/campfire_tests-a_very_long_song.cho" to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = 20_000) { onAllNodes(hasSetTextAction() and hasText(TITLE, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNode(hasSetTextAction() and hasText(TITLE, substring = true)).assertExists()
    }

    private companion object {
        const val TITLE = "A Very Long Song"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n" + "la ".repeat(600) + "\n" + "There is a house\n".repeat(4_000)
    }
}
