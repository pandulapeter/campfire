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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.LoadedPage
import com.pandulapeter.campfire.data.repository.api.PageRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_details
import com.pandulapeter.campfire.presentation.resources.import_status_title
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.import_interrupted
import com.pandulapeter.campfire.presentation.resources.import_preview_title
import com.pandulapeter.campfire.presentation.resources.import_result_songs
import com.pandulapeter.campfire.presentation.resources.import_result_styles
import com.pandulapeter.campfire.presentation.resources.import_review_already_there
import com.pandulapeter.campfire.presentation.resources.import_review_confirm
import com.pandulapeter.campfire.presentation.resources.import_review_skipped
import com.pandulapeter.campfire.presentation.resources.import_review_styles
import com.pandulapeter.campfire.presentation.resources.import_review_title_empty
import com.pandulapeter.campfire.presentation.resources.import_status_skipped
import com.pandulapeter.campfire.presentation.resources.page_link_intro
import com.pandulapeter.campfire.presentation.resources.page_link_title
import com.pandulapeter.campfire.presentation.resources.page_not_read
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_library_summary_with_styles
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.resourceText
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import org.koin.dsl.module
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** A system web view that reaches every page and finds no song text on any, as on a bot check. */
private object UnreadablePages : PageRepository {
    override val canLoadPages = true

    override suspend fun load(address: String) = LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREADABLE)
}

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

            // A quit drops the review on purpose, so the next start does not call the import cut off.
            restart()
            waitForDescription(string(Res.string.songs_new_song))
            onAllNodesWithText(string(Res.string.import_interrupted)).assertCountEquals(0)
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
            // The snackbar's Details lists what arrived, which the report's search narrows.
            onNode(hasText(string(Res.string.import_details)) and hasClickAction()).performClick()
            waitForText(string(Res.string.import_status_title))
            waitForText(FIRST_TITLE)
            onNode(hasSetTextAction()).performTextInput(SECOND_TITLE)
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(FIRST_TITLE).fetchSemanticsNodes().isEmpty() }
            onAllNodes(hasText(SECOND_TITLE) and !hasSetTextAction()).assertCountEquals(1)

            restart()
            waitForText(FIRST_TITLE)
            waitForText(SECOND_TITLE)

            runOnIdle { viewModel.importController.importFiles(listOf(firstSong, secondSong)) }
            waitForText(string(Res.string.import_review_title_empty))
            waitForText(pluralString(Res.plurals.import_review_already_there, 2))
            onAllNodesWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).assertCountEquals(0)
            assertEquals(before + FIRST_NAME + SECOND_NAME, songFileNames())
            pressBack()

            // A backing style arrives as its own kind of file, counted apart from the songs from review to Settings.
            runOnIdle { viewModel.importController.importFiles(listOf(style)) }
            waitForText(pluralString(Res.plurals.import_review_styles, 1))
            onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 1)).performClick()
            waitForLibrary { File(library, "styles/$STYLE_NAME").isFile }
            waitForText(pluralString(Res.plurals.import_result_styles, 1))
            pressBack()
            val setlistCount = File(library, "setlists").list().orEmpty().size
            openSettingsTab(string(Res.string.settings_library))
            waitForText(string(Res.string.settings_library_summary_with_styles, songFileNames().size, setlistCount, 1))
        }

    @Test
    fun `a start after a process ended mid-import says so once`() =
        runAppTest(extraPreferences = mapOf("isImportUnfinished" to JsonPrimitive(true))) {
            waitForText(string(Res.string.import_interrupted))
            waitForLibrary { storedPreferences()["isImportUnfinished"]?.jsonPrimitive?.boolean != true }
            restart()
            waitForDescription(string(Res.string.songs_new_song))
            onAllNodesWithText(string(Res.string.import_interrupted)).assertCountEquals(0)
        }

    @Test
    fun `a damaged archive is listed as a file that cannot be imported, with nothing to import`() = runAppTest(pickedFiles = listOf(damagedArchive)) {
        val before = songFileNames()
        pickFromNewMenu()
        waitForText(string(Res.string.import_review_title_empty))
        waitForText(pluralString(Res.plurals.import_review_skipped, 1))
        waitForText(pluralString(Res.plurals.import_status_skipped, 1))
        onAllNodesWithText(DAMAGED_ARCHIVE).assertCountEquals(1)
        onAllNodesWithContentDescription(pluralString(Res.plurals.import_review_confirm, 1)).assertCountEquals(0)
        assertEquals(before, songFileNames())
    }

    @Test
    fun `a shared page the system cannot read ends the import offering to copy the page in the browser`() =
        runAppTest(extraFakes = listOf(module { single<PageRepository> { UnreadablePages } })) {
            val before = songFileNames()
            // The address arrives as a platform hands over a shared link.
            runOnIdle { viewModel.pastedSongController.newSongFromText(PAGE_ADDRESS) }
            waitForText(string(Res.string.page_not_read))
            onNode(hasText(string(Res.string.page_link_title)) and hasClickAction()).performClick()
            waitForText(string(Res.string.page_link_intro))
            assertEquals(before, songFileNames())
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

    private val style get() = ImportedFile(
        name = STYLE_NAME,
        bytes = "{x_campfire_start_of_style: label=\"Folk strum\" time=\"4/4\"}\n{x_campfire_track: kick: x . . . x . . .}\n{x_campfire_end_of_style}\n"
            .encodeToByteArray(),
    )

    /** An archive's signature followed by what no archive holds, so that its entries cannot be found. */
    private val damagedArchive get() = ImportedFile(name = DAMAGED_ARCHIVE, bytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + ByteArray(64) { 0x7F })

    private val secondSong get() = ImportedFile(name = SECOND_NAME, bytes = resourceText("songs/$SECOND_NAME").encodeToByteArray())
}

private const val FIRST_NAME = "campfire_tests-a_new_song.cho"
private const val SECOND_NAME = "campfire_tests-the_long_road_north.cho"
private const val FIRST_TITLE = "A New Song"
private const val SECOND_TITLE = "The Long Road North"
private const val PAGE_ADDRESS = "https://example.com/songs/a-new-song"
private const val DAMAGED_ARCHIVE = "damaged.zip"
private const val STYLE_NAME = "folk_strum.style"
private const val TIMEOUT_MILLIS = 10_000L
