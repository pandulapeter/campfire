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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_move_chords_into_lyrics
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_down
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.song_editor_use_whole_page
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.editedText
import com.pandulapeter.campfire.screenshots.openCroppedPage
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/**
 * Use the whole page, whatever became of the cropped song since its editor opened: the page takes the place of all of it, asked
 * about first where anything was changed, nothing is touched by Cancel, and one Undo brings the changed song back as it was.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorWholePageTest {

    @Test
    fun `the whole page replaces a song edited in any way once confirmed, and one undo brings that song back`() =
        (EDITS.map(::listOf) + (1..RANDOM_SEQUENCES).map { seed -> Random(seed).run { List(nextInt(2, 5)) { EDITS[nextInt(EDITS.size)] } } } + listOf(emptyList())).forEach { edits ->
            runAppTest {
                openCroppedPage(text = SONG, wholePage = "Menu\n$SONG\n[Am]The verse [E]left out\nShare this page", title = "Paper boats")
                val opened = editedText()
                val wholePage = assertNotNull(viewModel.editorSession.wholePage.wholePageDraft.value)
                val random = Random(edits.hashCode())
                edits.forEach { edit(it, random) }
                val edited = editedText()
                if (edits.size == 1 && edits.single() != Edit.SAVE) assertNotEquals(opened, edited, "$edits changed nothing.")
                if (edited != opened) {
                    tap(useWholePage)
                    assertEquals(edited, editedText(), "After $edits, the page was used before it was confirmed.")
                    tap(hasText(string(Res.string.cancel)) and inDialog)
                    assertEquals(edited, editedText(), "After $edits, Cancel changed the song.")
                    tap(useWholePage)
                    tap(hasText(string(Res.string.song_editor_use_whole_page)) and inDialog)
                } else {
                    tap(useWholePage)
                }
                waitUntil { onAllNodes(useWholePage).fetchSemanticsNodes().isEmpty() }
                assertEquals(wholePage, editedText(), "After $edits, the whole page is not what the editor holds.")
                tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
                assertEquals(edited, editedText(), "After $edits, one Undo does not bring the song back.")
            }
        }

    private val inDialog = hasClickAction() and hasAnyAncestor(isDialog())
    private val AppTestScope.useWholePage get() = hasText(string(Res.string.song_editor_use_whole_page)) and hasClickAction() and !hasAnyAncestor(isDialog())

    /** Makes [edit] where the text still offers it: one cleared has no chords to move. */
    private fun AppTestScope.edit(edit: Edit, random: Random) {
        when (edit) {
            Edit.TYPE_TITLE -> onNode(hasSetTextAction()).performTextInput("My own title")
            Edit.TYPE_ANYWHERE -> {
                onNode(hasSetTextAction()).performTextInputSelection(TextRange(random.nextInt(editedText().length + 1)))
                onNode(hasSetTextAction()).performTextInput("typed\n[C]words")
            }
            Edit.TRANSPOSE_UP -> pressIfOffered(hasContentDescription(string(Res.string.song_editor_transpose_text_up)))
            Edit.TRANSPOSE_DOWN -> pressIfOffered(hasContentDescription(string(Res.string.song_editor_transpose_text_down)))
            Edit.MOVE_INTO_LYRICS -> pressIfOffered(hasText(string(Res.string.song_editor_move_chords_into_lyrics)))
            Edit.TYPE_ON_VISUAL -> {
                tap(pane(Res.string.backing_view_visual))
                val line = SemanticsMatcher("a line of the song") { node -> node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { LINE in it } }
                if (onAllNodes(line).fetchSemanticsNodes().isNotEmpty()) {
                    onAllNodes(line).onFirst().performScrollTo()
                    onAllNodes(line).onFirst().performTouchInput { click(Offset(width / 4f, height - 6f)) }
                    waitUntil { onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty() }
                    onNode(hasSetTextAction() and isFocused()).performTextInput("typed")
                    waitForIdle()
                }
                tap(pane(Res.string.backing_view_text))
            }
            Edit.SAVE -> pressIfOffered(hasContentDescription(string(Res.string.save)))
            Edit.CLEAR -> onNode(hasSetTextAction()).performTextReplacement("")
        }
        waitForIdle()
    }

    private fun AppTestScope.pane(name: StringResource) = (hasText(string(name)) or hasContentDescription(string(name))) and hasClickAction()

    private fun AppTestScope.pressIfOffered(control: SemanticsMatcher) {
        val button = control and hasClickAction() and isEnabled()
        if (onAllNodes(button).fetchSemanticsNodes().isNotEmpty()) tap(button)
    }

    private enum class Edit { TYPE_TITLE, TYPE_ANYWHERE, TRANSPOSE_UP, TRANSPOSE_DOWN, MOVE_INTO_LYRICS, TYPE_ON_VISUAL, SAVE, CLEAR }

    private companion object {
        val EDITS = Edit.entries
        const val RANDOM_SEQUENCES = 20
        const val LINE = "Paper boat"
        const val SONG = "[G]$LINE number [D]one\n[G]$LINE number [D]two\n\n[Am]        [E]\nDown by the river"
    }
}
