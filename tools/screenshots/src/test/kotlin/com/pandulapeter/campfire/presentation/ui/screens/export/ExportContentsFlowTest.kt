/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.export_songs_saved
import com.pandulapeter.campfire.presentation.resources.print_extras_images
import com.pandulapeter.campfire.presentation.resources.print_extras_left_out_description
import com.pandulapeter.campfire.presentation.resources.print_format_chordpro
import com.pandulapeter.campfire.presentation.resources.print_format_zip
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.select_all
import com.pandulapeter.campfire.presentation.resources.settings_drawings
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.song_details_info_attachments
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_select_multiple
import com.pandulapeter.campfire.presentation.resources.songs_selection_actions
import com.pandulapeter.campfire.presentation.resources.songs_tags
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What a ChordPro export is told to leave out: gone from the written file with the library's files only it names, the song
 * in the library as it was, and everything in again the next time the screen opens.
 */
@OptIn(ExperimentalTestApi::class)
internal class ExportContentsFlowTest {

    @Test
    fun `a song is saved without what is switched off - as a plain file once it names nothing of the library’s`() = runAppTest(libraryFiles = LIBRARY_FILES) {
        tap(hasText(TITLE) and hasClickAction())
        openExport(Res.string.print_format_chordpro)
        val whole = save()
        assertTrue(whole.key.endsWith(".zip"), "Saved as ${whole.key}")
        assertEquals(setOf(FILE, "images/$PICTURE", "images/$ATTACHMENT"), entriesOf(whole.value).keys)
        assertEquals(SONG, entriesOf(whole.value).getValue(FILE))

        openExport(Res.string.print_format_chordpro)
        ALL.forEach { leaveOut(it) }
        await(hasText(string(Res.string.print_extras_left_out_description)))
        val clean = save()
        assertTrue(clean.key.endsWith(".cho"), "Saved as ${clean.key}")
        assertEquals("{title: $TITLE}\n{duration: 3:20}\n\n[C]Words under a stroke", clean.value.decodeToString())
        assertEquals(SONG, File(library, "songs/$FILE").readText())

        openExport(Res.string.print_format_chordpro)
        ALL.forEach { title -> scrollTo(option(title) and isOn()) }
    }

    @Test
    fun `several songs are zipped without what is switched off and the files it names`() = runAppTest(libraryFiles = LIBRARY_FILES) {
        val stored = File(library, "songs").listFiles().orEmpty().associate { it.name to it.readText() }
        onAllNodes(hasContentDescription(string(Res.string.songs_actions)))[0].performClick()
        tap(hasText(string(Res.string.songs_select_multiple)) and hasClickAction())
        val selectionActions = hasContentDescription(string(Res.string.songs_selection_actions)) and hasClickAction()
        await(selectionActions)
        tap(selectionActions)
        tap(hasText(string(Res.string.select_all)) and hasClickAction())
        tap(selectionActions)
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        pickFormat(Res.string.print_format_zip)
        leaveOut(Res.string.print_extras_images)
        leaveOut(Res.string.songs_tags)
        val entries = entriesOf(save().value)
        await(hasText(string(Res.string.export_songs_saved)))
        assertEquals(stored.keys + "images/$ATTACHMENT", entries.keys)
        assertEquals(SONG.lines().filterNot { "tag" in it || PICTURE in it }.joinToString("\n").trimEnd(), entries.getValue(FILE))
        assertEquals(stored, File(library, "songs").listFiles().orEmpty().associate { it.name to it.readText() })
    }

    private fun AppTestScope.openExport(format: StringResource) {
        await(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        pickFormat(format)
    }

    private fun AppTestScope.pickFormat(format: StringResource) {
        await(hasText(string(format)) and hasClickAction())
        tap(hasText(string(format)) and hasClickAction())
        await(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
    }

    private fun AppTestScope.option(title: StringResource) = hasText(string(title)) and hasClickAction()

    private fun AppTestScope.leaveOut(title: StringResource) {
        scrollTo(option(title) and isOn())
        // Pressed where it stands, since the Save button may float over the list's last rows.
        onNode(option(title)).performSemanticsAction(SemanticsActions.OnClick)
        await(option(title) and isOff())
    }

    /** Swipes the options up until they show what [matcher] matches. */
    private fun AppTestScope.scrollTo(matcher: SemanticsMatcher) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty().also { isShown -> if (!isShown) onRoot().performTouchInput { swipeUp() } }
    }

    /** Saves the open export, answering the file the test's picker then holds. */
    private fun AppTestScope.save(): Map.Entry<String, ByteArray> {
        val before = savedFiles.values.toList()
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.values.any { it !in before } }
        return savedFiles.entries.single { it.value !in before }
    }

    private fun AppTestScope.await(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    /** The texts of the entries of [zip], by their names. */
    private fun entriesOf(zip: ByteArray) = ZipInputStream(zip.inputStream()).use { stream ->
        generateSequence { stream.nextEntry }.associate { it.name to stream.readBytes().decodeToString() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 30_000L
        const val TITLE = "Everything On It"
        const val FILE = "everything_on_it.cho"
        const val PICTURE = "0123456789abcdef.png"
        const val ATTACHMENT = "fedcba9876543210.pdf"
        val ALL = listOf(
            Res.string.songs_tags,
            Res.string.print_extras_images,
            Res.string.song_details_info_attachments,
            Res.string.settings_drawings,
            Res.string.backing,
        )
        val SONG = """
            {title: $TITLE}
            {tag: Slow}
            {duration: 3:20}
            {meta: attachment $ATTACHMENT Notes.pdf}
            {x_campfire_style: none}

            {x_campfire_mark: tool="pen" color="red" at="0" path="0 0 100 0"}
            [C]Words under a stroke

            {image: src=$PICTURE}
        """.trimIndent()
        val LIBRARY_FILES = mapOf(
            "songs/$FILE" to SONG.encodeToByteArray(),
            "files/$PICTURE" to ByteArray(200) { 1 },
            "files/$ATTACHMENT" to ByteArray(300) { 2 },
        )
    }
}
