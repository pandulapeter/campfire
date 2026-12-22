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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which written line each line of lyrics on the page is, as a stroke drawn on it is written above that one. */
class DrawnLinesTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus",
        solo = "Solo", outro = "Outro", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
    )

    /** Every line of lyrics on the page of [text], in order, with the written line it is known as. */
    private fun linesOf(text: String, shouldShowChords: Boolean = true, readerText: String = text): List<Pair<String, Int?>> {
        val drawing = SongDrawing(text, readerText)
        return prepareSongLyrics(ChordProParser.parse(readerText), shouldShowChords, labels).sections.filterIsInstance<RenderSection.Lines>().flatMap { section ->
            val written = drawing.writtenLinesOf(section)
            section.sectionItems.mapIndexedNotNull { index, item -> ((item as? SectionItem.Line)?.line as? ChordProLine.Lyrics)?.let { it.text to written[index] } }
        }
    }

    /** Each written line of [text] holding only the words of one on the page, checked against [linesOf]. */
    private fun assertFound(text: String, shouldShowChords: Boolean = true, readerText: String = text) = linesOf(text, shouldShowChords, readerText).also { lines ->
        lines.forEach { (words, line) -> assertEquals(words, line?.let { text.lines()[it].replace(Regex("\\[[^]]*]"), "") }) }
    }

    @Test
    fun `the lines of a section cut by a comment - a break - and a key change are each their own`() {
        val lines = assertFound("{title: Song}\n{key: C}\n\n{sov}\n[C]One\n{c: Softly}\nTwo\n{transpose: 2}\nThree\n{column_break}\nFour\n{eov}\n\nFive")
        assertEquals(listOf(4, 6, 8, 10, 13), lines.map { it.second })
    }

    @Test
    fun `equal lines are told apart by their order also around lines the lyrics alone leave out`() {
        val text = "{sov}\n[C]La\n[G] [C]\nLa\n\nLa\n{eov}\n\n{sov}\nLa\nLa\n{eov}"
        assertEquals(listOf(1, 3, 5, 9, 10), assertFound(text, shouldShowChords = false).map { it.second })
        assertEquals(listOf(1, 3, 5, 9, 10), linesOf(text).filter { it.first == "La" }.map { it.second })
    }

    @Test
    fun `a recalled chorus is the lines of the chorus`() {
        val text = "{soc}\nOne\nTwo\n{eoc}\n\nVerse\n\n{chorus}\n\n{soc}\nThree\n{eoc}\n\n{chorus}"
        assertEquals(listOf("One" to 1, "Two" to 2, "Verse" to 5, "One" to 1, "Two" to 2, "Three" to 10, "Three" to 10), linesOf(text))
    }

    @Test
    fun `lines beside a part written for another instrument keep their place in the file`() {
        val text = "{start_of_verse-ukulele}\nFor ukulele\n{end_of_verse-ukulele}\n\n{sov}\nFor all\n{eov}"
        assertEquals(listOf("For all" to 5), linesOf(text, readerText = ChordProConditionals.resolved(text, listOf("guitar"))))
    }

    @Test
    fun `lines around a tab in a section are found on both sides of it`() {
        assertEquals(listOf(1, 5), assertFound("{sov}\nOne\n{sot}\ne|---0---|\n{eot}\nTwo\n{eov}").map { it.second })
    }
}
