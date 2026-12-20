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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere_suggestion
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/** The Visual pane's offer to make a chart from the song's chords, whose button is as long as its sentence. */
@OptIn(ExperimentalTestApi::class)
internal class EditorBackingOfferFitTest {

    @Test
    fun `on a phone the offer of a backing says its sentence in two lines at most in every language`() = APP_LANGUAGES.forEach { language ->
        runAppTest(
            window = TestWindow(width = 390.dp, height = 844.dp),
            appearance = TestAppearance(language = language),
            libraryFiles = mapOf("songs/$FILE.cho" to SONG.encodeToByteArray()),
        ) {
            tap(hasText(TITLE) and hasClickAction())
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
            tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
            val sentence = hasText(string(Res.string.backing_add_everywhere_suggestion))
            waitUntil(timeoutMillis = 10_000L) { onAllNodes(sentence).fetchSemanticsNodes().isNotEmpty() }
            val lines = textLayout(sentence).lineCount
            assertTrue(lines <= 2, "The offer takes $lines lines in $language.")
            assertTrue(textLayout(hasText(string(Res.string.backing_add_everywhere))).isWhole, "The offer's button is cut off in $language.")
        }
    }

    private companion object {
        const val FILE = "campfire_tests-a_song_with_chords"
        const val TITLE = "A Song with Chords"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[G]Paper boats on the [C]river\n{end_of_verse}\n"
    }
}
