/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.print_format_pdf
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test

/**
 * A song pasted without its line breaks is one line, wider unwrapped than any layout can be: it opens, wraps, and is
 * edited, saved as a PDF, and deleted like any other.
 */
@OptIn(ExperimentalTestApi::class)
internal class LongLineFlowTest {

    /** In a chorus and in large text, so that its card is taller than a layout can be too. */
    @Test
    fun `a song of one line of chords is opened and edited and deleted`() = runWith("{soc}\n" + "[C]la ".repeat(40_000) + "\n{eoc}", fontScale = 3f) {
        assertEditedAndDeleted()
    }

    @Test
    fun `a song of one endless word is opened and edited and deleted`() = runWith("l".repeat(200_000)) { assertEditedAndDeleted() }

    /** The song is shown up to the comment, which no layout could wrap, and the editor still has all of it. */
    @Test
    fun `a song with a comment of one endless word is shown up to it, and edited and deleted`() =
        runWith("$BEFORE\n{comment: ${"l".repeat(200_000)}}\n$AFTER") {
            awaitNode(hasText(BEFORE) and !hasSetTextAction())
            onNode(hasText(AFTER) and !hasSetTextAction()).assertDoesNotExist()
            assertEditedAndDeleted()
        }

    @Test
    fun `a song of one long staff is opened and saved as a PDF`() =
        runWith("{sot}\n" + listOf("e", "B", "G").joinToString("\n") { "$it|" + "--0--2--|".repeat(4_000) } + "\n{eot}") {
            pick(string(Res.string.share_or_export))
            awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
            tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
            awaitNode(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
            tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        }

    /** Opens the song whose body is [body] and hands it to [test]. */
    private fun runWith(body: String, fontScale: Float = 1f, test: AppTestScope.() -> Unit) = runAppTest(
        fontScale = fontScale,
        libraryFiles = mapOf("songs/$FILE_NAME" to "{title: $TITLE}\n\n$body\n".encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        test()
    }

    private fun AppTestScope.assertEditedAndDeleted() {
        pick(string(Res.string.songs_edit_song))
        awaitNode(hasContentDescription(string(Res.string.close)))
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        awaitNode(hasSetTextAction())
        onNode(hasSetTextAction()).performTextInput(TYPED)
        tap(hasContentDescription(string(Res.string.save)))
        waitForLibrary { TYPED in File(songsFolder, FILE_NAME).readText() }
        waitForEditorSaved()
        tap(hasContentDescription(string(Res.string.close)))
        pick(string(Res.string.songs_delete_song))
        val delete = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
        awaitNode(delete)
        tap(delete)
        waitForLibrary { FILE_NAME !in songFileNames() }
    }

    /** Picks [action] in the open song's menu, once no other screen's is drawn beside it. */
    private fun AppTestScope.pick(action: String) {
        val menu = hasContentDescription(string(Res.string.songs_actions))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(menu).fetchSemanticsNodes().size == 1 }
        tap(menu)
        tap(hasText(action) and hasClickAction())
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}

private const val TITLE = "A song of one line"
private const val FILE_NAME = "campfire_tests-a_song_of_one_line.cho"
private const val TYPED = "Typed "
private const val BEFORE = "A line before the word"
private const val AFTER = "A line after the word"
private const val TIMEOUT_MILLIS = 60_000L
