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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.picture_source_files
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_draft_restored
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_image
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.presentation.resources.song_image_not_found
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class PicturesFlowTest {

    private val picture = png()

    private val name = libraryName(picture)

    private val line = "{image: src=$name}"

    @Test
    fun `a picture inserted, kept over a restart, saved, removed, undone, and removed again leaves neither library nor shelf`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        pickedFiles = listOf(ImportedFile("holiday.png", picture)),
    ) {
        openEditor()
        onNode(hasText(string(Res.string.song_editor_insert_image)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        pickFrom(Res.string.picture_source_files)
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { line in fieldText() }
        assertTrue(draftImage().exists(), "The picture is not on the draft shelf.")

        restart()
        // The snackbar is a short one, which the restart's own wait may outlast, so it is looked for at once.
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodesWithText(string(Res.string.song_editor_draft_restored)).fetchSemanticsNodes().isNotEmpty() }
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { line in fieldText() }
        assertTrue(draftImage().exists(), "The restored draft's picture left the shelf.")

        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { line in houseSong() && libraryImage().exists() }

        removePictureLine()
        tap((hasText(string(Res.string.song_editor_undo)) or hasContentDescription(string(Res.string.song_editor_undo))) and hasClickAction())
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { line in fieldText() }
        removePictureLine()
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { "{image:" !in houseSong() }
        // The prune follows the names the editor holds, so it comes with the editor still open, the picture kept on the
        // shelf this editor session named it on.
        waitForLibrary { !libraryImage().exists() && draftImage().exists() }
        tap(hasContentDescription(string(Res.string.close)))
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodesWithContentDescription(string(Res.string.songs_actions)).fetchSemanticsNodes().isNotEmpty() }

        restart()
        openSong()
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodesWithText(RISING_SUN_TITLE, substring = true).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertTrue(onAllNodesWithContentDescription(string(Res.string.song_image), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertTrue(onAllNodes(hasText(text(Res.string.song_image_not_found, name), substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        assertFalse(libraryImage().exists(), "The removed picture came back to the library.")
        // The start tidies the shelf once the attachments' picks are reported, keeping only what a stored draft names.
        waitForLibrary { File(dataDirectory, "editor-draft-images").list().isNullOrEmpty() }
    }

    private fun AppTestScope.removePictureLine() {
        onNode(hasSetTextAction()).performTextReplacement(fieldText().lines().filterNot { line in it }.joinToString("\n"))
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { line !in fieldText() }
        waitForIdle()
    }

    private fun AppTestScope.houseSong() = File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText()

    private fun AppTestScope.draftImage() = File(dataDirectory, "editor-draft-images/$name")

    private fun AppTestScope.libraryImage() = File(library, "files/$name")
}
