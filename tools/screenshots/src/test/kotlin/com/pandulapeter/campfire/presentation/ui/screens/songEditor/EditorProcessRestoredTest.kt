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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** An editor a process ended by the system is brought back on, without the state its screen would have saved of the field. */
@OptIn(ExperimentalTestApi::class)
internal class EditorProcessRestoredTest {

    @Test
    fun `the editor comes back with what was typed and leaves the stored draft as it was`() = runAppTest {
        typeAndStore()
        kill(isReturnedTo = true, areScreensSaved = false)
        waitForField(TYPED)
        // The next start finds what the editor left stored.
        restart()
        waitForField(TYPED)
    }

    @Test
    fun `the editor of a song whose file is gone comes back with what was typed`() = runAppTest {
        typeAndStore()
        val data = copyData()
        assertTrue(File(data, "library/songs/$HOUSE_OF_THE_RISING_SUN").delete())
        kill(data, isReturnedTo = true, areScreensSaved = false)
        waitForField(TYPED)
        // The next start finds what the editor left stored.
        restart()
        waitForField(TYPED)
    }

    @Test
    fun `an editor opened after the restored one is left has the text of the file`() = runAppTest {
        typeAndStore()
        kill(isReturnedTo = true, areScreensSaved = false)
        waitForField(TYPED)
        pressBack()
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction())
        waitForLibrary { !draft().exists() }
        pressBack()
        openEditor()
        waitForField("House of the Rising Sun")
        assertTrue(onAllNodes(hasSetTextAction() and hasText(TYPED, substring = true)).fetchSemanticsNodes().isEmpty())
    }

    private fun AppTestScope.typeAndStore() {
        openEditor()
        onNode(hasSetTextAction()).performTextInput(TYPED)
        waitForLibrary { draft().exists() && TYPED in draft().readText() }
    }

    private fun AppTestScope.waitForField(text: String) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.draft() = File(dataDirectory, "preferences/editor-draft.json")

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TYPED = "Typed before the process ended"
    }
}
