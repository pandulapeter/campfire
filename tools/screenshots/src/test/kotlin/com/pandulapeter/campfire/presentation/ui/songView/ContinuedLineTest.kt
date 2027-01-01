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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.openSong
import com.pandulapeter.campfire.presentation.ui.songLayout.CONTINUATION_INDENT
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The rows a line too long for its column goes on in, set in so that they are not taken for the song's next line. */
@OptIn(ExperimentalTestApi::class)
internal class ContinuedLineTest {

    @Test
    fun `the rows a line goes on in are set in from the left - with chords and without`() = runAppTest(libraryFiles = mapOf("songs/breeze.cho" to ENGLISH.encodeToByteArray())) {
        openSong("Breeze")
        listOf("summer", "river").map { layoutHolding(it) }.forEach { layout ->
            assertTrue(layout.lineCount > 1, "The line fits its column.")
            assertEquals(0f, layout.getLineLeft(0), 1f)
            (1 until layout.lineCount).forEach { assertEquals(layout.indent(), layout.getLineLeft(it), 1f) }
        }
        assertEquals(0f, layoutHolding("Next").getLineLeft(0), 1f)
    }

    @Test
    fun `the rows a Hebrew line goes on in are set in from the right`() = runAppTest(libraryFiles = mapOf("songs/shalom.cho" to HEBREW.encodeToByteArray())) {
        openSong("Shalom")
        val layout = layoutHolding("שלום")
        assertTrue(layout.lineCount > 1, "The line fits its column.")
        assertEquals(layout.size.width.toFloat(), layout.getLineRight(0), 1f)
        (1 until layout.lineCount).forEach { assertEquals(layout.size.width - layout.indent(), layout.getLineRight(it), 1f) }
    }

    @Test
    fun `a row without a chord of a line with some is as tall as a line without any`() = runAppTest(libraryFiles = mapOf("songs/lanterns.cho" to LANTERNS.encodeToByteArray())) {
        openSong("Lanterns")
        val plain = layoutHolding("Next").let { it.getLineBottom(0) - it.getLineTop(0) }
        // The chords stand at the start of the one line and at the end of the other.
        val (starting, ending) = listOf("winding", "harbour").map { word -> layoutHolding(word).let { layout -> (0 until layout.lineCount).map { layout.getLineBottom(it) - layout.getLineTop(it) } } }
        assertTrue(starting.size > 1 && ending.size > 1, "The lines fit their column.")
        assertTrue(starting.first() > plain * 1.5f && ending.last() > plain * 1.5f, "The rows with chords have no room for them: $starting, $ending")
        (starting.drop(1) + ending.dropLast(1)).forEach { assertEquals(plain, it, 1f) }
    }

    private fun TextLayoutResult.indent() = with(layoutInput.density) { layoutInput.style.fontSize.toPx() } * CONTINUATION_INDENT

    /** The layout of the one line of the song on screen that holds [word]. */
    private fun AppTestScope.layoutHolding(word: String) = onAllNodes(SemanticsMatcher("draws $word") { it.layout()?.layoutInput?.text?.contains(word) == true }, useUnmergedTree = true)
        .fetchSemanticsNodes().single().layout()!!

    private fun SemanticsNode.layout(): TextLayoutResult? {
        val layouts = mutableListOf<TextLayoutResult>()
        val _ = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.singleOrNull()
    }
}

private val ENGLISH = """
    {title: Breeze}
    
    {start_of_verse}
    [F]Insubstantial as the [G]summer breeze, as it [E7]disappears in[Am]to the trees [F]
    Paper boats are going down the long and winding river to the wide open sea
    Next line
    {end_of_verse}
""".trimIndent()

private val HEBREW = """
    {title: Shalom}
    {meta: language he}
    
    {start_of_verse}
    [Am]${List(20) { "שלום" }.joinToString(" [G]")}
    {end_of_verse}
""".trimIndent()

private val LANTERNS = """
    {title: Lanterns}
    
    {start_of_verse}
    [F]Paper boats are going down the long and winding river to the wide open sea
    Lanterns are burning low over the harbour and the boats that are coming [G]home
    Next line
    {end_of_verse}
""".trimIndent()
