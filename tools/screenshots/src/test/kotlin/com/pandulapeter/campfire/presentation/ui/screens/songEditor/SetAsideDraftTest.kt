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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.crash_report_not_now
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_set_aside_open
import com.pandulapeter.campfire.presentation.resources.song_editor_set_aside_text
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** A start that finds the editor failed on the text it was reopened on opens on the songs, and asks what becomes of it. */
@OptIn(ExperimentalTestApi::class)
internal class SetAsideDraftTest {

    @Test
    fun `the text is opened in the editor when asked`() = runSetAsideTest {
        onNode(hasText("House of the Rising Sun") and hasAnyAncestor(isDialog())).assertExists()
        answer(Res.string.song_editor_set_aside_open)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText(TYPED, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the text is kept by Not now and gone with Delete`() = runSetAsideTest {
        answer(Res.string.crash_report_not_now)
        assertTrue(TYPED in draft().readText())
        restart()
        waitForQuestion()
        answer(Res.string.delete)
        waitForLibrary { !draft().exists() }
    }

    @Test
    fun `the text of a song deleted and brought back is asked about again`() = runSetAsideTest {
        answer(Res.string.crash_report_not_now)
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_delete_song)) and hasClickAction())
        answer(Res.string.delete)
        waitForLibrary { !draft().exists() }
        val undo = hasText(string(Res.string.song_editor_undo)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(undo).fetchSemanticsNodes().isNotEmpty() }
        tap(undo)
        waitForLibrary { draft().exists() && TYPED in draft().readText() }
        kill()
        waitForQuestion()
        answer(Res.string.song_editor_set_aside_open)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText(TYPED, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the question waits until the editor reopened on another song is left`() = runAppTest(
        preferenceFiles = mapOf(
            "editor-draft.json" to """{"fileName":"$HOUSE_OF_THE_RISING_SUN","text":"{title: Other}","setAside":{"fileName":"gone.cho","text":"$TYPED","isSetAside":true}}""",
        ),
    ) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText("Other", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(hasText(string(Res.string.song_editor_set_aside_text))).fetchSemanticsNodes().isEmpty())
        pressBack()
        answer(Res.string.song_editor_discard)
        waitForQuestion()
    }

    private fun runSetAsideTest(test: suspend AppTestScope.() -> Unit) = runAppTest(
        preferenceFiles = mapOf("editor-draft.json" to """{"fileName":"$HOUSE_OF_THE_RISING_SUN","text":"{title: $TYPED}","isSetAside":true}"""),
    ) {
        waitForQuestion()
        assertTrue(onAllNodes(hasSetTextAction() and hasText(TYPED, substring = true)).fetchSemanticsNodes().isEmpty())
        test()
    }

    private fun AppTestScope.waitForQuestion() = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodes(hasText(string(Res.string.song_editor_set_aside_text))).fetchSemanticsNodes().isNotEmpty()
    }

    private fun AppTestScope.answer(label: StringResource) = tap(hasText(string(label)) and hasClickAction() and hasAnyAncestor(isDialog()))

    private fun AppTestScope.draft() = File(dataDirectory, "preferences/editor-draft.json")

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TYPED = "Typed before the app ended"
    }
}
