/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.app_link_closes_form
import com.pandulapeter.campfire.presentation.resources.app_link_drops_import
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.import_exit_keep
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.section_header_expanded
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_unsaved_changes
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.AppLinks
import com.pandulapeter.campfire.presentation.ui.navigation.BrowserRoutes
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive

/**
 * What a link from outside the app (a home screen widget's, a launcher shortcut's) does to an app already in use: it takes
 * it to the place it names from wherever it is, and asks first only where that would lose something.
 */
@OptIn(ExperimentalTestApi::class)
internal class AppLinkFlowTest {

    @Test
    fun `a setlist's link leaves a song of another setlist and opens it on the setlists screen`() = runAppTest(setlists = SETLISTS) {
        open(songLink(DATED_SETLIST, HOUSE_OF_THE_RISING_SUN))
        awaitSong(HOUSE_OF_THE_RISING_SUN)
        open(setlistLink(TWO_SONGS))
        awaitRevealed()
    }

    @Test
    fun `a song's link opens the setlist paged to it over any other song`() = runAppTest(setlists = SETLISTS) {
        openSong()
        open(songLink(TWO_SONGS, HOUSE_OF_THE_RISING_SUN))
        awaitTop { it is CampfireDestination.SongDetails && it.setlistFileName == TWO_SONGS }
        awaitSong(HOUSE_OF_THE_RISING_SUN)
        val details = viewModel.navigator.backStack.last() as CampfireDestination.SongDetails
        assertEquals(listOf(HOME_ON_THE_RANGE, HOUSE_OF_THE_RISING_SUN), details.songFileNames)
        open(songLink(TWO_SONGS, HOME_ON_THE_RANGE))
        awaitSong(HOME_ON_THE_RANGE)
    }

