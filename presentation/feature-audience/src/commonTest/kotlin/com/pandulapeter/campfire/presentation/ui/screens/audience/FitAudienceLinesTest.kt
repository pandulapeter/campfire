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

import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceMode
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.audience.parts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every character is half as wide as the text is large here, a blank too. */
internal class FitAudienceLinesTest {

    @Test
    fun `at any place of the song the line sung and the two after it are on the screen`() {
        listOf(false, true).forEach { hasChords ->
            val page = MeasuredPage(List(4) { verse("A line of the song", "another, which is somewhat longer than it", "a third", hasChords = hasChords) })
            val lines = linesOf(page)
            assertEquals(12, lines.size)
            val windows = AudienceLineWindows(lines, HEIGHT, announced = 0.4f)
            lines.indices.forEach { sung ->
                val shown = windows.shownWhile(sung)
                assertTrue(shown.last >= minOf(sung + 2, lines.lastIndex))
                assertTrue(lines[shown.last].bottom - lines[sung].top <= HEIGHT)
            }
        }
    }

    @Test
    fun `the lines are larger than the page they are of`() {
        val page = MeasuredPage(List(4) { verse("A line of the song", "another, which is somewhat longer", "a third", "and the last of them") })
        assertTrue(assertNotNull(fitAudienceLines(page, WIDTH, HEIGHT, LARGEST)).size > 1.5f * assertNotNull(fitAudiencePage(page, WIDTH, HEIGHT, LARGEST)).size)
    }

    @Test
    fun `a line keeps the name of its section and its chords and all its rows with it`() {
        val page = MeasuredPage(listOf(verse("One", "Two"), verse("Three")))
        val layout = assertNotNull(fitAudienceLines(page, WIDTH, HEIGHT, LARGEST))
        val lines = layout.lineSpansOf(page)
        assertEquals(listOf(0 to 0, 0 to 1, 1 to 0), lines.map { it.section to it.line })
        assertEquals(0f, lines.first().top)
        assertEquals(layout.columns.single().rows.last { it.line == null }.top, lines.last().top)
        assertEquals(layout.height, lines.last().bottom, absoluteTolerance = 0.01f)
    }

    @Test
    fun `the last line shown is only announced and the ones before it are not`() {
        val lines = List(6) { AudienceLineSpan(section = 0, line = it, top = it * 10f, bottom = it * 10f + 10f) }
        val windows = AudienceLineWindows(lines, height = 40f, announced = 0.4f)
        assertEquals(1..4, windows.shownWhile(1))
        assertEquals(0f, windows.alphaOf(line = 0, sung = 1))
        (1..3).forEach { assertEquals(1f, windows.alphaOf(line = it, sung = 1)) }
        assertEquals(0.4f, windows.alphaOf(line = 4, sung = 1))
        assertEquals(1f, windows.alphaOf(line = 5, sung = 4))
    }

    @Test
    fun `a line on the screen is moved to and any other is turned to`() {
        val lines = List(12) { AudienceLineSpan(section = it / 6, line = it % 6, top = it * 10f, bottom = it * 10f + 10f) }
        val song = PreparedAudienceLines(textSize = 10f, width = 100f, lines = lines, texts = lines.map { emptyList() }, height = 30f, announced = 0.4f)
        val sheet = AudienceLinesSheet(song = song, sung = song.indexOf(section = 0, line = 4))
        assertTrue(sheet.leadsTo(song.indexOf(section = 0, line = 5)))
        assertTrue(sheet.leadsTo(song.indexOf(section = 1, line = 0)))
        assertFalse(sheet.leadsTo(song.indexOf(section = 0, line = 3)))
        assertFalse(sheet.leadsTo(song.indexOf(section = 1, line = 5)))
    }

    @Test
    fun `the parts of a song share the size of the smallest but for one much longer than the rest`() {
        assertEquals(80f, sharedPartSizeOf(listOf(100f, 80f, 90f)))
        assertEquals(80f, sharedPartSizeOf(listOf(100f, 80f, 20f)))
        assertNull(sharedPartSizeOf(emptyList()))
    }

    @Test
    fun `sections that go on with the one before are one part with it`() {
        val sections = listOf(false, true, false, false, true).map { AudienceFrame.Section(isContinued = it) }
        val frame = AudienceFrame(mode = AudienceMode.LYRICS, title = "Song", view = AudienceView.SECTION, accentColor = 0, sections = sections)
        assertEquals(listOf(0..1, 2..2, 3..4), frame.parts)
    }

    private fun linesOf(page: MeasuredPage): List<AudienceLineSpan> {
        val layout = assertNotNull(fitAudienceLines(page, WIDTH, HEIGHT, LARGEST))
        assertTrue(layout.width * layout.size <= WIDTH + 0.5f)
        return layout.lineSpansOf(page).map { AudienceLineSpan(it.section, it.line, top = it.top * layout.size, bottom = it.bottom * layout.size) }
    }

    private companion object {
        const val WIDTH = 1728f
        const val HEIGHT = 972f
        const val LARGEST = 180f

        fun verse(vararg lines: String, hasChords: Boolean = false) = MeasuredPage.MeasuredSection(
            heading = measured("Verse", AudienceRowStyle.HEADING, false),
            lines = lines.map { measured(it, AudienceRowStyle.LYRICS, hasChords) },
        )

        fun measured(text: String, style: AudienceRowStyle, hasChords: Boolean): MeasuredPage.MeasuredLine {
            var start = 0
            val words = text.split(" ")
            return MeasuredPage.MeasuredLine(
                style = style,
                words = words.mapIndexed { index, word ->
                    MeasuredPage.MeasuredWord(start = start, end = start + word.length, width = word.length / 2f, space = if (index < words.lastIndex) 0.5f else 0f, hasChord = hasChords && index == 0)
                        .also { start += word.length + 1 }
                },
            )
        }
    }
}
