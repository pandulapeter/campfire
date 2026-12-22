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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every character is half as wide as the text is large here, a blank too. */
internal class FitAudiencePageTest {

    @Test
    fun `a short verse is as large as text gets and no larger`() {
        val layout = fit(page(verse("Short", "Lines")))
        assertEquals(LARGEST, layout.size)
        assertEquals(1, layout.columns.size)
    }

    @Test
    fun `everything on the page is on the screen however much of it there is`() {
        listOf(1, 3, 8, 20, 40).forEach { count ->
            val page = page(*Array(count) { verse("The first line of a verse", "a second, which is a little longer", "a third", "and the last line of it") })
            val layout = fit(page)
            assertInside(layout)
            assertEquals(page.sections.indices.flatMap { section -> (0..3).map { section to it } }, layout.shownLines())
        }
    }

    @Test
    fun `one line too long for the screen is broken rather than the page set small for it`() {
        val short = fit(page(verse("A line", "Another", "A third")))
        val long = fit(page(verse("A line", "Another", "One that goes on and on and on, past the edge of any screen it could be set on this large")))
        assertEquals(short.size, long.size)
        assertTrue(long.columns.single().rows.count { it.line == 2 } > 1)
        assertInside(long)
    }

    @Test
    fun `a page written in paragraphs is broken rather than tiny`() {
        val paragraph = List(60) { "word" }.joinToString(" ")
        val layout = fit(page(verse(paragraph, paragraph)))
        assertTrue(layout.size > LARGEST / 3)
        assertInside(layout)
    }

    @Test
    fun `several verses are set side by side on a wide screen each of them whole`() {
        val layout = fit(page(*Array(6) { verse("Four words a line", "Four words a line", "Four words a line", "Four words a line") }))
        assertTrue(layout.columns.size > 1)
        layout.columns.forEach { column -> assertEquals(0, column.rows.first { it.line != null }.line) }
        layout.columns.zip(layout.columns.drop(1)).forEach { (column, next) -> assertTrue(column.left + column.width < next.left) }
    }

    @Test
    fun `a heading is never at the end of a column and a cut verse has two lines on either side`() {
        (4..12).forEach { lines ->
            val layout = fit(page(verse(*Array(lines) { "A line of this long verse" }), verse(*Array(lines + 3) { "A line of the other" })))
            layout.columns.forEach { column ->
                assertNotNull(column.rows.last().line)
                column.rows.groupBy { it.section }.values.forEach { rows -> assertTrue(rows.mapNotNull { it.line }.distinct().size >= 2) }
            }
        }
    }

    @Test
    fun `the next page of a song keeps its size where it nearly fits and not where it does not`() {
        val page = page(verse(*Array(9) { "A line of the song" }))
        val best = fit(page).size
        assertEquals(best * 0.95f, fit(page, previousSize = best * 0.95f).size)
        assertEquals(best, fit(page, previousSize = best * 0.5f).size)
        assertEquals(best, fit(page, previousSize = best * 1.5f).size)
    }

    @Test
    fun `chords take room over the lines that have them`() {
        val words = fit(page(verse(*Array(8) { "A line of the song" }))).size
        val chords = fit(page(verse(*Array(8) { "A line of the song" }, hasChords = true))).size
        assertTrue(chords < words)
    }

    @Test
    fun `a long page is all there in the smallest of windows`() {
        val page = page(*Array(8) { verse(*Array(6) { "A line of a verse that goes on for longer than a small window is wide" }, hasChords = true) })
        listOf(150f to 100f, 300f to 180f, 850f to 100f, 100f to 850f).forEach { (width, height) ->
            val layout = assertNotNull(fitAudiencePage(page, width = width, height = height, largest = height * 0.1f), "Nothing at $width x $height")
            assertTrue(layout.width * layout.size <= width + 0.5f && layout.height * layout.size <= height + 0.5f)
            assertEquals(page.sections.indices.flatMap { section -> (0..5).map { section to it } }, layout.shownLines())
        }
    }

    @Test
    fun `a screen with no room shows nothing`() = assertNull(fitAudiencePage(page(verse("Words")), width = 0f, height = 0f, largest = 1f))

    private fun fit(page: MeasuredPage, previousSize: Float? = null) = assertNotNull(fitAudiencePage(page, WIDTH, HEIGHT, LARGEST, previousSize))

    private fun assertInside(layout: AudienceLayout) {
        assertTrue(layout.width * layout.size <= WIDTH + 0.5f)
        assertTrue(layout.height * layout.size <= HEIGHT + 0.5f)
        layout.columns.forEach { column -> column.rows.forEach { row -> assertTrue(row.left + row.width <= column.width + 0.001f) } }
    }

    private fun AudienceLayout.shownLines() = columns.flatMap { it.rows }.mapNotNull { row -> row.line?.let { row.section to it } }.distinct()

    private companion object {
        const val WIDTH = 1728f
        const val HEIGHT = 972f
        const val LARGEST = 113f

        fun page(vararg sections: MeasuredPage.MeasuredSection) = MeasuredPage(sections.toList())

        fun verse(vararg lines: String, hasChords: Boolean = false) = MeasuredPage.MeasuredSection(
            heading = measured("Verse", AudienceRowStyle.HEADING, false),
            lines = lines.map { measured(it, AudienceRowStyle.LYRICS, hasChords) },
        )
    }
}

/** [text] measured with every character half as wide as the text is large. */
internal fun measured(text: String, style: AudienceRowStyle = AudienceRowStyle.LYRICS, hasChords: Boolean = false): MeasuredPage.MeasuredLine {
    val runs = unbreakableRunsOf(text)
    return MeasuredPage.MeasuredLine(
        style = style,
        words = runs.mapIndexed { index, run ->
            MeasuredPage.MeasuredWord(
                start = run.first,
                end = run.last + 1,
                width = (run.last + 1 - run.first) * 0.5f * style.scale,
                space = if (runs.getOrNull(index + 1)?.first?.let { it > run.last + 1 } == true) 0.5f * style.scale else 0f,
                hasChord = hasChords && index == 0,
                endsPhrase = text.endsPhrase(run),
            )
        },
    )
}
