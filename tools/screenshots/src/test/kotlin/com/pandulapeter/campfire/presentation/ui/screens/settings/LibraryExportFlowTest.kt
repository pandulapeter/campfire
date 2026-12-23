/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.export_library_saved
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.settings_export_all
import com.pandulapeter.campfire.presentation.resources.settings_export_all_kept_description
import com.pandulapeter.campfire.presentation.resources.settings_export_all_left_out_description
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.songs_tags
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The whole library as Settings hands it to the platform's save dialog: a zip holding every song file, as its sheet has it written. */
@OptIn(ExperimentalTestApi::class)
internal class LibraryExportFlowTest {

    @Test
    fun `Settings saves the library as a zip holding every song file as it is stored`() = runAppTest {
        askForExport()
        tap(hasText(string(Res.string.print_save)) and hasClickAction())
        val entries = entriesOf(savedZip())
        val songs = storedSongs()
        assertTrue(songs.isNotEmpty())
        assertEquals(songs, entries.filterKeys { it.startsWith("songs/") }.mapKeys { it.key.removePrefix("songs/") })
    }

    @Test
    fun `what is switched off on the sheet is missing from the zip - and asked about again the next time`() = runAppTest(
        libraryFiles = mapOf(
            "songs/a.cho" to "{title: A}\n{tag: Slow}\n\n[C]Words\n".encodeToByteArray(),
            "songs/b.cho" to "{title: B}\n{x_campfire_style: folk}\n\n[C]Words\n".encodeToByteArray(),
        ),
    ) {
        val stored = storedSongs()
        askForExport()
        await(hasText(string(Res.string.settings_export_all_kept_description)))
        // Only what the library holds is asked about, the covers of the demo songs too.
        assertEquals<DialogType?>(
            DialogType.ExportLibrary(setOf(ChordProExtra.TAGS, ChordProExtra.IMAGES, ChordProExtra.BACKING)),
            viewModel.dialogHost.visibleDialog.value,
        )
        tap(hasText(string(Res.string.songs_tags)) and isToggleable())
        await(hasText(string(Res.string.settings_export_all_left_out_description)))
        tap(hasText(string(Res.string.print_save)) and hasClickAction())
        val entries = entriesOf(savedZip())
        assertEquals("{title: A}\n\n[C]Words\n", entries["songs/a.cho"])
        assertEquals("{title: B}\n{x_campfire_style: folk}\n\n[C]Words\n", entries["songs/b.cho"])
        assertEquals(stored, storedSongs())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.print_save))).fetchSemanticsNodes().isEmpty() }
        // Pressed where it stands, since the message saying the library is saved may lie over the row.
        onNode(exportRow()).performSemanticsAction(SemanticsActions.OnClick)
        await(hasText(string(Res.string.settings_export_all_kept_description)))
    }

    private fun AppTestScope.askForExport() {
        openSettingsTab(string(Res.string.settings_library))
        onAllNodes(hasScrollToNodeAction() and hasAnyDescendant(exportRow())).onLast().performScrollToNode(exportRow())
        tap(exportRow())
    }

    private fun AppTestScope.await(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.exportRow() = hasText(string(Res.string.settings_export_all)) and hasClickAction()

    private fun AppTestScope.savedZip(): ByteArray {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.keys.any { it.endsWith(".zip") } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.export_library_saved))).fetchSemanticsNodes().isNotEmpty() }
        return savedFiles.entries.single { it.key.endsWith(".zip") }.value
    }

    private fun AppTestScope.storedSongs() = File(library, "songs").listFiles().orEmpty().filter { it.name.endsWith(".cho") }.associate { it.name to it.readText() }

    /** The texts of the entries of [zip], by their names. */
    private fun entriesOf(zip: ByteArray) = ZipInputStream(zip.inputStream()).use { stream ->
        generateSequence { stream.nextEntry }.associate { it.name to stream.readBytes().decodeToString() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
