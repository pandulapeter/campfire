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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToNode
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.export_library_saved
import com.pandulapeter.campfire.presentation.resources.settings_export_all
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The whole library as Settings hands it to the platform's save dialog: a zip holding every song file. */
@OptIn(ExperimentalTestApi::class)
internal class LibraryExportFlowTest {

    @Test
    fun `Settings saves the library as a zip holding every song file`() = runAppTest {
        openSettingsTab(string(Res.string.settings_library))
        val export = hasText(string(Res.string.settings_export_all)) and hasClickAction()
        onAllNodes(hasScrollToNodeAction() and hasAnyDescendant(export)).onLast().performScrollToNode(export)
        tap(export)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.keys.any { it.endsWith(".zip") } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.export_library_saved))).fetchSemanticsNodes().isNotEmpty() }
        val zip = savedFiles.entries.single { it.key.endsWith(".zip") }.value
        val songs = File(library, "songs").list().orEmpty().filter { it.endsWith(".cho") }.toSet()
        assertTrue(songs.isNotEmpty())
        assertEquals(songs, entriesOf(zip).filter { it.endsWith(".cho") }.map { it.substringAfterLast('/') }.toSet())
    }

    private fun entriesOf(zip: ByteArray) = ZipInputStream(zip.inputStream()).use { stream ->
        generateSequence { stream.nextEntry }.map { it.name }.toList()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