    @Test
    fun `a link closes a sheet with nothing to lose without asking`() = runAppTest(setlists = SETLISTS) {
        openSong()
        runOnIdle { viewModel.dialogHost.showDialog(DialogType.Instrument) }
        waitForIdle()
        open(setlistLink(TWO_SONGS))
        awaitRevealed()
        waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.dialogHost.visibleDialog.value == null }
    }

    @Test
    fun `the first song of a list too long for the window is scrolled away from to the setlist a link names`() = runAppTest(
        libraryFiles = (1..40).associate { "setlists/set_$it.setlist.json" to setlistFile("Set $it", isArchived = false) },
    ) {
        listOf(1, 40, 20).forEach { number ->
            open(setlistLink("set_$number.setlist.json"))
            awaitRevealed("Set $number")
        }
    }

    @Test
    fun `an archived setlist is brought into sight, and one a search would hide`() = runAppTest(
        setlists = SETLISTS,
        libraryFiles = mapOf("setlists/$ARCHIVED" to setlistFile("Put away", isArchived = true)),
    ) {
        open(AppLinks.of("setlists/search"))
        waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.setlistsController.setlistsSearch.isOpen.value }
        onNode(hasSetTextAction()).performTextInput("nothing is called this")
        open(setlistLink(TWO_SONGS))
        awaitRevealed()
        open(setlistLink(ARCHIVED))
        awaitRevealed("Put away")
    }

    @Test
    fun `read only mode follows a setlist's link too`() = runAppTest(
        setlists = SETLISTS,
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        open(setlistLink(TWO_SONGS))
        awaitTop { it == CampfireDestination.Setlists }
        // Every setlist is open there, none of them folds.
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText("Two Songs")).fetchSemanticsNodes().any { it.boundsInWindow.height > 0f } }
    }

    @Test
    fun `a setlist's link opens the home screen while setlists are switched off`() = runAppTest(
        setlists = SETLISTS,
        extraPreferences = mapOf("areSetlistsEnabled" to JsonPrimitive(false)),
    ) {
        openSong()
        open(setlistLink(TWO_SONGS))
        awaitTop { it == CampfireDestination.Songs }
    }

    @Test
    fun `a link to a setlist by its old name follows the rename`() = runAppTest(setlists = SETLISTS) {
        val renames = mapOf("old.setlist.json" to TWO_SONGS)
        open(setlistLink("old.setlist.json"), renames)
        awaitRevealed()
        open(songLink("old.setlist.json", HOUSE_OF_THE_RISING_SUN), renames)
        awaitSong(HOUSE_OF_THE_RISING_SUN)
    }

    @Test
    fun `a link leaves an editor with nothing unsaved without asking`() = runAppTest(setlists = SETLISTS) {
        openEditor()
        open(setlistLink(TWO_SONGS))
        awaitRevealed()
    }

    @Test
    fun `a link over unsaved editor text is followed after Discard and not after Cancel`() = runAppTest(setlists = SETLISTS) {
        openEditor()
        typeLine()
        open(setlistLink(TWO_SONGS))
        answer(string(Res.string.song_editor_unsaved_changes), string(Res.string.cancel))
        assertTrue(viewModel.navigator.backStack.last() is CampfireDestination.SongEditor)
        assertTrue(viewModel.editorSession.hasUnsavedEditorText())
        open(setlistLink(TWO_SONGS))
        answer(string(Res.string.song_editor_unsaved_changes), string(Res.string.song_editor_discard))
        awaitRevealed()
        assertTrue(TYPED_TEXT !in File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText())
    }

    @Test
    fun `a link over unsaved editor text is followed after Save once the file holds the text`() = runAppTest(setlists = SETLISTS) {
        openEditor()
        typeLine()
        open(setlistLink(DATED_SETLIST))
        // The one asked for last is followed.
        open(setlistLink(TWO_SONGS))
        answer(string(Res.string.song_editor_unsaved_changes), string(Res.string.save))
        awaitRevealed()
        assertTrue(TYPED_TEXT in File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText())
    }

    @Test
    fun `a link closes a form nothing was typed into without asking`() = runAppTest(setlists = SETLISTS) {
        listOf(DialogType.NewSetlist, DialogType.NewSong).forEach { form ->
            runOnIdle { viewModel.dialogHost.showDialog(form) }
            waitForIdle()
            open(setlistLink(TWO_SONGS))
            awaitRevealed()
            waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.dialogHost.visibleDialog.value == null }
        }
    }

    @Test
    fun `a link over a form typed into asks before closing it, and Cancel goes back to it`() = runAppTest(setlists = SETLISTS) {
        runOnIdle { viewModel.dialogHost.showDialog(DialogType.NewSetlist) }
        waitForIdle()
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(TYPED_TEXT)
        waitForIdle()
        open(setlistLink(TWO_SONGS))
        answer(string(Res.string.app_link_closes_form), string(Res.string.cancel))
        assertEquals<DialogType?>(DialogType.NewSetlist, viewModel.dialogHost.visibleDialog.value)
        onNode(hasText(TYPED_TEXT)).assertExists()
        assertEquals<CampfireDestination>(CampfireDestination.Songs, viewModel.navigator.backStack.last())
        open(setlistLink(TWO_SONGS))
        answer(string(Res.string.app_link_closes_form), string(Res.string.song_editor_discard))
        awaitRevealed()
        waitUntil(timeoutMillis = WAIT_MILLIS) { viewModel.dialogHost.visibleDialog.value == null }
    }

    @Test
    fun `a link over an import under review asks before dropping it`() = runAppTest(setlists = SETLISTS) {
        runOnIdle { viewModel.importController.importFiles(listOf(ImportedFile(name = "songs.zip", bytes = twoSongArchive()))) }
        waitForLibrary { viewModel.importReportState.importReport.value is ImportReport.Review }
        waitForIdle()
        open(setlistLink(TWO_SONGS))
        answer(string(Res.string.app_link_drops_import), string(Res.string.import_exit_keep))
        assertTrue(viewModel.importReportState.importReport.value is ImportReport.Review)
        open(setlistLink(TWO_SONGS))
        answer(string(Res.string.app_link_drops_import), string(Res.string.song_editor_discard))
        awaitRevealed()
        assertNull(viewModel.importReportState.importReport.value)
        assertTrue("The first song" !in songFileNames().joinToString())
    }

    private fun setlistLink(fileName: String) = AppLinks.of(BrowserRoutes.setlistPathOf(setlistFileName = fileName, songFileName = null))

    private fun songLink(setlistFileName: String, songFileName: String) =
        AppLinks.of(BrowserRoutes.setlistPathOf(setlistFileName = setlistFileName, songFileName = songFileName))

    private fun AppTestScope.open(link: String, renamedSetlists: Map<String, String> = emptyMap()) {
        runOnIdle { viewModel.openAppLink(link = link, clipboard = { error("No link here pastes.") }, renamedSetlists = { renamedSetlists }) }
        waitForIdle()
    }

    /** The setlist named [title] is open on the setlists screen, its header in the window. */
    private fun AppTestScope.awaitRevealed(title: String = "Two Songs") {
        awaitTop { it == CampfireDestination.Setlists }
        val header = hasText(title) and hasClickAction() and
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(Res.string.section_header_expanded))
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(header).fetchSemanticsNodes().size == 1 }
        waitForIdle()
        val bounds = onNode(header).fetchSemanticsNode().boundsInWindow
        assertTrue(bounds.height > 0f, "The header of $title is not in sight.")
    }

    private fun AppTestScope.awaitSong(fileName: String) {
        waitUntil(timeoutMillis = WAIT_MILLIS) { runOnUiThread { viewModel.navigator.isSongShownOnTop(fileName) } }
        waitForIdle()
    }

    /** Reads the back stack on the app's own thread, which empties it for a moment as it follows a link. */
    private fun AppTestScope.awaitTop(isExpected: (CampfireDestination) -> Boolean) {
        waitUntil(timeoutMillis = WAIT_MILLIS) { runOnUiThread { viewModel.navigator.backStack.lastOrNull()?.let(isExpected) == true } }
        waitForIdle()
    }

    private fun AppTestScope.answer(question: String, answer: String) {
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(question)).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(answer) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        waitForIdle()
    }

    private fun AppTestScope.typeLine() {
        onNode(hasSetTextAction()).performTextInput("\n$TYPED_TEXT")
        waitForIdle()
        assertTrue(runOnIdle { viewModel.editorSession.hasUnsavedEditorText() }, "The typed line left nothing unsaved.")
    }

    private fun setlistFile(title: String, isArchived: Boolean) =
        """{"title": "$title", "isArchived": $isArchived, "songs": [{"file": "$HOUSE_OF_THE_RISING_SUN", "transposition": 0}]}""".encodeToByteArray()

    /** A zip of two songs, which the import reviews rather than previews. */
    private fun twoSongArchive() = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            listOf("first", "second").forEach { name ->
                zip.putNextEntry(ZipEntry("$name.cho"))
                zip.write("{title: The $name song}\n{artist: Campfire Tests}\n".encodeToByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()

    private companion object {
        const val TWO_SONGS = "campfire_tests-two_songs.setlist.json"
        const val ARCHIVED = "put_away.setlist.json"
        val SETLISTS = listOf(TWO_SONGS, DATED_SETLIST)
        const val TYPED_TEXT = "A line typed by a test"
        const val WAIT_MILLIS = 10_000L
    }
}
