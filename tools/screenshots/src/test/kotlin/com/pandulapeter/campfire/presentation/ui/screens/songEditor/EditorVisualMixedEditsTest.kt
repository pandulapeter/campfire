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
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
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
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord
import com.pandulapeter.campfire.presentation.resources.song_editor_redo
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_section
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.compose.resources.StringResource

/**
 * The ways of writing a song on the editor's Visual pane mixed at random: words, lines, and sections added, chords typed in
 * brackets and picked, with undo, redo, the Text pane, the screen made again, and saves between them. After each, the pane
 * draws the lines asked for, and a save writes those and nothing else. A failure names its seed and what was done.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualMixedEditsTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val inMenu = hasAnyAncestor(isPopup())
    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    @Test
    fun `edits of every kind mixed write what was asked for and nothing else`() {
        val (first, last) = checkNotNull(System.getProperty(SEQUENCES)) { "Run through Gradle, which passes $SEQUENCES." }.split("..").map { it.toInt() }
        for (seed in first..last) run(seed)
    }

    private fun run(seed: Int) {
        val done = mutableListOf<String>()
        try {
            runAppTest(
                libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
                window = TestWindow.DESKTOP,
                platform = ImpersonatedPlatform.WINDOWS,
            ) {
                // Tall, as a part far from the viewport is not composed.
                resizeWindow(900.dp, 2400.dp)
                tap(hasText(TITLE) and hasClickAction())
                waitForIdle()
                tap(hasContentDescription(string(Res.string.songs_actions)))
                tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
                showVisual()
                MixedEdits(app = this, random = Random(seed), done = done).run()
            }
        } catch (throwable: Throwable) {
            throw AssertionError("Seed $seed after:\n${done.joinToString("\n")}\n${throwable.message}", throwable)
        }
    }

    private fun AppTestScope.showVisual() {
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private inner class MixedEdits(private val app: AppTestScope, private val random: Random, private val done: MutableList<String>) {

        /** The lines of each section. */
        private var song = sectionsOf(SONG)
        private val start = song
        private var saved = song
        private var typed = 0

        fun run() {
            repeat(STEPS) {
                step()
                assertDrawn()
            }
            save()
            while (app.onAllNodes(hasContentDescription(app.string(Res.string.song_editor_undo)) and isEnabled()).fetchSemanticsNodes().isNotEmpty()) press(Res.string.song_editor_undo)
            val end = song
            song = start
            done += "all undone"
            assertDrawn()
            while (app.onAllNodes(hasContentDescription(app.string(Res.string.song_editor_redo)) and isEnabled()).fetchSemanticsNodes().isNotEmpty()) press(Res.string.song_editor_redo)
            song = end
            done += "all redone"
            assertDrawn()
        }

        private fun step() {
            val section = song.indices.filter { song[it].isNotEmpty() }.random(random)
            // A press on a line of chords alone may open its chord.
            val index = song[section].indices.filter { song[section][it].words.isNotEmpty() }.randomOrNull(random) ?: return
            val line = song[section][index]
            when (random.nextInt(13)) {
                0, 1 -> at(section, index, "typed at its end") { word().let { type(it); replace(section, index, line.copy(words = line.words + it)) } }
                2 -> at(section, index, "typed inside its last word") {
                    if (line.chords.isNotEmpty() || line.words.length < 2) return@at
                    app.onNode(typedField).performKeyInput { repeat(2) { pressKey(Key.DirectionLeft) } }
                    word().let { type(it); replace(section, index, line.copy(words = line.words.dropLast(2) + it + line.words.takeLast(2))) }
                }
                3 -> at(section, index, "a line added under it") {
                    key(Key.Enter)
                    word().let { type(it); insert(section, index + 1, Line(it)) }
                }
                4 -> at(section, index, "a line added over it") {
                    key(Key.MoveHome)
                    key(Key.Enter)
                    word().let { type(it); insert(section, index, Line(it)) }
                }
                5 -> at(section, index, "a chord typed at its end") {
                    type("[Am]")
                    replace(section, index, line + "Am")
                }
                6 -> at(section, index, "brackets filled in at its end") {
                    type("[]")
                    key(Key.DirectionLeft)
                    type("Dm7")
                    replace(section, index, line + "Dm7")
                    leave()
                }
                7 -> at(section, index, "a chord picked at its end") {
                    // With the caret on a chord, Chord is that chord's.
                    if (line.chords.isNotEmpty()) return@at
                    pickChord()
                    replace(section, index, line + "D")
                    if (random.nextBoolean()) word().let { type(it); replace(section, index, (line + "D").copy(words = line.words + it)) }
                }
                8 -> at(section, index, "a line of a chord added under it") {
                    key(Key.Enter)
                    pickChord()
                    insert(section, index + 1, Line("") + "D")
                    if (random.nextBoolean()) word().let { type(it); replace(section, index + 1, Line(it) + "D") }
                }
                9 -> {
                    done += "a section added after $section"
                    val adds = hasContentDescription(app.string(Res.string.visual_add_here)) and hasClickAction() and !inSheet and !inMenu
                    app.onAllNodes(adds)[section + 1].performScrollTo().performClick()
                    app.waitForIdle()
                    app.tap(hasText(app.string(Res.string.visual_section)) and hasClickAction() and inMenu)
                    app.tap(hasText(app.string(Res.string.song_editor_section_bridge)) and hasClickAction() and inMenu)
                    app.waitUntil(timeoutMillis = TIMEOUT_MILLIS) { app.onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
                    word().let { type(it); song = song.take(section + 1) + listOf(listOf(Line(it))) + song.drop(section + 1) }
                }
                10 -> {
                    val times = random.nextInt(1, 4)
                    done += "up to $times undone and redone"
                    val undone = (0 until times).count { press(Res.string.song_editor_undo) }
                    repeat(undone) { press(Res.string.song_editor_redo) }
                }
                11 -> {
                    done += "Text and back"
                    app.tap(hasText(app.string(Res.string.backing_view_text)) and hasClickAction())
                    if (random.nextBoolean()) app.recreate()
                    app.showVisual()
                }
                else -> save()
            }
        }

        private fun at(section: Int, index: Int, what: String, edit: () -> Unit) {
            val line = song[section][index]
            done += "\"$line\" of $section: $what"
            app.onNode(draws(line)).performScrollTo().performTouchInput { click(Offset(PRESS_INSET, height - PRESS_INSET)) }
            app.waitUntil(timeoutMillis = TIMEOUT_MILLIS) { app.onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
            key(Key.MoveEnd)
            edit()
        }

        private fun word() = "${WORDS.random(random)}${typed++}"

        /** Letter by letter, or all before a frame, as a keyboard commits a word. */
        private fun type(text: String) {
            done += "  $text"
            if (random.nextBoolean()) app.onNode(typedField).performTextInput(text) else text.forEach { app.onNode(typedField).performTextInput(it.toString()) }
        }

        private fun key(key: Key) = app.onNode(typedField).performKeyInput { pressKey(key) }

        /** Ends the typing in one of the ways there are, some of which start another. */
        private fun leave() = when (random.nextInt(3)) {
            0 -> key(Key.Escape)
            1 -> key(Key.MoveHome)
            else -> {
                app.tap(hasText(app.string(Res.string.backing_view_text)) and hasClickAction())
                app.showVisual()
            }
        }

        private fun pickChord() {
            app.tap(hasText(app.string(Res.string.song_editor_insert_chord)) and hasClickAction() and !inSheet)
            app.tap(pickerChord("D") and inSheet)
            app.pressBack()
            app.waitUntil(timeoutMillis = TIMEOUT_MILLIS) { app.onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
            app.waitUntil(timeoutMillis = TIMEOUT_MILLIS) { app.onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        }

        /** Presses the editor's Undo or Redo where it is enabled. */
        private fun press(action: StringResource): Boolean {
            val button = hasContentDescription(app.string(action)) and hasClickAction() and isEnabled() and !inSheet
            if (app.onAllNodes(button).fetchSemanticsNodes().isEmpty()) return false
            app.tap(button)
            return true
        }

        private fun save() {
            if (song == saved) return
            done += "saved"
            val file = File(app.library, SONG_PATH)
            val before = file.readText()
            app.tap(hasContentDescription(app.string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
            app.waitForLibrary { file.readText() != before }
            app.waitForEditorSaved()
            saved = song
            assertEquals(song, sectionsOf(file.readText()))
        }

        private fun assertDrawn() {
            try {
                app.waitUntil(timeoutMillis = TIMEOUT_MILLIS) { drawn() == song.flatten() }
            } catch (_: ComposeTimeoutException) {
                assertEquals(song.flatten(), drawn())
            }
        }

        /** The lines on the pane from its top. */
        private fun drawn() = app.onAllNodes(SemanticsMatcher("is a line") { it.line() != null } and !inSheet).fetchSemanticsNodes().sortedBy { it.positionInRoot.y }.mapNotNull { it.line() }

        private fun draws(line: Line) = SemanticsMatcher("draws $line") { it.line() == line } and !inSheet

        /** The line this node is, each of which holds a word of [word]'s, a chord, or a line of [SONG]: a button naming a part isolates its name. */
        private fun SemanticsNode.line() = config.getOrNull(SemanticsProperties.ContentDescription)?.singleOrNull()?.takeUnless { '\u2068' in it }
            ?.let(::lineOf)?.takeIf { it.chords.isNotEmpty() || it.words.any(Char::isDigit) || it in start.flatten() }

        private fun replace(section: Int, index: Int, line: Line) = edit(section) { lines -> lines.mapIndexed { at, old -> if (at == index) line else old } }

        private fun insert(section: Int, index: Int, line: Line) = edit(section) { lines -> lines.take(index) + line + lines.drop(index) }

        private fun edit(section: Int, change: (List<Line>) -> List<Line>) {
            song = song.mapIndexed { at, lines -> if (at == section) change(lines) else lines }
        }
    }

    /** A line's [words] and its [chords] in any order: where a chord stands among the words is held by the tests of each edit. */
    private data class Line(val words: String, val chords: List<String> = emptyList()) {

        operator fun plus(chord: String) = copy(chords = (chords + chord).sorted())
    }

    private companion object {
        const val SEQUENCES = "campfire.visualEditSequences"
        const val STEPS = 25
        const val TIMEOUT_MILLIS = 10_000L
        const val PRESS_INSET = 4f
        const val TITLE = "Campfire mixed edits test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_mixed_edits.cho"
        const val SONG = "{title: $TITLE}\n\n{start_of_verse}\nPaper boat\n[C]Drifting down\n{end_of_verse}\n\n{start_of_bridge}\nPlain words\n{end_of_bridge}\n"
        val WORDS = listOf("kilo", "árvíz", "lamp lit", "o")

        val CHORD = Regex("\\[([^\\[\\]]+)]")

        fun lineOf(text: String) = Line(words = text.replace(CHORD, ""), chords = CHORD.findAll(text).map { it.groupValues[1] }.sorted().toList())

        /** The lines written between each section's start and end, nothing else of the song but its title and blank lines. */
        fun sectionsOf(text: String): List<List<Line>> {
            val sections = mutableListOf<MutableList<Line>>()
            var isInside = false
            text.lines().forEach { line ->
                when {
                    line.startsWith("{start_of_") -> { sections += mutableListOf<Line>(); isInside = true }
                    line.startsWith("{end_of_") -> isInside = false
                    isInside -> sections.last() += lineOf(line)
                    else -> assertEquals(true, line.isBlank() || line.startsWith("{title"), "Written outside every section: $line")
                }
            }
            return sections
        }
    }
}
