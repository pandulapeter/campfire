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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_more
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_delete_line
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The song editor saves exactly what was typed: random runs of letters typed into the Visual pane's lines and taken back
 * with Backspace, lines moved up or deleted there and a line below typed into right after, letters and new lines typed
 * into the Text pane, Undo and Redo, and the panes switched while a line is
 * typed into, held against a model of the file kept as plain text, which the Text pane must show at every visit and the
 * saved file must equal byte for byte.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorTypingReferenceTest {

    private val inSheet = hasAnyAncestor(isDialog())

    private val inMenu = hasAnyAncestor(isPopup())

    /** The pane shown. */
    private var pane = Pane.TEXT

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    @Test
    fun `random typing across both panes saves exactly the text a reference model expects`() = SEEDS.forEach { seed ->
        runAppTest(
            libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
            window = TestWindow.DESKTOP,
            platform = ImpersonatedPlatform.WINDOWS,
        ) {
            val random = Random(seed)
            tap(hasText(TITLE) and hasClickAction())
            waitForIdle()
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
            var model = SONG
            pane = Pane.TEXT
            repeat(STEPS) { step ->
                val action = random.nextInt(100)
                when {
                    action < 15 -> {
                        if (pane != Pane.VISUAL) pane = showPane(Pane.VISUAL)
                        endTyping()
                        model = moveOrDeleteLine(model, random)
                    }
                    action < 50 -> {
                        if (pane != Pane.VISUAL) pane = showPane(Pane.VISUAL)
                        model = typeIntoVisualLine(model, random)
                        // Half the time typing goes on until the pane is left, which must keep every letter.
                        if (random.nextBoolean()) endTyping()
                    }
                    action < 80 -> {
                        if (pane != Pane.TEXT) pane = showPane(Pane.TEXT)
                        assertEquals(model, textPane(), "The Text pane differs from the model before step $step of seed $seed.")
                        model = typeIntoText(model, random)
                    }
                    else -> {
                        // An Undo and its Redo leave the text as it was, wherever the focus is and whatever was undone.
                        endTyping()
                        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
                        waitForIdle()
                        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Y) } }
                        waitForIdle()
                    }
                }
            }
            endTyping()
            if (pane != Pane.TEXT) pane = showPane(Pane.TEXT)
            assertEquals(model, textPane(), "The Text pane differs from the model before Save, seed $seed.")
            onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.S) } }
            val file = File(songsFolder, SONG_FILE)
            waitForLibrary { file.readText() != SONG }
            assertEquals(model, file.readText(), "The saved file differs from the model, seed $seed.")
        }
    }

    /**
     * Types a few letters at the start of the words of a line of [model] the Visual pane draws, taking some back with
     * Backspace, and gives the model with them typed.
     */
    private fun AppTestScope.typeIntoVisualLine(model: String, random: Random, below: Int = -1): String {
        val lines = model.lines()
        val candidates = lines.indices.filter { it > below && lines[it].isTypedLyricLine() && lines.count { line -> line == lines[it] } == 1 }
        val index = candidates.randomOrNull(random) ?: return model
        val line = lines[index]
        // A press outside the line typed into only ends its typing, as a press anywhere outside it does.
        endTyping()
        onNode(hasContentDescription(line) and !inSheet).performScrollTo().performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        val field = typedLine()
        field.performTextInputSelection(TextRange(FIELD_WORDS_START))
        val typed = (1..random.nextInt(1, 5)).map { LETTERS.filter(Char::isLetter).random(random) }.joinToString("")
        field.performTextInput(typed)
        waitForIdle()
        val erased = if (random.nextInt(3) == 0) random.nextInt(0, typed.length) else 0
        repeat(erased) {
            typedLine().performKeyInput { pressKey(Key.Backspace) }
            waitForIdle()
        }
        val written = typed.dropLast(erased) + line
        // A letter typed leaves its line to the reader the words name it by, which the next pick looks for.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(written) and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        return lines.toMutableList().also { it[index] = written }.joinToString("\n")
    }

    /**
     * Moves a line of [model] the Visual pane draws up past the lyric line above it, or deletes it where its part keeps
     * another, through the actions under it, then types into a line below it, whose row must have followed.
     */
    private fun AppTestScope.moveOrDeleteLine(model: String, random: Random): String {
        val lines = model.lines()
        val unique = { index: Int -> lines[index].isTypedLyricLine() && lines.count { it == lines[index] } == 1 }
        val movable = lines.indices.filter { it > 0 && unique(it) && unique(it - 1) }
        val deletable = lines.indices.filter { unique(it) && (lines.getOrNull(it - 1)?.isTypedLyricLine() == true || lines.getOrNull(it + 1)?.isTypedLyricLine() == true) }
        val isMove = random.nextBoolean() && movable.isNotEmpty() || deletable.isEmpty()
        val index = (if (isMove) movable else deletable).randomOrNull(random) ?: return model
        onNode(hasContentDescription(lines[index]) and !inSheet).performScrollTo().performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        typedLine()
        val changed = lines.toMutableList()
        if (isMove) {
            tap(hasContentDescription(string(Res.string.setlists_move_up)) and hasClickAction() and !inSheet and !inMenu)
            changed[index - 1] = lines[index]
            changed[index] = lines[index - 1]
        } else {
            tap((hasText(string(Res.string.backing_bar_more)) or hasContentDescription(string(Res.string.backing_bar_more))) and hasClickAction() and !inSheet and !inMenu)
            tap(hasText(string(Res.string.visual_delete_line)) and hasClickAction() and inMenu)
            changed.removeAt(index)
        }
        waitForIdle()
        endTyping()
        return typeIntoVisualLine(changed.joinToString("\n"), random, below = index - 1)
    }

    /** Types letters, and now and then a new line of words, at the end of a lyric line of [model] in the Text pane. */
    private fun AppTestScope.typeIntoText(model: String, random: Random): String {
        val lines = model.lines()
        val index = lines.indices.filter { lines[it].isTypedLyricLine() }.random(random)
        val end = lines.take(index + 1).sumOf { it.length + 1 } - 1
        val typed = if (random.nextInt(4) == 0) {
            "\n" + (1..random.nextInt(3, 8)).map { LETTERS.random(random) }.joinToString("").trim().ifEmpty { "la" }
        } else {
            (1..random.nextInt(1, 4)).map { LETTERS.random(random) }.joinToString("")
        }
        val field = onNode(hasSetTextAction() and !inSheet)
        field.performTextInputSelection(TextRange(end))
        field.performTextInput(typed)
        waitForIdle()
        return model.substring(0, end) + typed + model.substring(end)
    }

    /** Ends any typing on the Visual pane, as Escape does, handing the editor its keys back. */
    private fun AppTestScope.endTyping() {
        // The Text pane's field holds the focus as it is typed into, and Escape leaves it there.
        if (pane != Pane.VISUAL || onAllNodes(typedField).fetchSemanticsNodes().isEmpty()) return
        onNode(typedField).performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.showPane(pane: Pane): Pane {
        tap(hasText(string(if (pane == Pane.VISUAL) Res.string.backing_view_visual else Res.string.backing_view_text)) and hasClickAction())
        if (pane == Pane.VISUAL) {
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        } else {
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and !inSheet).fetchSemanticsNodes().isNotEmpty() }
        }
        return pane
    }

    private fun AppTestScope.textPane() = onNode(hasSetTextAction() and !inSheet).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    /** Whether this is one of the song's lines of words with a chord after its first letter, which the model types before. */
    private fun String.isTypedLyricLine() = isNotBlank() && !startsWith("{") && !startsWith("[")

    private enum class Pane { VISUAL, TEXT }

    private companion object {
        val SEEDS = listOf(1, 2)
        const val STEPS = 24
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f

        /** The character the field of a line typed into holds before its words, which hears Backspace at their start. */
        const val FIELD_WORDS_START = 1
        const val LETTERS = "abcdefghij kl"
        const val TITLE = "Campfire typing reference test"
        const val SONG_FILE = "campfire_tests-editor_typing_reference.cho"
        const val SONG_PATH = "songs/$SONG_FILE"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            Paper boat [G]on the river
            Drifting [C]down to the sea
            {end_of_verse}

            {start_of_chorus}
            Over the [Am]water
            Under the [F]sky we [G]go
            {end_of_chorus}

            Lantern [D]light in the harbour
            Nobody [Em]waits for me

        """.trimIndent()
    }
}
