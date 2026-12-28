/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The text over and beside the dock's diagrams, at the system's large text sizes and in the languages of long words. */
@OptIn(ExperimentalTestApi::class)
internal class DockDiagramTextTest {

    @Test
    fun `the degrees at a large text size leave the diagrams the size they have at the default one`() {
        val heights = listOf(1f, 2f).associateWith { textScale ->
            var height = 0f
            runTwoKeysTest(TestAppearance(textScale = textScale)) { height = drawnDiagram().height }
            height
        }
        assertTrue(heights.getValue(2f) >= heights.getValue(1f), "The diagrams are $heights dp tall by the text's scale.")
    }

    @Test
    fun `the label of a key is broken between its words alone in every language`() = APP_LANGUAGES.forEach { language ->
        runTwoKeysTest(TestAppearance(language = language)) { assertLabelsWhole(language) }
    }

    @Test
    fun `a label of a key no wider than a chord’s cell stays on one line`() = runTwoKeysTest(TestAppearance()) {
        assertEquals(listOf(1, 1), listOf("G", "A♭").map { keyLabel(it).lineCount })
    }

    @Test
    fun `the side panel breaks the longest label of a key between its words at twice the text size`() =
        runTwoKeysTest(TestAppearance(language = AppLanguage.UKRAINIAN, textScale = 2f), TestWindow.DESKTOP) { assertLabelsWhole(AppLanguage.UKRAINIAN) }

    @Test
    fun `a label of a key spans the side panel over its chords`() = runTwoKeysTest(TestAppearance(), TestWindow.DESKTOP) {
        val diagramWidth = drawnDiagram().width
        listOf("G", "A♭").map { keyLabel(it) }.forEach { label ->
            assertEquals(1, label.lineCount)
            assertTrue(label.size.width >= diagramWidth * 2, "The label is ${label.size.width} wide over diagrams of $diagramWidth.")
        }
    }

    private fun runTwoKeysTest(appearance: TestAppearance, window: TestWindow = TestWindow.PHONE, test: suspend AppTestScope.() -> Unit) = runAppTest(
        window = window,
        appearance = appearance,
        libraryFiles = mapOf("songs/campfire_tests-two_keys.cho" to SONG.encodeToByteArray()),
        extraPreferences = mapOf("areChordDegreesEnabled" to JsonPrimitive(true)),
    ) {
        tap(hasText(SONG_TITLE) and hasClickAction())
        waitForIdle()
        test()
    }

    private suspend fun AppTestScope.assertLabelsWhole(language: AppLanguage) = listOf("G", "A♭").forEach { key ->
        val layout = keyLabel(key)
        val text = layout.layoutInput.text.text
        val lines = List(layout.lineCount) { text.substring(layout.getLineStart(it), layout.getLineEnd(it)) }
        assertTrue(lines.dropLast(1).all { it.withoutIsolates().endsWith(' ') }, "${language.id}: a label is broken inside a word into $lines.")
        assertTrue(layout.isWhole, "${language.id}: a label is cut short, $lines.")
    }

    /** How the label of [key] is laid out beside the dock's diagrams, not the one between the song's own lines. */
    private suspend fun AppTestScope.keyLabel(key: String): TextLayoutResult {
        val label = string(Res.string.song_details_key_change, key).withoutIsolates()
        return textLayout(
            SemanticsMatcher("reads $label") { node ->
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.withoutIsolates() == label }
            } and hasAnySibling(IS_DIAGRAM or hasAnyDescendant(IS_DIAGRAM)),
        )
    }

    /** Where the first chord's diagram itself is drawn, without the lines over it. */
    private fun AppTestScope.drawnDiagram(): Rect = onAllNodes(IS_DIAGRAM, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot
}

private fun String.withoutIsolates() = filterNot { it in "\u2066\u2067\u2068\u2069" }

/** What follows a chord's name in what its diagram says, Persian with a comma of its own. */
private val DIAGRAM_COMMAS = listOf(",", "،")
private val IS_DIAGRAM = SemanticsMatcher("is a diagram of G") { node ->
    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { description -> DIAGRAM_COMMAS.any { description.withoutIsolates().startsWith("G$it") } }
}
private const val SONG_TITLE = "Two Keys"
private val SONG = """
    {title: $SONG_TITLE}
    {artist: Campfire Tests}
    {key: G}
    {start_of_verse}
    [G]Made up words with [C]made up chords and [D]more
    {end_of_verse}
    {transpose: +1}
    {start_of_chorus}
    [G]Made up words with [C]made up chords and [D]more
    {end_of_chorus}
""".trimIndent()
