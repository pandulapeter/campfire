/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.data.model.preferences.AudienceSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.playing.ShapeNames
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.buildSongLyrics
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.GridLinePlace
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.TunePlaces
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class AudienceFrameSourceTest {

    private val songRenderer = testSongRenderer()
    private val frames = AudienceFrameSource(songRenderer)

    @Test
    fun `the words are shown without the chords however the performer reads them`() {
        listOf(true, false).forEach { performerHasChords ->
            assertEquals(
                listOf(
                    AudienceFrame.Section(heading = "Intro"),
                    section("Verse", "First line", "Second line"),
                    section("Chorus", "Sing along"),
                    AudienceFrame.Section(heading = "Solo"),
                    section("Verse", "Third line"),
                ),
                frameOf(SONG, performerHasChords, areChordsShown = false).sections,
            )
        }
    }

    @Test
    fun `an intro and an outro with nothing to sing are named on the page of the words beside them`() {
        val text = "{start_of_intro}\n{start_of_grid}\n| G . | Am . |\n{end_of_grid}\n{end_of_intro}\n\n{start_of_verse}\n[G]Some words\n{end_of_verse}\n\n{start_of_outro}\n[G] [Am]\n{end_of_outro}"
        listOf(true, false).forEach { performerHasChords ->
            assertEquals(
                listOf(AudienceFrame.Section(heading = "Intro"), section("Verse", "Some words"), AudienceFrame.Section(heading = "Outro")),
                frameOf(text, performerHasChords, areChordsShown = false).sections,
            )
        }
    }

    @Test
    fun `what the performer drew on a line is not shown to the audience`() {
        val mark = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"3\" path=\"0 -40 12 3 -2 42\"}"
        listOf(false, true).forEach { areChordsShown ->
            val plain = frameOf("{start_of_verse}\n[G]Some words\n{end_of_verse}", performerHasChords = true, areChordsShown = areChordsShown)
            assertEquals(plain, frameOf("{start_of_verse}\n$mark\n[G]Some words\n{end_of_verse}", performerHasChords = true, areChordsShown = areChordsShown))
        }
    }

    @Test
    fun `a page without words names what is played on it`() {
        val sections = frameOf("{start_of_verse: Intro}\n[Am] [G]\n{end_of_verse}\n{start_of_verse: Solo}\n[C] [D]\n{end_of_verse}", true, areChordsShown = false).sections
        assertEquals(listOf(AudienceFrame.Section(heading = "Intro"), AudienceFrame.Section(heading = "Solo")), sections)
    }

    @Test
    fun `with the names of the sections left out their words stay and a section that is only its name goes`() {
        val look = AudienceLook(settings = AudienceSettings(areSectionNamesShown = false))
        assertEquals(
            listOf(section(null, "First line", "Second line"), section(null, "Sing along"), section(null, "Third line")),
            frameOf(inputsOf(SONG, true), areChordsShown = false, look).sections,
        )
        val named = frameOf(inputsOf(SONG, true), areChordsShown = true).sections
        assertEquals(named.map { it.copy(heading = null) }, frameOf(inputsOf(SONG, true), areChordsShown = true, look).sections)
    }

    @Test
    fun `sections with nothing to sing are left out by themselves while the others stay named and the band keeps its chords`() {
        val look = AudienceLook(settings = AudienceSettings(areWordlessSectionsShown = false))
        assertEquals(
            listOf(section("Verse", "First line", "Second line"), section("Chorus", "Sing along"), section("Verse", "Third line")),
            frameOf(inputsOf(SONG, true), areChordsShown = false, look).sections,
        )
        assertEquals(frameOf(inputsOf(SONG, true), areChordsShown = true).sections, frameOf(inputsOf(SONG, true), areChordsShown = true, look).sections)
    }

    @Test
    fun `a page left with nothing to sing has no section and still says which song it is`() {
        val solo = inputsOf("{start_of_verse: Solo}\n[C] [D]\n{end_of_verse}", true)
        listOf(AudienceLook(settings = AudienceSettings(areSectionNamesShown = false)), AudienceLook(settings = AudienceSettings(areWordlessSectionsShown = false)), AudienceLook(settings = AudienceSettings(areSectionNamesShown = false, isTitleShown = false))).forEach { look ->
            val frame = frameOf(solo, areChordsShown = false, look)
            assertEquals(emptyList(), frame.sections)
            assertEquals("Song", frame.title)
        }
    }

    @Test
    fun `the title is over the first page unless it is left out`() = listOf(false, true).forEach { areChordsShown ->
        assertTrue(frameOf(inputsOf(SONG, true), areChordsShown, isFirstPage = true).isFirstPage)
        assertFalse(frameOf(inputsOf(SONG, true), areChordsShown, AudienceLook(settings = AudienceSettings(isTitleShown = false)), isFirstPage = true).isFirstPage)
    }

    @Test
    fun `a band sees every chord line and grid whether or not the performer has the chords on`() {
        val expected = listOf(
            listOf("| Am · | F |"),
            listOf("First line", "Am   G", "Second line"),
            listOf("Sing along"),
            listOf("C   D", "Softly"),
            listOf("Third line"),
            listOf("E   E7"),
        )
        listOf(true, false).forEach { performerHasChords ->
            assertEquals(expected, frameOf(SONG, performerHasChords, areChordsShown = true).sections.map { section -> section.lines.map { it.text } })
        }
    }

    @Test
    fun `a page that ends in the middle of a section has its lines there under its heading on both`() {
        val first = frameOf(SONG, performerHasChords = false, areChordsShown = false) { shownOf(it, "Verse", 0..0) }
        val second = frameOf(SONG, performerHasChords = false, areChordsShown = false) { shownOf(it, "Verse", 1..1) }
        assertEquals(listOf(section("Verse", "First line")), first.sections)
        assertEquals(listOf(section("Verse", "Second line")), second.sections)
    }

    @Test
    fun `the notice of a song cut short is the performer’s alone and moves nothing of the song to another page`() {
        val inputs = inputsOf("One\n\n{comment: Slowly}\n\nTwo", performerHasChords = true)
        val sections = buildSongLyrics(songRenderer, inputs, searchesShapes = false).sections + RenderSection.Comment("Too long", CommentStyle.PLAIN, isCutNotice = true)
        fun textsOf(shown: List<ShownItems>, areChordsShown: Boolean): List<String> {
            val source = AudienceSource("Song", artist = "", inputs, sections, shown, isRightToLeft = false, isFirstPage = false, playedSection = null)
            return textsOf(frames.frameOf(source, AudienceLook().let { it.copy(settings = it.settings.copy(areChordsShown = areChordsShown)) }))
        }
        assertEquals(listOf("One", "Slowly"), textsOf(everything(sections).take(2), areChordsShown = true))
        assertEquals(listOf("Two"), textsOf(everything(sections).drop(2), areChordsShown = true))
        assertEquals(listOf("Two"), textsOf(everything(sections).drop(2), areChordsShown = false))
    }

    @Test
    fun `a line of chords is on the page of the line it leads into`() {
        val first = frameOf(SONG, performerHasChords = false, areChordsShown = true) { shownOf(it, "Verse", 0..0) }
        val second = frameOf(SONG, performerHasChords = false, areChordsShown = true) { shownOf(it, "Verse", 1..1) }
        assertEquals(listOf("First line"), first.sections.last().lines.map { it.text })
        assertEquals(listOf("Am   G", "Second line"), second.sections.single().lines.map { it.text })
    }

    @Test
    fun `the lines on either side of a chord diagram are shown whether or not the performer’s page has it`() {
        val text = "{start_of_verse}\n[G]Line one\n{chord: G}\n[C]Line two\n{end_of_verse}"
        listOf(true to ChordTuning.GUITAR, true to null, false to ChordTuning.GUITAR).forEach { (performerHasChords, tuning) ->
            val inputs = inputsOf(text, performerHasChords).copy(chordTuning = tuning)
            listOf(false, true).forEach { areChordsShown ->
                assertEquals(listOf("Line one", "Line two"), frameOf(inputs, areChordsShown).sections.flatMap { section -> section.lines.map { it.text } })
            }
        }
        val inputs = inputsOf(text, performerHasChords = true).copy(chordTuning = ChordTuning.GUITAR)
        val afterDiagram = frameOf(inputs, areChordsShown = true) { sections -> listOf(ShownItems(sections.lastIndex, 0..0)) }
        assertEquals(listOf("Line two"), afterDiagram.sections.flatMap { section -> section.lines.map { it.text } })
    }

    @Test
    fun `the band’s chords are transposed and named by what sounds above the performer’s capo`() {
        val inputs = inputsOf("{key: G}\n{capo: 2}\n{start_of_verse}\n[G]Some [C]words\n{end_of_verse}", performerHasChords = true)
            .copy(transposition = 2, shapeNames = ShapeNames(capo = 2, shapesKey = "G", soundingKey = "A", inferredChordsKey = null))
        assertEquals(listOf(AudienceFrame.Chord(0, "A"), AudienceFrame.Chord(5, "D")), frameOf(inputs, areChordsShown = true).sections.single().lines.single().chords)
    }

    @Test
    fun `the blanks a file spaces its chords by are closed up under them`() {
        val line = frameOf("{start_of_verse}\n  A[Am]maz    ing   [F]<b>grace   now</b>  [G]\n{end_of_verse}", true, areChordsShown = true).sections.single().lines.single()
        assertEquals("Amaz ing grace now", line.text)
        assertEquals(listOf(1 to "Am", 9 to "F", 18 to "G"), line.chords.map { it.position to it.name })
        assertEquals(listOf(AudienceFrame.Formatting(start = 9, end = 18, style = AudienceFrame.Formatting.Style.BOLD)), line.formatting)
    }

    @Test
    fun `a section no heading names has none`() = assertNull(frameOf("Just words", true, areChordsShown = false).sections.single().heading)

    @Test
    fun `stanzas parted by a blank line in one section stay apart under one heading`() = assertEquals(
        listOf(section("Verse", "One", "Two"), section(null, "Three")),
        frameOf("{start_of_verse}\nOne\nTwo\n\nThree\n{end_of_verse}", true, areChordsShown = false).sections,
    )

    @Test
    fun `the section played stands out with every stanza of it whichever of the two has the chords`() {
        val text = "{start_of_intro}\n{start_of_grid}\n| G . | Am . |\n{end_of_grid}\n{end_of_intro}\n\n[G] [C]\n\n{start_of_verse}\n[G]One\n\nTwo\n{end_of_verse}\n\n{start_of_chorus}\n[C]Three\n{end_of_chorus}"
        listOf(true, false).forEach { performerHasChords ->
            listOf(false, true).forEach { areChordsShown ->
                mapOf("Intro" to listOf("Intro"), "Verse" to listOf("One", "Two"), "Chorus" to listOf("Three")).forEach { (header, expected) ->
                    val frame = frameOf(inputsOf(text, performerHasChords), areChordsShown, playedSectionOf = { it.indexOfSection(header) })
                    val shown = frame.playedSections.map(frame.sections::get)
                    if (header == "Intro") {
                        assertEquals(expected, shown.map { it.heading })
                    } else {
                        assertEquals(expected, shown.flatMap { section -> section.lines.map { it.text } })
                    }
                }
            }
        }
    }

    @Test
    fun `nothing stands out while nothing is played or what is played is not on the page`() {
        assertEquals(emptyList(), frameOf(SONG, performerHasChords = true, areChordsShown = false).playedSections)
        val onFirstPage = frameOf(inputsOf(SONG, true), areChordsShown = false, playedSectionOf = { it.indexOfSection("Chorus") }) { shownOf(it, "Verse", 0..0) }
        assertEquals(emptyList(), onFirstPage.playedSections)
        val leftOut = AudienceLook(settings = AudienceSettings(areWordlessSectionsShown = false))
        assertEquals(emptyList(), frameOf(inputsOf(SONG, true), areChordsShown = false, leftOut, playedSectionOf = { it.indexOfSection("Solo") }).playedSections)
    }

    @Test
    fun `tablature with no chords written over it is left to the player who reads it`() = assertEquals(
        listOf(section("Verse", "Words")),
        frameOf("{start_of_verse}\nWords\n{start_of_tab}\ne|--1--|\nB|--1--|\n{end_of_tab}\n{end_of_verse}", true, areChordsShown = true).sections,
    )

    @Test
    fun `the chords over a tab and a tune are a grid for the band alone`() {
        val tab = "{start_of_tab: Riff}\n  Am    C\ne|-0---|-0---|\nB|-1---|-1---|\n\n  G\ne|-3---|-3---|\nB|-0---|-0---|\n{end_of_tab}\n\n$TUNE"
        listOf(true, false).forEach { performerHasChords ->
            val shown = frameOf(tab, performerHasChords, areChordsShown = true)
            assertEquals(listOf(listOf("| Am | C |", "| G | % |"), listOf("| G | D7 |", "| C | % |")), shown.sections.map { section -> section.lines.map { it.text } })
            assertTrue(shown.sections.flatMap { it.lines }.all { it.kind == AudienceFrame.LineKind.CHORDS })
            assertTrue(frameOf(tab, performerHasChords, areChordsShown = false).sections.all { it.lines.isEmpty() })
        }
    }

    @Test
    fun `the chords of a tab and a tune are transposed as the page is`() {
        val inputs = inputsOf("{key: G}\n{start_of_tab}\n  G\ne|-3---|\n{end_of_tab}\n\n$TUNE", performerHasChords = true).copy(transposition = 2)
        assertEquals(listOf("| A |", "| A | E7 |", "| D | % |"), textsOf(frameOf(inputs, areChordsShown = true)))
    }

    @Test
    fun `a tune whose very grid is on the page is not written twice`() {
        val grid = "{start_of_grid}\n| G | D7 |\n| C | % |\n{end_of_grid}\n\n"
        assertEquals(listOf("| G | D7 |", "| C | % |"), textsOf(frameOf(grid + TUNE, true, areChordsShown = true)))
        assertEquals(listOf("| G | D7 |", "| C | G |", "| G | D7 |", "| C | % |"), textsOf(frameOf(grid.replace("%", "G") + TUNE, true, areChordsShown = true)))
    }

    @Test
    fun `a page that ends in the middle of a tune has the chords of its own staves`() {
        val inputs = inputsOf(TUNE, performerHasChords = true)
        val sections = buildSongLyrics(songRenderer, inputs, searchesShapes = false).sections
        val tune = ((sections.single() as RenderSection.Lines).sectionItems.first() as SectionItem.RunSlot).tune!!.text
        val notes = mapOf(tune.indexOf("GABc") to GridLinePlace(0, 0), tune.indexOf("d4") to GridLinePlace(0, 0), tune.indexOf("c4") to GridLinePlace(0, 1), tune.indexOf("e4") to GridLinePlace(0, 1))
        val tunes = mapOf(tune.trim() to TunePlaces(first = GridLinePlace(0, 0), notes = notes))
        fun pageOf(items: IntRange) = textsOf(
            frames.frameOf(
                source = AudienceSource("Song", "", inputs, sections, listOf(ShownItems(0, items)), isRightToLeft = false, isFirstPage = false, tunes = tunes),
                look = AudienceLook(settings = AudienceSettings(areChordsShown = true)),
            ),
        )
        assertEquals(listOf("| G | D7 |"), pageOf(0..0))
        assertEquals(listOf("| C | % |"), pageOf(1..1))
    }

    @Test
    fun `a page that ends in the middle of a tab has the chords of its own systems`() {
        val tab = "{start_of_tab}\n  Am\ne|-0---|\n  C\ne|-0---|\n        G\ne|-0---|-3---|\n{end_of_tab}"
        val sections = sectionsOf(tab)
        val run = (sections.single() as RenderSection.Lines).sectionItems.first() as SectionItem.RunSlot
        fun pageOf(items: IntRange) = pageOf(tab, listOf(ShownItems(0, items)), tabLines = mapOf(run.runFoldKey to listOf(setOf(0, 1), setOf(2, 3), setOf(4, 5))))
        assertEquals(listOf("| Am |", "| C |"), pageOf(0..1))
        assertEquals(listOf("| · | G |"), pageOf(2..2))
    }

    private fun sectionsOf(text: String) = buildSongLyrics(songRenderer, inputsOf(text, performerHasChords = true), searchesShapes = false).sections

    /** The chords on the page of [text] that holds [shown]. */
    private fun pageOf(text: String, shown: List<ShownItems>, tabLines: Map<String, List<Set<Int>>>) = textsOf(
        frames.frameOf(
            source = AudienceSource("Song", "", inputsOf(text, performerHasChords = true), sectionsOf(text), shown, isRightToLeft = false, isFirstPage = false, tabLines = tabLines),
            look = AudienceLook(settings = AudienceSettings(areChordsShown = true)),
        ),
    )

    @Test
    fun `the empty rows of a tab part neither its section nor the page`() {
        val pieces = listOf(0 to 10, 10 to 20, 20 to 20, 20 to 20, 20 to 30, 30 to 40).mapIndexed { item, (start, end) -> SongPiece(start = start, end = end, section = 0, items = item..item) }
        assertEquals(listOf(ShownItems(0, 0..5)), pieces.filter { it.end > it.start }.toShownItems(pieces))
        // A page that scrolls by itself is made of every piece it reaches over, the empty ones among them.
        assertEquals(listOf(ShownItems(0, 0..5)), pieces.toShownItems(pieces))
        assertEquals(listOf(ShownItems(0, 0..3)), pieces.take(2).toShownItems(pieces))
        assertEquals(listOf(ShownItems(0, 0..0), ShownItems(0, 4..4)), listOf(pieces[0], pieces[4]).toShownItems(pieces))
    }

    private fun textsOf(frame: AudienceFrame) = frame.sections.flatMap { section -> section.lines.map { it.text } }

    private fun section(heading: String?, vararg lines: String) = AudienceFrame.Section(heading = heading, lines = lines.map { AudienceFrame.Line(text = it) })

    private fun inputsOf(text: String, performerHasChords: Boolean) = SongLyricsInputs(
        text = text,
        transposition = 0,
        spelling = UserPreferences.ChordSpelling.Default,
        shouldShowChords = performerHasChords,
        labels = LABELS,
    )

    private fun frameOf(text: String, performerHasChords: Boolean, areChordsShown: Boolean, shownOf: (List<RenderSection>) -> List<ShownItems> = ::everything) =
        frameOf(inputsOf(text, performerHasChords), areChordsShown, shownOf = shownOf)

    private fun frameOf(
        inputs: SongLyricsInputs,
        areChordsShown: Boolean,
        look: AudienceLook = AudienceLook(),
        isFirstPage: Boolean = false,
        playedSectionOf: (List<RenderSection>) -> Int? = { null },
        shownOf: (List<RenderSection>) -> List<ShownItems> = ::everything,
    ): AudienceFrame {
        val sections = buildSongLyrics(songRenderer, inputs, searchesShapes = false).sections
        return frames.frameOf(
            source = AudienceSource(
                title = "Song",
                artist = "",
                inputs = inputs,
                sections = sections,
                shown = shownOf(sections),
                isRightToLeft = false,
                isFirstPage = isFirstPage,
                playedSection = playedSectionOf(sections),
            ),
            look = look.copy(settings = look.settings.copy(areChordsShown = areChordsShown)),
        )
    }

    private companion object {

        fun everything(sections: List<RenderSection>) = sections.mapIndexed { index, section -> ShownItems(index, 0 until ((section as? RenderSection.Lines)?.itemCount ?: 1)) }

        fun shownOf(sections: List<RenderSection>, header: String, items: IntRange) =
            listOf(ShownItems(sections.indexOfSection(header), items))

        fun List<RenderSection>.indexOfSection(header: String) = indexOfFirst { (it as? RenderSection.Lines)?.header == header }

        val SONG = """
            {start_of_grid: Intro}
            | Am . | F |
            {end_of_grid}

            {start_of_verse}
            [Am]First line
            [Am]   [G]
            [F]Second line
            {end_of_verse}

            {start_of_chorus}
            [C]Sing along
            {end_of_chorus}

            {start_of_verse: Solo}
            [C] [D]
            {comment: Softly}
            {end_of_verse}

            {start_of_verse}
            Third [G]line
            {end_of_verse}

            [E]  [E7]
        """.trimIndent()

        const val TUNE = "{start_of_abc}\nX:1\nM:4/4\nK:G\n\"G\"GABc|\"D7\"d4|\n\"C\"c4|e4|\n{end_of_abc}"

        val LABELS = DefaultSectionLabels(
            chorus = "Chorus",
            verse = "Verse",
            bridge = "Bridge",
            tab = "Tab",
            grid = "Grid",
            intro = "Intro",
            preChorus = "Pre-chorus",
            solo = "Solo",
            outro = "Outro",
            abc = "ABC notation",
            lilyPond = "LilyPond",
            svg = "SVG",
        )
    }
}
