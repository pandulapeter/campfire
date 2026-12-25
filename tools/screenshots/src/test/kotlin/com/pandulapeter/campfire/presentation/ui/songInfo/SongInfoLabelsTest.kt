/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/** What the About the song sheet says of a song that has no details yet and names an attachment its library lacks. */
@OptIn(ExperimentalTestApi::class)
internal class SongInfoLabelsTest {

    @Test
    fun `a missing attachment is named whole beside or above the words saying so in every language`() = APP_LANGUAGES.forEach { language ->
        runAppTest(libraryFiles = LIBRARY, appearance = TestAppearance(language = language)) {
            openSongInfo()
            assertTrue(textLayout(hasText(ATTACHMENT_NAME)).isWhole, "${language.id}: the missing file's name is cut short.")
        }
    }

    private fun AppTestScope.openSongInfo() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        onNode(hasClickLabel(string(Res.string.song_details_song_info))).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }
}

private const val TITLE = "A Bare Song"
private const val ATTACHMENT_NAME = "Rehearsal"
private val LIBRARY = mapOf(
    "songs/campfire_tests-a_bare_song.cho" to
        "{title: $TITLE}\n{artist: Campfire Tests}\n{meta: attachment missing.pdf $ATTACHMENT_NAME}\n[G]A line to [D]sing\n".encodeToByteArray(),
)
