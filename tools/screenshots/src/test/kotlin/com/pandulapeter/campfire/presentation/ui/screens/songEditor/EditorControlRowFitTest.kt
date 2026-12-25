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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_shapes_of
import com.pandulapeter.campfire.presentation.resources.song_editor_quick_buttons
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_down
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.ui.components.controls.STEPPER_BUTTON_LENGTH
import com.pandulapeter.campfire.presentation.ui.workbench.VISUAL_TEXT_TOGGLE_MIN_WIDTH
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.compose.resources.StringResource

/**
 * The editor's pane choice at the smallest phone's width: on every pane, in English and in Hebrew, it stands on the
 * stepper's line, its last segment ends at least as far from the window's edge as the toggle's end inset, and every
 * name it shows in place of an icon is drawn whole at its full size; and the row follows the window it is in after a
 * resize, rather than the one the editor was opened in.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorControlRowFitTest {

    @Test
    fun `an editor opened on a phone names its quick buttons toggle once its window is made as wide as a desktop’s`() = runAppTest {
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        selectPane(Res.string.backing_view_text)
        waitForIdle()
        onNode(hasText(string(Res.string.song_editor_quick_buttons))).assertDoesNotExist()
        resizeWindow(TestWindow.DESKTOP.width, TestWindow.DESKTOP.height)
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(hasText(string(Res.string.song_editor_quick_buttons))).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the pane choice stands on the stepper’s line clear of the window’s edge with its names whole on every pane`() = listOf(AppLanguage.ENGLISH, AppLanguage.HEBREW).forEach { language ->
        runEditorTest(language) {
            val isRtl = language == AppLanguage.HEBREW
            PANES.forEach { pane ->
                selectPane(pane)
                val segments = segmentBounds()
                val gap = if (isRtl) segments.minOf { it.left } else windowSize.width - segments.maxOf { it.right }
                assertTrue(gap >= END_INSET - TOLERANCE, "${language.id}, ${string(pane)}: the pane choice ended ${gap}dp from the window’s edge.")
                val stepper = onAllNodes(hasContentDescription(string(Res.string.song_editor_transpose_text_up))).fetchSemanticsNodes().first().boundsInRoot
                assertTrue(segments.all { it.center.y in stepper.top..stepper.bottom }, "${language.id}, ${string(pane)}: the pane choice left the stepper’s line.")
                PANES.forEach { label ->
                    val layout = labelLayout(string(label)) ?: return@forEach
                    // A line that may not wrap is laid out as wide as it is offered, so its overflow flag is set whatever it
                    // draws: the name is whole where the box it is drawn in holds its own width.
                    assertTrue(layout.multiParagraph.maxIntrinsicWidth <= layout.size.width + TOLERANCE, "${language.id}, ${string(pane)}: the label ${string(label)} was cut short.")
                    assertEquals(LABEL_LARGE_SIZE, layout.layoutInput.style.fontSize, "${language.id}, ${string(pane)}: the label ${string(label)} was shrunk.")
                }
            }
        }
    }

    @Test
    fun `a key over the highest capo stays on one line with the pane choice on both panes in every language at a large text size`() = AppLanguage.entries.forEach { language ->
        runEditorTest(language, textScale = 2f, song = CAPO_SONG) {
            val value = hasContentDescription("${string(Res.string.song_details_capo, 12)}${listSeparator(AppLocale.findByCode(language.id))}${text(Res.string.song_details_shapes_of, "F♯m")}") and hasClickAction()
            PANES.forEach { pane ->
                selectPane(pane)
                waitForIdle()
                val message = "${language.id}, ${string(pane)}"
                val buttons = listOf(Res.string.song_editor_transpose_text_down, Res.string.song_editor_transpose_text_up)
                    .map { onNode(hasContentDescription(string(it)) and hasClickAction()).fetchSemanticsNode().size.width }
                assertEquals(listOf(STEPPER_BUTTON_LENGTH.value.toInt(), STEPPER_BUTTON_LENGTH.value.toInt()), buttons, "$message: a button was squeezed.")
                val key = onNode(value).fetchSemanticsNode().boundsInRoot
                val segments = segmentBounds()
                assertTrue(segments.none { it.overlaps(key) }, "$message: the key at $key runs into the pane choice at $segments.")
                assertTrue(segments.all { it.left >= END_INSET - TOLERANCE && it.right <= windowSize.width - END_INSET + TOLERANCE }, "$message: the pane choice at $segments leaves the window.")
                assertTrue(segments.all { it.width >= VISUAL_TEXT_TOGGLE_MIN_WIDTH.value / 2 - 1 }, "$message: the pane choice was squeezed to $segments.")
                assertTrue(segments.all { it.center.y in key.top..key.bottom }, "$message: the pane choice left the key’s line.")
            }
        }
    }

    @Test
    fun `the stepper’s buttons stay where they are as the key is stepped through every key with and without a capo`() = listOf(KEY_SONG, CAPO_SONG).forEach { song ->
        runEditorTest(AppLanguage.ENGLISH, song = song) {
            val buttons = listOf(Res.string.song_editor_transpose_text_down, Res.string.song_editor_transpose_text_up)
                .map { hasContentDescription(string(it)) and hasClickAction() }
            fun positions() = buttons.map { onNode(it).fetchSemanticsNode().boundsInRoot }
            val first = positions()
            repeat(12) { step ->
                tap(buttons.last())
                waitForIdle()
                assertEquals(first, positions(), "Step ${step + 1} of ${song.lineSequence().first { "{key" in it }}: a button moved.")
            }
        }
    }

    private fun AppTestScope.selectPane(pane: StringResource) = tap(segment(string(pane)))

    private fun AppTestScope.segmentBounds(): List<Rect> = PANES.map { onNode(segment(string(it))).fetchSemanticsNode().boundsInRoot }

    /** The layout of the name drawn inside the segment of [label], as the unmerged tree has it; null where its icon is. */
    private fun AppTestScope.labelLayout(label: String): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        val node = onAllNodes(hasText(label) and !isSelectable() and !hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes().singleOrNull() ?: return null
        val _ = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.single()
    }

    private fun segment(label: String) = (hasText(label) or hasContentDescription(label)) and isSelectable() and hasClickAction()

    private fun runEditorTest(language: AppLanguage, textScale: Float = 1f, song: String = SONG, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray()),
        window = TestWindow.PHONE,
        appearance = TestAppearance(language = language, textScale = textScale),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitForIdle()
        block()
    }

    private companion object {
        val PANES = listOf(Res.string.backing_view_text, Res.string.backing_view_visual)
        const val END_INSET = 12f

        /** Material 3's `labelLarge`, which the segments' labels are drawn in at the default text size. */
        val LABEL_LARGE_SIZE = 14.sp
        const val TOLERANCE = 0.5f
        const val TITLE = "Campfire control row test"
        const val SONG_PATH = "songs/campfire_tests-editor_control_row.cho"

        /** No key and no chords, so that the stepper shows its narrowest value and leaves the choice the most room. */
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\nPaper boat\n{end_of_verse}\n"
        const val KEY_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{key: C}\n\n{start_of_verse}\n[C]Paper [G]boat on a [Am]river\n{end_of_verse}\n"
        const val CAPO_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{key: F#m}\n{capo: 12}\n\n{start_of_verse}\n[F#m]Paper [D]boat [C#m]on a [F#m]river\n{end_of_verse}\n"
    }
}
