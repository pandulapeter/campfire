/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.export_setlist_saved
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.import_result_setlists
import com.pandulapeter.campfire.presentation.resources.import_review_confirm
import com.pandulapeter.campfire.presentation.resources.print_format_zip
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_create_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_delete_setlist
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_new_setlist_title
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class SetlistFlowTest {

    @Test
    fun `a setlist filled, reordered, exported, deleted, and imported again keeps its order across every start`() = runAppTest(songs = listOf(A_TUNE)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        // With no setlist the screen offers its own buttons, and has no New menu in its bar.
        awaitNode(hasText(string(Res.string.setlists_create_setlist)) and hasClickAction())
        tap(hasText(string(Res.string.setlists_create_setlist)) and hasClickAction())
        onNode(hasText(string(Res.string.setlists_new_setlist_title)) and hasSetTextAction()).performTextInput(TITLE)
        tap(hasText(string(Res.string.create)) and hasClickAction())
        waitForLibrary { setlistFileNames().size == 1 }
        val fileName = setlistFileNames().single()

        // The song picker opens by itself; a ticked song is listed again among the selected at its top.
        listOf(A_TUNE_TITLE, HOUSE_TITLE, HOME_TITLE).forEach { title ->
            val unticked = hasText(title, substring = true) and isOff()
            awaitNode(unticked)
            onAllNodes(unticked).onFirst().performTouchInput { click() }
            waitForIdle()
        }
        waitForLibrary { storedOrder(fileName) == listOf(A_TUNE, HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE) }
        tap(hasContentDescription(string(Res.string.close)) and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }

        awaitNode(movesDown(A_TUNE_TITLE))
        onNode(movesDown(A_TUNE_TITLE)).performCustomAccessibilityActionWithLabel(string(Res.string.setlists_move_down))
        waitForLibrary { storedOrder(fileName) == REORDERED }

        restart()
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitNode(hasText(TITLE, substring = true) and hasClickAction())
        tap(hasText(TITLE, substring = true) and hasClickAction())
        awaitNode(movesDown(HOUSE_TITLE))
        assertEquals(listOf(HOUSE_TITLE, A_TUNE_TITLE, HOME_TITLE), listOf(HOUSE_TITLE, A_TUNE_TITLE, HOME_TITLE).sortedBy { rowTop(it) })

        val stored = File(library, "setlists/$fileName").readBytes()
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_zip)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_zip)) and hasClickAction())
        awaitNode(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        awaitNode(hasText(string(Res.string.export_setlist_saved), substring = true))
        val (zipName, zip) = savedFiles.entries.single()
        val entries = zipEntries(zip)
        assertContentEquals(stored, entries.getValue(fileName))
        listOf(A_TUNE, HOUSE_OF_THE_RISING_SUN, HOME_ON_THE_RANGE).forEach { song ->
            assertTrue(entries.keys.any { it.substringAfterLast('/') == song }, "The zip lacks $song: ${entries.keys}")
        }

        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.setlists_delete_setlist)) and hasClickAction())
        awaitNode(hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog()))
        tap(hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { setlistFileNames().isEmpty() }

        restart()
        pickedFiles = listOf(ImportedFile(zipName, zip))
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitNode(hasText(string(Res.string.import_files)) and hasClickAction())
        tap(hasText(string(Res.string.import_files)) and hasClickAction())
        val confirm = pluralString(Res.plurals.import_review_confirm, 1)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodesWithContentDescription(confirm).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(confirm))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodesWithText(pluralString(Res.plurals.import_result_setlists, 1), substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        waitForLibrary { setlistFileNames() == setOf(fileName) && storedOrder(fileName) == REORDERED }
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    /** The setlist row of the song titled [title], which offers to move down. */
    private fun AppTestScope.movesDown(title: String) = hasAnyDescendant(hasText(title, substring = true)) and SemanticsMatcher("moves down") { node ->
        node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == string(Res.string.setlists_move_down) }
    }

    private fun AppTestScope.rowTop(title: String) = onAllNodesWithText(title, substring = true).fetchSemanticsNodes().first().boundsInRoot.top

    private fun AppTestScope.setlistFileNames() = File(library, "setlists").list().orEmpty().filter { it.endsWith(".setlist.json") }.toSet()

    /** The song files the setlist names, in its order; a new setlist's file has no `songs` key until it has a song. */
    private fun AppTestScope.storedOrder(fileName: String) =
        storedSetlist(fileName)["songs"]?.jsonArray?.map { it.jsonObject.getValue("file").jsonPrimitive.content }.orEmpty()

    /** Every entry of [zip] by its path, with its bytes. */
    private fun zipEntries(zip: ByteArray) = buildMap {
        ZipInputStream(ByteArrayInputStream(zip)).use { input ->
            while (true) {
                val entry = input.nextEntry ?: break
                put(entry.name, input.readBytes())
            }
        }
    }
}

private const val A_TUNE = "campfire_tests-a_tune.cho"
private const val A_TUNE_TITLE = "A Tune"
private const val HOUSE_TITLE = "House of the Rising Sun"
private const val HOME_TITLE = "Home on the Range"
private const val TITLE = "Songs for a Flow"
private const val TIMEOUT_MILLIS = 10_000L
private val REORDERED = listOf(HOUSE_OF_THE_RISING_SUN, A_TUNE, HOME_ON_THE_RANGE)
