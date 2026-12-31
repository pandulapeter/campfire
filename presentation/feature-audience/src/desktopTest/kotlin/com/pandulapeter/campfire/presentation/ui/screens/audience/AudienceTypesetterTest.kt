/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The page set in a real font, on the text engine of the desktop, iOS, and the web. */
internal class AudienceTypesetterTest {

    init {
        registerComposeUiRuntime()
    }

    @Test
    fun `a chord stands over its word where every word of the line is parted for its chord`() {
        listOf("I am" to listOf(0, 2), "So I do" to listOf(0, 3, 5), "Go" to listOf(0)).forEach { (text, positions) ->
            val page = prepare(line(text, *positions.map { it to "C#m7/G#" }.toTypedArray()))
            val words = page.texts.single { it.layout.layoutInput.text.text == text }
            val chords = page.texts.filter { it.layout.layoutInput.text.text == "C#m7/G#" }
            positions.zip(chords).forEach { (position, chord) ->
                val wordLeft = words.left + words.layout.getHorizontalPosition(position, true)
                assertTrue(abs(chord.left - wordLeft) < page.textSize * 0.1f, "The chord at $position of $text is ${chord.left - wordLeft} from its word.")
            }
        }
    }

    @Test
    fun `a chord longer than the words after it stays clear of the next column`() {
        val lines = Array(14) { line("I a", 0 to "F#m7b5/C#") }
        val page = prepare(*lines)
        val chords = page.texts.filter { it.layout.layoutInput.text.text == "F#m7b5/C#" }
        val words = page.texts.filter { it.layout.layoutInput.text.text == "I a" }
        val columns = words.map { it.left }.distinct().sorted()
        assertTrue(columns.size > 1)
        columns.zipWithNext().forEach { (left, next) ->
            chords.filter { abs(it.left - left) < 1f }.forEach { assertTrue(it.left + it.layout.size.width < next, "A chord ends at ${it.left + it.layout.size.width}, and the next column begins at $next.") }
        }
    }

    @Test
    fun `chords over a line of both directions stand clear of each other and on the screen`() {
        listOf("על שלום love", "2026 שלום על", "love על a", "2026 על", "על 7 שלום 7 על", "a על").forEach { text ->
            val starts = text.indices.filter { it == 0 || text[it - 1] == ' ' }
            listOf("G", "F#m7b5/C#").forEach { name ->
                val page = prepare(line(text, *starts.map { it to name }.toTypedArray()), isRightToLeft = true)
                val chords = page.texts.filter { it.layout.layoutInput.text.text == name }.sortedBy { it.left }
                assertTrue(chords.size == starts.size)
                chords.groupBy { it.top }.values.forEach { row ->
                    row.zipWithNext().forEach { (one, next) -> assertTrue(one.left + one.layout.size.width <= next.left, "Two chords of $text overlap") }
                }
                val reach = chords.maxOf { it.left + it.layout.size.width } - chords.first().left
                assertTrue(reach <= 1920f - 2 * audienceMarginsOf(Size(1920f, 1080f)).width, "The chords of $text take $reach")
            }
        }
    }

    @Test
    fun `the search for the size of a full page lets go of the thread between the sizes it tries`() = runBlocking {
        val lines = Array(60) { line("One of the sixty lines of this song") }
        // Every line is measured once and set once, and lets go once for each.
        var pauses = 0
        typesetter().prepare(frame(*lines), screen = Size(1920f, 1080f), previousSize = null, breathe = { pauses++ })
        assertTrue(pauses > 2 * lines.size + 10, "Only $pauses pauses")
    }

    @Test
    fun `a row is read as its line is, whichever words it begins with`() {
        val text = List(12) { "שלום" }.joinToString(" ") + ", " + List(6) { "Hello" }.joinToString(" ") + " שלום"
        val rows = prepare(line(text), isRightToLeft = true).texts.map { it.layout }
        assertTrue(rows.any { it.layoutInput.text.startsWith("Hello") }, "No row begins with the words read the other way: ${rows.map { it.layoutInput.text.text }}")
        rows.forEach { assertEquals(ResolvedTextDirection.Rtl, it.getParagraphDirection(0), it.layoutInput.text.text) }
    }

    @Test
    fun `two pages of a song with no words look alike and two with other words do not`() {
        val typesetter = typesetter()
        fun prepare(vararg lines: AudienceFrame.Line, heading: String = "Verse 1") = runBlocking {
            val frame = frame().copy(areChordsShown = false, sections = listOf(AudienceFrame.Section(heading = heading, lines = lines.toList())))
            assertNotNull(typesetter.prepare(frame, screen = Size(1920f, 1080f), previousSize = null, breathe = {}))
        }
        assertTrue(prepare().looksLike(prepare(heading = "Verse 2")))
        assertTrue(prepare(line("One")).looksLike(prepare(line("One"))))
        assertFalse(prepare(line("One")).looksLike(prepare(line("Two"))))
        assertFalse(prepare(line("One")).looksLike(prepare(line("One"), heading = "Verse 2")))
        // One of them dimmed, as another section is played.
        val dimmed = prepare(line("One")).also { runBlocking { it.highlight.set(listOf(1)) } }
        assertFalse(prepare(line("One")).looksLike(dimmed))
    }

    private fun typesetter() = AudienceTypesetter(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr, cacheSize = 0), fontFamily = null, colors = AudienceColors(words = Color.White, dim = Color.Gray, accent = Color.Yellow, resting = 0.5f))

    private fun frame(vararg lines: AudienceFrame.Line, isRightToLeft: Boolean = false) =
        AudienceFrame(title = "Song", areChordsShown = true, isRightToLeft = isRightToLeft, accentColor = 0, sections = listOf(AudienceFrame.Section(lines = lines.toList())))

    private fun prepare(vararg lines: AudienceFrame.Line, isRightToLeft: Boolean = false) = runBlocking {
        assertNotNull(typesetter().prepare(frame(*lines, isRightToLeft = isRightToLeft), screen = Size(1920f, 1080f), previousSize = null, breathe = {}))
    }

    private fun line(text: String, vararg chords: Pair<Int, String>) = AudienceFrame.Line(text = text, chords = chords.map { (position, name) -> AudienceFrame.Chord(position, name) })
}
