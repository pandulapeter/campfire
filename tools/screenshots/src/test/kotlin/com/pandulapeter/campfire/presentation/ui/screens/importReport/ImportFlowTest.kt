/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.import_preview_title
import com.pandulapeter.campfire.presentation.resources.import_result_songs
import com.pandulapeter.campfire.presentation.resources.import_review_already_there
import com.pandulapeter.campfire.presentation.resources.import_review_confirm
import com.pandulapeter.campfire.presentation.resources.import_review_title_empty
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.resourceText
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class ImportFlowTest {

    @Test
    fun `a file imported with another arriving during its preview writes nothing until Import, and both are then kept across starts`() =
        runAppTest(pickedFiles = listOf(firstSong)) {
            val before = songFileNames()
            pickFromNewMenu()
            waitForText(string(Res.string.import_preview_title))
            assertEquals(before, songFileNames())
            // The second file arrives as a platform hands one over, since the preview covers the New menu.
            runOnIdle { viewModel.importController.importFiles(listOf(secondSong)) }
            waitForDescription(pluralString(Res.plurals.import_review_confirm, 2))

            restart()
            waitForDescription(string(Res.string.songs_new_song))
            onAllNodesWithText(string(Res.string.import_preview_title)).assertCountEquals(0)
            onAllNodesWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).assertCountEquals(0)
            assertEquals(before, songFileNames())

            pickFromNewMenu()
            waitForText(string(Res.string.import_preview_title))
            runOnIdle { viewModel.importController.importFiles(listOf(secondSong)) }
            waitForDescription(pluralString(Res.plurals.import_review_confirm, 2))
            onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
            waitForLibrary { songFileNames() == before + FIRST_NAME + SECOND_NAME }
            waitForText(pluralString(Res.plurals.import_result_songs, 2))

            restart()
            waitForText(FIRST_TITLE)
            waitForText(SECOND_TITLE)

            runOnIdle { viewModel.importController.importFiles(listOf(firstSong, secondSong)) }
            waitForText(string(Res.string.import_review_title_empty))
            waitForText(pluralString(Res.plurals.import_review_already_there, 2))
            onAllNodesWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).assertCountEquals(0)
            assertEquals(before + FIRST_NAME + SECOND_NAME, songFileNames())
            pressBack()
        }

    private fun AppTestScope.pickFromNewMenu() {
        onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
        // In the menu's popup: the demo library is two songs, so the list under it ends in a hint with the same button.
        onNode(hasText(string(Res.string.import_files)) and hasAnyAncestor(isPopup())).performClick()
    }

    private fun AppTestScope.waitForText(text: String) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.waitForDescription(description: String) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }

    private val firstSong get() = ImportedFile(name = FIRST_NAME, bytes = resourceText("songs/$FIRST_NAME").encodeToByteArray())

    private val secondSong get() = ImportedFile(name = SECOND_NAME, bytes = resourceText("songs/$SECOND_NAME").encodeToByteArray())
}

private const val FIRST_NAME = "campfire_tests-a_new_song.cho"
private const val SECOND_NAME = "campfire_tests-the_long_road_north.cho"
private const val FIRST_TITLE = "A New Song"
private const val SECOND_TITLE = "The Long Road North"
private const val TIMEOUT_MILLIS = 10_000L
