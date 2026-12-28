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

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabChords
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class TabLayoutTest {

    init {
        registerComposeUiRuntime()
    }

    private val style = TextStyle(fontSize = 14.sp)
    private val monospaceStyle = style.copy(fontFamily = FontFamily.Monospace)
    private val styles = RunStyles(text = style, chord = style, monospaceText = monospaceStyle, monospaceChord = monospaceStyle)
    private val textMeasurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr)
    private val sections = prepareSongLyrics(song = ChordProParser.parse(SONG), shouldShowChords = true, labels = LABELS).sections
    private var readRuns = 0
    private val drawing = TabDrawing(PADDING) { lines ->
        readRuns++
        TabRows(lines, styles, textMeasurer, ChordNotation.STANDARD, isPreformatted = false)
    }

    /** What a layout of [sections] whose columns are all [width] wide hands on. */
    private fun rowsAt(width: Int, sections: List<RenderSection> = this.sections): SongRows {
        val pieces = sections.flatMapIndexed { section, rendered -> List((rendered as RenderSection.Lines).itemCount) { SongPiece(start = 0, end = 0, section = section, items = it..it) } }
        return SongRows(pieces = pieces, sections = sections, tabLayout = TabLayout(IntArray(pieces.size) { width + PADDING }, drawing))
    }

    private fun linesAt(width: Int) = rowsAt(width).tabLinesAt(TAB_PLACE).filter { it.isNotEmpty() }

    @Test
    fun `a run that fits is whole in its first slot and one that does not has a system in each`() {
        assertEquals(listOf((0..5).toSet()), linesAt(10_000))
        // As wide as the first system needs less a column, so that it is cut and the second one is not.
        val rows = TabRows(TAB.lines(), styles, textMeasurer, ChordNotation.STANDARD, isPreformatted = false)
        val cut = linesAt(rows.naturalWidth - rows.columnWidth.toInt() - 1)
        assertEquals((3..5).toSet(), cut.last())
        assertTrue(cut.dropLast(1).size > 1 && cut.dropLast(1).all { lines -> lines.all { it in 0..2 } }, cut.toString())
    }

    @Test
    fun `every line is in a slot at any width in the order of the run`() = (40..700 step 20).forEach { width ->
        assertEquals((0..5).toList(), linesAt(width).flatten().distinct(), "$width")
    }

    @Test
    fun `no line of a tab is looked for while a song is laid out and each run once when it is asked for`() {
        val placed = mutableListOf<SongRows>()
        lateinit var place: (SongRows) -> Unit
        val scene = ImageComposeScene(width = 1, height = 1) { place = rememberRowsWithSections(sections, systemNotes = emptyMap(), tabDrawing = drawing, onRowsPlaced = { placed += it.belowPadding(topPadding = 8) }) }
        scene.render()
        scene.close()
        (200..260).forEach { width -> place(rowsAt(width).copy(tabLayout = TabLayout(rowsAt(width).tabLayout.pieceWidths))) }
        // A layout that only gave the columns another width is the one before it.
        assertEquals(1, placed.toSet().size)
        assertEquals(0, readRuns)
        repeat(3) { assertEquals((0..5).toList(), placed.last().tabLinesAt(TAB_PLACE).flatten().distinct()) }
        assertEquals(1, readRuns)
    }

    @Test
    fun `the chords on a page of a long tab are read in proportion to it`() = assertTakesTimeInProportion(
        wholeSize = 4096,
        inputOf = { size ->
            val tab = List(size) { "  Am      C\ne|-0---0-|-0---0-|\nB|-1---1-|-1---1-|" }.joinToString("\n")
            rowsAt(width = 60, sections = prepareSongLyrics(song = ChordProParser.parse("{start_of_tab}\n$tab\n{end_of_tab}"), shouldShowChords = true, labels = LABELS).sections)
        },
    ) { rows ->
        // A new layout each time, since one keeps what it was asked.
        val lines = rows.copy(tabLayout = TabLayout(rows.tabLayout.pieceWidths, drawing)).tabLinesAt(TAB_PLACE)
        val run = ((rows.sections.first() as RenderSection.Lines).sectionItems.first() as SectionItem.RunSlot).run.map { it.monospaceText.orEmpty() }
        ChordProTabChords.rowsOf(run, ChordNotation.STANDARD, shownLines = lines.drop(lines.size / 2).flatten().toSet())
    }

    private companion object {
        const val PADDING = 24
        val TAB_PLACE = GridLinePlace(section = 0, item = 0)
        const val TAB = "  Am        C         G\ne|-0---0---|-0---0---|-3---3---|\nB|-1---1---|-1---1---|-0---0---|\n  D\ne|-2---|\nB|-3---|"
        const val SONG = "{start_of_tab}\n$TAB\n{end_of_tab}\n\n{start_of_abc}\nX:1\nK:G\n\"G\"GABc|\n{end_of_abc}"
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
