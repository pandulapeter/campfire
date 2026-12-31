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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.LoadedPage
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.data.repository.api.PageRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_details
import com.pandulapeter.campfire.presentation.resources.import_status_title
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.import_interrupted
import com.pandulapeter.campfire.presentation.resources.import_preview_title
import com.pandulapeter.campfire.presentation.resources.import_report_edit
import com.pandulapeter.campfire.presentation.resources.import_report_left_out
import com.pandulapeter.campfire.presentation.resources.import_result_songs
import com.pandulapeter.campfire.presentation.resources.import_result_styles
import com.pandulapeter.campfire.presentation.resources.import_review_already_there
import com.pandulapeter.campfire.presentation.resources.import_review_confirm
import com.pandulapeter.campfire.presentation.resources.import_review_skipped
import com.pandulapeter.campfire.presentation.resources.import_review_styles
import com.pandulapeter.campfire.presentation.resources.import_review_summary_counts_with_styles
import com.pandulapeter.campfire.presentation.resources.import_review_title_empty
import com.pandulapeter.campfire.presentation.resources.import_status_not_read
import com.pandulapeter.campfire.presentation.resources.import_status_unopened
import com.pandulapeter.campfire.presentation.resources.import_unopened_archives
import com.pandulapeter.campfire.presentation.resources.page_link_intro
import com.pandulapeter.campfire.presentation.resources.page_link_title
import com.pandulapeter.campfire.presentation.resources.page_not_read
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.settings_library_summary_with_styles
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_unsaved_changes
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.resources.whats_new_card_button
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.SharedTextPayload
import com.pandulapeter.campfire.presentation.ui.platform.readAsImportedFiles
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.resourceText
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.koin.dsl.module
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A system web view that reaches every page and finds no song text on any, as on a bot check. */
private object UnreadablePages : PageRepository {
    override val canLoadPages = true

    override suspend fun load(address: String) = LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREADABLE)
}

/** Campfire's website, answering every shared link with [archive] and reaching nothing else. */
private class WebsiteDownloads(private val archive: ImportedFile) : ImportDownloadRepository {
    override suspend fun download(url: String, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) = ImportDownload.Unreachable

    override suspend fun checkSharedCopy(link: SharedLink.CloudCopy, endSize: Int): SharedCopyCheck = SharedCopyCheck.Unreachable

    override suspend fun downloadSharedLink(link: SharedLink.Readable, maxSizeBytes: Long, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) =
        ImportDownload.File(name = archive.name, bytes = archive.bytes)

