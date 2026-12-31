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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.CommitTextCommand
import androidx.compose.ui.text.input.SetComposingRegionCommand
import androidx.compose.ui.text.input.SetComposingTextCommand
import androidx.compose.ui.text.input.SetSelectionCommand
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.seedsOf
import com.pandulapeter.campfire.screenshots.tap
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What is composed in a line of the Visual pane (a dead key and its letter, a word a phone's keyboard may still correct) writes
 * what the same letters typed plainly do, once, and undoing it gives the line back, wherever its caret or selection stands: before the
 * character the field keeps ahead of the words too, where a browser's own caret goes by Home, an arrow, or Select all while the
 * field's stays in the words. A [Browser] composes, which counts in a text of its own that the app can only change between two
 * compositions.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualComposingTest {

    private val typedField = hasSetTextAction() and isFocused()

    private val typedLine = SemanticsMatcher("the line typed into") { node -> node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { description -> CHORDS.all { it in description } } }

    @Test
    fun `an accent composed before the first word is written once and taken back by undoing it`() = runComposingTest(areChordsInline = false) {
        listOf(listOf(Key.MoveHome), listOf(Key.MoveHome, Key.MoveHome)).forEach { keys ->
            val before = line()
            val browser = Browser(this)
            keys.forEach { browser.press(it) }
            browser.compose(listOf("\u0384", "\u0386"), committed = "\u0386")
            assertEquals("\u0386$before", line())
            undoTo(before, atMost = 3, "Undoing it")
        }
    }

    @Test
    fun `what is composed anywhere in a line with its chords over it is what is typed plainly`() = assertComposingTypes(areChordsInline = false)

    @Test
    fun `what is composed anywhere in a line with its chords among its words is what is typed plainly`() = assertComposingTypes(areChordsInline = true)

    @Test
    fun `Backspace joins the line once the caret is taken to its start whatever is being composed`() = listOf(false, true).forEach { areChordsInline ->
        listOf(TextRange(1, 6) to "", TextRange(1, 6) to "zum", TextRange(2, 9) to "zum", TextRange(0, 3) to "zu").forEach { (range, update) ->
            listOf<AppTestScope.() -> Unit>(
                { onNode(typedField).performKeyInput { pressKey(Key.MoveHome) } },
                { runOnUiThread { inputMethod.edit(SetSelectionCommand(0, 0)) } },
                { onNode(typedField).performTouchInput { click(Offset(1f, height - LINE_INSET)) } },
            )
                // Pressed at its start, a line whose chord is drawn before its words has the caret after the chord.
                .take(if (areChordsInline) 2 else 3).forEachIndexed { index, move ->
                listOf(false, true).forEach { isKey ->
                    runComposingTest(areChordsInline) {
                        runOnUiThread { inputMethod.edit(SetComposingRegionCommand(range.min, range.max)) }
                        waitForIdle()
                        if (update.isNotEmpty()) runOnUiThread { inputMethod.edit(SetComposingTextCommand(update, 1)) }
                        waitForIdle()
                        val before = line().words
                        move()
                        waitForIdle()
                        backspace(isKey)
                        assertEquals("Morning$before", line().words, "Chords inline: $areChordsInline, \"$update\" over $range, move $index, by key: $isKey")
                    }
                }
            }
        }
    }

    @Test
    fun `Backspace after the caret is moved out of what is composed takes what it takes once that is finished`() = listOf(false, true).forEach { areChordsInline ->
        seedsOf(SEEDS).forEach { seed ->
            runComposingTest(areChordsInline) {
                val random = Random(seed)
                repeat(ROUNDS) { round ->
                    val before = line()
                    val (from, to) = List(2) { random.nextInt(1, inputMethod.value.text.length + 1) }.sorted()
                    val updates = (COMPOSITIONS + CHANGING_COMPOSITIONS).random(random)
                    // The letter the caret is put before, told apart from the chords, which the field may lack while it is composed in.
                    // Not at either end of what is composed: which side of a chord missing right there it is on, nothing says.
                    val composedAt = inputMethod.value.text.take(from).count { !it.isInvisible }
                    val after = inputMethod.value.text.drop(to).count { !it.isInvisible }
                    val composedEnd = composedAt + updates.last().length
                    val letter = (1 until composedEnd + after).filter { it != composedAt && it != composedEnd }.randomOrNull(random) ?: return@repeat
                    val isKey = random.nextBoolean()
                    val backspaces = random.nextInt(1, 4)
                    val (composing, finished) = listOf(false, true).map { isFinished ->
                        updates.forEachIndexed { index, update ->
                            runOnUiThread { inputMethod.edit(*(if (index == 0) arrayOf(SetSelectionCommand(to, to), SetComposingRegionCommand(from, to)) else emptyArray()), SetComposingTextCommand(update, 1)) }
                            waitForIdle()
                        }
                        if (isFinished) runOnUiThread { inputMethod.finishComposing() }
                        waitForIdle()
                        val place = inputMethod.value.text.indices.filterNot { inputMethod.value.text[it].isInvisible }[letter]
                        onNode(typedField).performTextInputSelection(TextRange(place))
                        waitForIdle()
                        // No more of them than letters, which would join the line.
                        repeat(minOf(backspaces, letter)) { backspace(isKey) }
                        line().also { undoTo(before, atMost = updates.size + backspaces + 1, "Undoing seed $seed, round $round") }
                    }
                    assertEquals(finished, composing, "seed $seed, round $round, $before, $updates over $from to $to, $backspaces before letter $letter, by key: $isKey")
                }
            }
        }
    }

    @Test
    fun `a chord’s name composed in brackets is the chord typed plainly`() = listOf(false, true).forEach { areChordsInline ->
        listOf(false, true).forEach { isRegion ->
            runComposingTest(areChordsInline) {
                listOf(TextRange(1), TextRange(4), TextRange(3, 6), TextRange(1, inputMethod.value.text.length)).forEach { place ->
                    val before = line()
                    val browser = Browser(this)
                    browser.select(place)
                    browser.compose(listOf("[", "[E", "[Em", "[Em]"), committed = "[Em]", isRegion = isRegion && !place.collapsed)
                    val composed = line()
                    undoTo(before, atMost = 6, "Undoing the chord composed over $place")
                    onNode(typedField).performTextInputSelection(place)
                    waitForIdle()
                    "[Em]".forEach { letter ->
                        runOnUiThread { inputMethod.edit(CommitTextCommand(letter.toString(), 1)) }
                        waitForIdle()
                    }
                    assertTrue("[Em]" in line(), line())
                    assertEquals(line(), composed, "Chords inline: $areChordsInline, over $place")
                    undoTo(before, atMost = 6, "Undoing the chord typed over $place")
                }
            }
        }
    }

    private fun AppTestScope.backspace(isKey: Boolean) {
        if (isKey) onNode(typedField).performKeyInput { pressKey(Key.Backspace) } else runOnUiThread { inputMethod.deleteBackwards() }
        waitForIdle()
    }

    private fun assertComposingTypes(areChordsInline: Boolean) = seedsOf(SEEDS).forEach { seed ->
        runComposingTest(areChordsInline) {
            val random = Random(seed)
            repeat(ROUNDS) { round ->
                // Undone, so that nothing typed in the round before says which side of a chord this one's letters go on.
                runOnUiThread { inputMethod.edit(CommitTextCommand("x", 1)) }
                waitForIdle()
                onNode(typedField).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
                val before = line()
                val browser = Browser(this)
                val trail = mutableListOf("seed $seed, round $round, $before")
                val text = inputMethod.value.text
                val end = text.length
                when (random.nextInt(5)) {
                    0 -> browser.press(Key.MoveHome).also { trail += "Home" }
                    1 -> {
                        val at = random.nextInt(0, end + 1)
                        browser.select(TextRange(at))
                        browser.press(Key.MoveHome, isShiftPressed = true)
                        trail += "Shift + Home from $at"
                    }
                    2 -> {
                        browser.select(TextRange(1))
                        repeat(2) { browser.press(Key.DirectionLeft) }
                        trail += "Left past the start"
                    }
                    // With a chord before the first letter and after the last, all of which the field then lacks.
                    3 -> browser.select(TextRange(1, end)).also { trail += "everything" }
                    else -> {
                        val (from, to) = List(2) { random.nextInt(0, end + 1) }
                        browser.select(if (random.nextBoolean()) TextRange(from) else TextRange(from, to))
                        trail += "selection $from, $to"
                    }
                }
                // A phone's keyboard says first which word it takes up again, a browser only replaces it.
                val isRegion = random.nextBoolean()
                if (browser.selection.collapsed && random.nextInt(3) == 0) {
                    val start = random.nextInt(0, end)
                    browser.selection = TextRange(start, random.nextInt(maxOf(start + 1, 2), end + 1))
                    trail += "word taken up again at ${browser.selection}, said first: $isRegion"
                }
                // The field's own selection never starts before its words, so the same place there is where plain typing goes.
                val place = TextRange(maxOf(1, browser.selection.start), maxOf(1, browser.selection.end))
                val isGrowing = random.nextBoolean()
                val updates = (if (isGrowing) COMPOSITIONS else CHANGING_COMPOSITIONS).random(random)
                val committed = if (random.nextInt(4) == 0) "" else updates.last()
                trail += "$updates, then \"$committed\""
                browser.compose(updates, committed, isRegion) { random.nextInt(3) > 0 }
                val composed = line()
                assertEquals(text.replaceRange(place.min, place.max, committed).filterNot { it.isInvisible }, composed.words, "$trail")
                undoTo(before, atMost = updates.size + 1, "Undoing $trail")
                onNode(typedField).performTextInputSelection(place)
                waitForIdle()
                // Letter by letter, as a word is composed; nothing typed takes what is selected all the same.
                committed.map(Char::toString).ifEmpty { listOf("") }.forEach { letter ->
                    runOnUiThread { inputMethod.edit(CommitTextCommand(letter, 1)) }
                    waitForIdle()
                }
                // Which side of a chord letters are on that the words have too, their comparison cannot say.
                if (isGrowing) assertEquals(line(), composed, "$trail") else assertEquals(line().words, composed.words, "$trail")
                undoTo(before, atMost = updates.size + 1, "Undoing the same typed plainly, $trail")
            }
        }
    }

    /**
     * A browser's own field, which the letters composed go into first: it counts by its own [text] and [selection], and follows
     * the app's field only by what changes there while nothing is composed, as Compose's `DomInputStrategy` has it.
     */
    private inner class Browser(private val app: AppTestScope) {
        private var known: TextFieldValue
        private var text: String
        private var isComposing = false
        var selection: TextRange

        init {
            app.waitForIdle()
            known = app.inputMethod.value
            text = known.text
            selection = TextRange(known.selection.min, known.selection.max)
        }

        private fun follow() {
            app.waitForIdle()
            val value = app.inputMethod.value
            if (!isComposing && (value.text != known.text || value.selection != known.selection)) {
                text = value.text
                selection = TextRange(value.selection.min, value.selection.max)
            }
            known = value
        }

        fun select(selection: TextRange) {
            app.onNode(typedField).performTextInputSelection(selection)
            follow()
            this.selection = TextRange(selection.min, selection.max)
        }

        /** [key], which moves the browser's caret and the app's each by itself. */
        fun press(key: Key, isShiftPressed: Boolean = false) {
            selection = when {
                key == Key.MoveHome && isShiftPressed -> TextRange(0, selection.max)
                key == Key.MoveHome -> TextRange.Zero
                selection.collapsed -> TextRange(maxOf(0, selection.min - 1))
                else -> TextRange(selection.min)
            }
            app.onNode(typedField).performKeyInput { if (isShiftPressed) withKeyDown(Key.ShiftLeft) { pressKey(key) } else pressKey(key) }
            follow()
        }

        /** Composes each of [updates] in place of the last, and at the end leaves [committed], nothing where it is given up. */
        fun compose(updates: List<String>, committed: String, isRegion: Boolean = false, isDrawn: () -> Boolean = { true }) {
            var range = selection
            isComposing = true
            if (isRegion) app.runOnUiThread { app.inputMethod.edit(SetComposingRegionCommand(range.min, range.max)) }
            (if (committed.isEmpty()) updates + "" else updates).forEach { update ->
                app.runOnUiThread { app.inputMethod.edit(SetSelectionCommand(range.min, range.max), SetComposingTextCommand(update, 1)) }
                text = text.replaceRange(range.min, range.max, update)
                range = TextRange(range.min, range.min + update.length)
                selection = TextRange(range.max)
                // Nobody gives up what they have not seen, and a composition given up ends in the event that empties it.
                if (update.isNotEmpty() && (committed.isEmpty() || isDrawn())) follow()
            }
            isComposing = false
            app.runOnUiThread { app.inputMethod.edit(CommitTextCommand(committed, 1)) }
            follow()
            assertEquals(app.inputMethod.value.text, text, "The browser's own text after ${updates.joinToString()} and $committed")
        }
    }

    private fun AppTestScope.line(): String {
        waitForIdle()
        return onNode(typedLine).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first { description -> CHORDS.all { it in description } }
    }

    /** Undoes until the line is [before] again: an accent that takes the place of its dead key is a step of its own, as on the Text pane. */
    private fun AppTestScope.undoTo(before: String, atMost: Int, case: String) {
        repeat(atMost) {
            if (line() == before) return
            onNode(typedField).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        }
        assertEquals(before, line(), case)
    }

    private fun runComposingTest(areChordsInline: Boolean, test: suspend AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        viewModel.preferencesController.setChordsShownInline(areChordsInline)
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        onNode(typedLine).performTouchInput { click(Offset(width / 3f, height - LINE_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("river" in inputMethod.value.text)
        test()
    }

    private companion object {
        const val SEEDS = "campfire.composingSequences"
        const val ROUNDS = 25
        const val TIMEOUT_MILLIS = 10_000L
        const val LINE_INSET = 6f

        /**
         * What is composed one after another, the last of them the letters meant. None of them is in the line: a letter typed over
         * words that start with it is read as the rest of them taken, so the chords among them may stay on its other side.
         */
        val COMPOSITIONS = listOf(listOf("\u0384", "\u0386"), listOf("\u00b4", "\u00fd"), listOf("\u00a8", "\u00fc"), listOf("z", "zu", "zum"), listOf("K", "Ku"), listOf("k"))
        const val TITLE = "Campfire visual composing test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_composing.cho"

        /** Ones that shrink, change in the middle, or are corrected whole, in letters the line has too. */
        val CHANGING_COMPOSITIONS = listOf(
            listOf("at", "ato", "a"),
            listOf("word", "wor", "work"),
            listOf("wrd", "word"),
            listOf("K", "Ku", "K"),
            listOf("K", "Ku", "Kup", "Ku", "Kum"),
            listOf("t", "te", "teh", "the"),
        )

        /** What the line keeps whatever is composed over it, by which it is found. */
        val CHORDS = listOf("[G]", "[Am]", "[D]")

        /** What the field holds that is no letter: what stands before its words, and for each chord. */
        val Char.isInvisible get() = this == '\u200B' || this == '\u2063'

        /** The line without its chords. */
        val String.words get() = replace(Regex("\\[[^\\]]*]"), "")
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            Morning
            [G]Paper bo[Am]at on the river[D]
            Drifting down to the sea
            {end_of_verse}

        """.trimIndent()
    }
}
