/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LayoutBudgetTest {

    @Test
    fun `a song within the budget is left alone`() {
        val sections = List(20) { section(lines = 40) }

        val (fitting, isCut) = LayoutBudget.fit(sections)

        assertSame(sections, fitting)
        assertFalse(isCut)
    }

    @Test
    fun `a songbook stops at the end of the last section that fits`() {
        val sections = List(100) { section(lines = 40) }

        val (fitting, isCut) = LayoutBudget.fit(sections)

        assertEquals(LayoutBudget.MAX_LINES / 40, fitting.size)
        assertEquals(sections.take(fitting.size), fitting)
        assertTrue(isCut)
    }

    @Test
    fun `a file with no blank line is cut inside its one section`() {
        val (fitting, isCut) = LayoutBudget.fit(listOf(section(lines = 60_000)))

        assertEquals(LayoutBudget.MAX_LINES, (fitting.single() as RenderSection.Lines).lines.size)
        assertTrue(isCut)
    }

    @Test
    fun `a first section whose first line does not fit is left out whole`() {
        val (fitting, isCut) = LayoutBudget.fit(listOf(section(lines = 1, line = "word ".repeat(LayoutBudget.MAX_CHARACTERS))))

        assertEquals(emptyList(), fitting)
        assertTrue(isCut)
    }

    @Test
    fun `long lines are counted by their characters`() {
        val (fitting, isCut) = LayoutBudget.fit(List(10) { section(lines = 10, lineLength = 5_000) })

        assertEquals(LayoutBudget.MAX_CHARACTERS / 50_000, fitting.size)
        assertTrue(isCut)
    }

    @Test
    fun `comments count too`() {
        val comment = RenderSection.Comment(text = "x".repeat(LayoutBudget.MAX_CHARACTERS), style = CommentStyle.PLAIN)

        val (fitting, isCut) = LayoutBudget.fit(listOf(section(lines = 1), comment))

        assertEquals(1, fitting.size)
        assertTrue(isCut)
    }

    @Test
    fun `a word too long to break is not laid out while a long spaced line is`() {
        val word = "x".repeat(LayoutBudget.MAX_UNBROKEN_CHARACTERS + 1)
        val spaced = section(lines = 1, line = "word ".repeat(LayoutBudget.MAX_UNBROKEN_CHARACTERS / 2))

        assertFalse(LayoutBudget.fit(listOf(spaced)).second)
        assertEquals(listOf(spaced) to true, LayoutBudget.fit(listOf(spaced, section(lines = 1, line = word))))
        assertEquals(emptyList<RenderSection>() to true, LayoutBudget.fit(listOf(section(lines = 2, line = word))))
    }

    @Test
    fun `a song fits whole up to the lines and the characters of the budget`() {
        assertTrue(LayoutBudget.fits(songOf("la\n".repeat(LayoutBudget.MAX_LINES))))
        assertFalse(LayoutBudget.fits(songOf("la\n".repeat(LayoutBudget.MAX_LINES + 1))))
        assertTrue(LayoutBudget.fits(songOf("la ".repeat(LayoutBudget.MAX_CHARACTERS / 3 - 1))))
        assertFalse(LayoutBudget.fits(songOf("la ".repeat(LayoutBudget.MAX_CHARACTERS / 3 + 2))))
    }

    @Test
    fun `a song of comments or with a word too long to break does not fit`() {
        assertFalse(LayoutBudget.fits(songOf("{comment: Softly}\n".repeat(LayoutBudget.MAX_LINES + 1))))
        assertFalse(LayoutBudget.fits(songOf("x".repeat(LayoutBudget.MAX_UNBROKEN_CHARACTERS + 1))))
        assertFalse(LayoutBudget.fits(songOf("{comment: ${"x".repeat(LayoutBudget.MAX_UNBROKEN_CHARACTERS + 1)}}")))
    }

    @Test
    fun `a large drawing is shown once but not a thousand times`() {
        val group = """<g id="b">${"<path d='M0 0h1v1'/>".repeat(48)}</g>"""
        val drawing = """<svg width="9" height="9">$group${"<use href='#b'/>".repeat(90)}</svg>"""
        listOf("{image: id=x}\n", "{image: id=x}\n\n", "<img id=x/>\n", "<img id=x/>").forEach { use ->
            val songs = listOf(1, 1_000).map { songOf("{start_of_svg: id=x}\n$drawing\n{end_of_svg}\n\n" + use.repeat(it)) }
            assertEquals(listOf(true, false), songs.map(LayoutBudget::fits), use)
            assertEquals(listOf(false, true), songs.map { prepareSongLyrics(it, shouldShowChords = true, labels = LABELS).isCut }, use)
        }
    }

    private fun songOf(text: String) = ChordProParser.parse(text)

    private fun section(lines: Int, lineLength: Int = 10, line: String = "x".repeat(lineLength)) = RenderSection.Lines(
        header = null,
        foldKey = "verse#1",
        parts = listOf(SectionPart.Lines(List(lines) { ChordProLine.Lyrics(text = line, chords = emptyList()) })),
        isOnCard = false,
    )

    private companion object {
        val LABELS = DefaultSectionLabels(
            verse = "Verse",
            chorus = "Chorus",
            bridge = "Bridge",
            tab = "Tab",
            grid = "Grid",
            intro = "Intro",
            preChorus = "Pre-chorus",
            solo = "Solo",
            outro = "Outro",
            abc = "ABC",
            lilyPond = "LilyPond",
            svg = "SVG",
        )
    }
}