    override suspend fun downloadPicture(url: String, maxSizeBytes: Long) = ImportDownload.Unreachable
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
            waitForText(string(Res.string.import_review_summary_counts_with_styles, 0, 0, 1))
            onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 1)).performClick()
            waitForLibrary { File(library, "styles/$STYLE_NAME").isFile }
            waitForText(pluralString(Res.plurals.import_result_styles, 1))
            pressBack()
            val setlistCount = File(library, "setlists").list().orEmpty().size
            openSettingsCategory(string(Res.string.settings_library))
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
    fun `a damaged archive is listed as an archive that could not be opened, before and after a song arriving with it is imported`() =
        runAppTest(pickedFiles = listOf(damagedArchive)) {
            val before = songFileNames()
            pickFromNewMenu()
            waitForText(string(Res.string.import_review_title_empty))
            waitForText(pluralString(Res.plurals.import_unopened_archives, 1))
            waitForText(pluralString(Res.plurals.import_status_unopened, 1))
            onAllNodesWithText(pluralString(Res.plurals.import_review_skipped, 1)).assertCountEquals(0)
            onAllNodesWithText(DAMAGED_ARCHIVE).assertCountEquals(1)
            onAllNodesWithContentDescription(pluralString(Res.plurals.import_review_confirm, 1)).assertCountEquals(0)
            assertEquals(before, songFileNames())

            // A song arriving into the same review keeps the archive listed, through Import, in the finished report too.
            runOnIdle { viewModel.importController.importFiles(listOf(firstSong)) }
            waitForDescription(pluralString(Res.plurals.import_review_confirm, 1))
            onAllNodesWithText(DAMAGED_ARCHIVE).assertCountEquals(1)
            onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 1)).performClick()
            waitForLibrary { songFileNames() == before + FIRST_NAME }
            // What was left out keeps the report up, finished, rather than ending in a snackbar.
            waitForText(string(Res.string.import_report_left_out))
            onAllNodesWithText(pluralString(Res.plurals.import_status_unopened, 1)).assertCountEquals(1)
            waitForText(DAMAGED_ARCHIVE)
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

    @Test
    fun `an imported setlist is shown open on the setlists screen, an archived one too, and again with nothing to review once it is there`() =
        runAppTest(pickedFiles = listOf(setlistArchive())) {
            pickFromNewMenu()
            waitForDescription(pluralString(Res.plurals.import_review_confirm, 2))
            onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
            waitForText(SETLIST_TITLE)
            waitForText(FIRST_TITLE)
            runOnIdle { assertEquals(listOf(CampfireDestination.Songs, CampfireDestination.Setlists), viewModel.navigator.backStack.toList()) }

            pressBack()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(SETLIST_TITLE).fetchSemanticsNodes().isEmpty() }
            val setlistFiles = File(dataDirectory, "library/setlists").list().orEmpty().toSet()
            pickFromNewMenu()
            waitForText(SETLIST_TITLE)
            waitForText(FIRST_TITLE)
            onAllNodesWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).assertCountEquals(0)
            assertEquals(setlistFiles, File(dataDirectory, "library/setlists").list().orEmpty().toSet())
        }

    @Test
    fun `the setlist What's new offers is imported without a review and shown open`() = runAppTest(
        extraPreferences = mapOf("seenWhatsNewVersions" to JsonArray(emptyList())),
        extraFakes = listOf(module { single<ImportDownloadRepository> { WebsiteDownloads(setlistArchive()) } }),
    ) {
        // A release without a card to offer leaves its button's text empty, and then there is nothing to press.
        val button = string(Res.string.whats_new_card_button)
        assumeTrue(button.isNotBlank())
        waitForText(button)
        onNode(hasText(button) and hasClickAction()).performClick()
        waitForText(SETLIST_TITLE)
        waitForText(FIRST_TITLE)
        assertTrue(File(dataDirectory, "library/songs/$FIRST_NAME").isFile)
        assertEquals(1, File(dataDirectory, "library/setlists").listFiles().orEmpty().size)
    }

    @Test
    fun `a result listing what was left out is left to the setlist imported`() = runAppTest {
        runOnIdle { viewModel.importController.importFiles(listOf(setlistArchive(isArchived = false, extraFile = "notes.xyz"))) }
        waitForDescription(pluralString(Res.plurals.import_review_confirm, 2))
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
        waitForText(string(Res.string.import_report_left_out))
        runOnIdle { assertEquals(CampfireDestination.ImportReport, viewModel.navigator.backStack.last()) }
        pressBack()
        waitForText(SETLIST_TITLE)
        waitForText(FIRST_TITLE)
        runOnIdle { assertEquals(listOf(CampfireDestination.Songs, CampfireDestination.Setlists), viewModel.navigator.backStack.toList()) }
    }

    @Test
    fun `one text shared to Campfire opens the editor on it unsaved, and two are reviewed and imported as songs`() = runAppTest {
        val before = songFileNames()
        // As a phone's share sheet hands texts over.
        runOnIdle { viewModel.pastedSongController.importSharedText(SharedTextPayload(listOf(sharedSong("Silver Lake")), subject = null)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasSetTextAction() and hasText("{title: Silver Lake}", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(before, songFileNames())
        pressBack()
        waitForText(string(Res.string.song_editor_unsaved_changes))
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithText(string(Res.string.song_editor_unsaved_changes)).fetchSemanticsNodes().isEmpty() }
        assertEquals(before, songFileNames())

        runOnIdle {
            viewModel.pastedSongController.importSharedText(SharedTextPayload(listOf(sharedSong("Amber Hill"), sharedSong("Cedar Ford")), subject = null))
        }
        waitForDescription(pluralString(Res.plurals.import_review_confirm, 2))
        assertEquals(before, songFileNames())
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 2)).performClick()
        waitForLibrary { songFileNames().size == before.size + 2 }
        val written = (songFileNames() - before).map { File(songsFolder, it).readText() }
        assertTrue(listOf("Amber Hill", "Cedar Ford").all { title -> written.any { "{title: $title}" in it } }, "$written")
    }

    @Test
    fun `a file asked to be opened that is gone is reported as not read, beside the songs imported with it, a converted one editable from the report`() = runAppTest {
        val before = songFileNames()
        val folder = File(dataDirectory, "opened").apply { mkdirs() }
        listOf(firstSong, secondSong).forEach { File(folder, it.name).writeBytes(it.bytes) }
        File(folder, PLAIN_TEXT_NAME).writeText(PLAIN_TEXT_SONG)
        // As the desktop app reads the paths it was started with or a drop names, one of them moved away in the meantime.
        val files = listOf(FIRST_NAME, SECOND_NAME, PLAIN_TEXT_NAME, "moved_away.cho").map { File(folder, it).absolutePath }.readAsImportedFiles(receiver = null)
        runOnIdle { viewModel.importController.importFiles(files) }
        waitForDescription(pluralString(Res.plurals.import_review_confirm, 3))
        waitForText(pluralString(Res.plurals.import_status_not_read, 1))
        onNodeWithContentDescription(pluralString(Res.plurals.import_review_confirm, 3)).performClick()
        waitForLibrary { songFileNames().size == before.size + 3 && (before + FIRST_NAME + SECOND_NAME).all { it in songFileNames() } }
        waitForText(string(Res.string.import_report_left_out))
        waitForText(pluralString(Res.plurals.import_status_not_read, 1))
        // Only the song converted from plain text offers its Edit, which opens it in the editor.
        val edit = string(Res.string.import_report_edit)
        val editButtons = (hasText(edit) or hasContentDescription(edit)) and hasClickAction()
        onAllNodes(editButtons).assertCountEquals(1)
        onNode(editButtons).performScrollTo().performClick()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasText("{title: Copper Creek}", substring = true)).fetchSemanticsNodes().isNotEmpty() }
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

    /** A real archive of songs cut off after 5 KB of its 20, as a broken download leaves one. */
    private val damagedArchive: ImportedFile
        get() {
            val archive = ByteArrayOutputStream()
            ZipOutputStream(archive).use { zip ->
                listOf(firstSong, secondSong).forEach { song ->
                    zip.putNextEntry(ZipEntry(song.name))
                    zip.write(song.bytes)
                }
                // Random letters, which no compression shrinks much, so that most of the archive is past the cut.
                zip.putNextEntry(ZipEntry("noise.cho"))
                val random = Random(1)
                zip.write(ByteArray(20_000) { ('a' + random.nextInt(26)).code.toByte() })
            }
            return ImportedFile(name = DAMAGED_ARCHIVE, bytes = archive.toByteArray().copyOf(5 * 1024))
        }

    /** A setlist of [firstSong] zipped with it, and with [extraFile], which no import reads. */
    private fun setlistArchive(isArchived: Boolean = true, extraFile: String? = null): ImportedFile {
        val archive = ByteArrayOutputStream()
        ZipOutputStream(archive).use { zip ->
            zip.putNextEntry(ZipEntry("zenith_night.setlist.json"))
            zip.write("""{"title": "$SETLIST_TITLE", "date": "2026-05-01", "isArchived": $isArchived, "songs": [{"file": "$FIRST_NAME"}]}""".encodeToByteArray())
            zip.putNextEntry(ZipEntry(FIRST_NAME))
            zip.write(firstSong.bytes)
            extraFile?.let {
                zip.putNextEntry(ZipEntry(it))
                zip.write(byteArrayOf(0, 1, 2))
            }
        }
        return ImportedFile(name = "zenith_night.zip", bytes = archive.toByteArray())
    }

    /** A chord sheet as a page or a note holds one, chords over the words. */
    private fun sharedSong(title: String) = "$title\n\nG          C\nDown by the $title\nD             G\nWe sang until the dawn\n"

    private val secondSong get() = ImportedFile(name = SECOND_NAME, bytes = resourceText("songs/$SECOND_NAME").encodeToByteArray())
}

private const val FIRST_NAME = "campfire_tests-a_new_song.cho"
private const val SECOND_NAME = "campfire_tests-the_long_road_north.cho"
private const val SETLIST_TITLE = "Zenith Night"
private const val FIRST_TITLE = "A New Song"
private const val SECOND_TITLE = "The Long Road North"
private const val PAGE_ADDRESS = "https://example.com/songs/a-new-song"
private const val DAMAGED_ARCHIVE = "damaged.zip"
private const val STYLE_NAME = "folk_strum.style"
private const val TIMEOUT_MILLIS = 10_000L

/** A chord sheet in plain text, which the import converts into ChordPro. */
private const val PLAIN_TEXT_NAME = "copper_creek.txt"
private const val PLAIN_TEXT_LYRICS = "Down by the copper creek we sang"
private const val PLAIN_TEXT_SONG = "Copper Creek\n\nVerse 1\nG        C        G\n$PLAIN_TEXT_LYRICS\nD               G\nAll the night until the morning rang\n"
