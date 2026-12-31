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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.openSong
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An annotation longer than the words under it moves the chords after it on, with their words, and hides none of them. */
@OptIn(ExperimentalTestApi::class)
internal class LongAnnotationTest {

    @Test
    fun `the chords after a long annotation stand over their own words`() = inSong {
        val line = onNode(hasContentDescription(WORDED, substring = true), useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        runOnUiThread { line.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
        val text = layouts.single().layoutInput.text.text
        val words = listOf("night", "stars", "light").map { line.boundsInRoot.left + layouts.single().getBoundingBox(text.indexOf(it)).left }
        val names = namesIn(line.boundsInRoot)
        assertEquals(words.size, names.size, "The chords are drawn at $names, over words at $words.")
        words.zip(names).forEach { (word, name) -> assertTrue(abs(name - word) <= TOLERANCE, "The chords are drawn at $names, over words at $words.") }
    }

    @Test
    fun `every chord after a long annotation is drawn where the line has no words`() = inSong {
        val line = onNode(hasContentDescription(WORDLESS, substring = true), useUnmergedTree = true).fetchSemanticsNode()
        val names = namesIn(line.boundsInRoot)
        assertEquals(6, names.size, "The chords are drawn at $names.")
    }

    private fun inSong(check: AppTestScope.() -> Unit) = runAppTest(
        window = TestWindow(width = 800.dp, height = 600.dp),
        libraryFiles = mapOf("songs/campfire_tests-annotated.cho" to SONG.encodeToByteArray()),
    ) {
        openSong(TITLE)
        check()
    }

    /** Where each chord name in [bounds] starts, in the color only the song's chords are in, left to right. */
    private fun AppTestScope.namesIn(bounds: Rect): List<Float> {
        val pixels = captureWindow().toPixelMap()
        val columns = (bounds.left.toInt() until bounds.right.toInt()).filter { x ->
            (bounds.top.toInt() until bounds.bottom.toInt()).any { y -> pixels[x, y].run { red - maxOf(green, blue) > 0.3f } }
        }
        return columns.filterIndexed { index, x -> index == 0 || x - columns[index - 1] > LETTER_GAP }.map { it.toFloat() }
    }

    private companion object {
        const val TITLE = "Campfire annotated song"
        const val WORDED = "then count]Oh"
        const val WORDLESS = "then stop on]"

        /** More than is between two letters of a name, and less than is between two names. */
        const val LETTER_GAP = 3
        const val TOLERANCE = 3f
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {chordcolour: red}
            {start_of_verse}
            [*Let the last chord ring out, then count]Oh [G]night of [C]stars and [D]light
            [*Repeat the whole section twice, then stop on] [G] [C] [Am] [D7] [G] [C]
            {end_of_verse}
        """.trimIndent()
    }
}
