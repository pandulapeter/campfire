/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.notation.NotationDrawing
import com.pandulapeter.campfire.presentation.ui.notation.NotationSystem
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.ui.chords.ChordDiagramGeometry
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

internal class PrintLayoutTest {
    private val labels = PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG"))
    private fun measure(text: String, style: PrintStyle) = text.count { it != '\u200B' && it != '\u2060' } * style.size * 0.6f
    private suspend fun layout(source: PrintSource, settings: PrintSettings = PrintSettings()) = layoutPrintDocument(source, settings, labels, ::measure)
    private fun song(lines: List<ChordProLine>, blocks: List<ChordProBlock>? = null) = PrintSong("song.cho", "A song", "Artist", song = ChordProSong(
        ChordProMetadata(key = "D", capo = 2), blocks ?: listOf(ChordProBlock.Section(SectionType.Verse, "Verse", lines))))
    private fun source(song: PrintSong) = PrintSource("A song", songs = listOf(song))
    private fun lyrics(count: Int, prefix: String = "Line") = (1..count).map { ChordProLine.Lyrics("$prefix $it", emptyList()) }
    private fun PrintDocument.placeOf(text: String) = pages.withIndex().firstNotNullOf { (index, page) ->
        page.texts.firstOrNull { it.text == text }?.let { index to it.x }
    }

    /** The columns a page of [settings] is cut into, read from where the lines of a song longer than a page start. */
    private suspend fun columnsOf(settings: PrintSettings): List<ClosedFloatingPointRange<Float>> {
        val document = layout(source(song(lyrics(400))), settings)
        val starts = document.pages.first().texts.filter { it.text.startsWith("Line ") }.map { it.x }.distinct().sorted()
        val width = document.width - settings.marginMm * 72f / 25.4f - starts.last()
        return starts.map { it..it + width }
    }

    /** How far apart two lines of lyrics without chords are printed at [fontSize]. */
    private suspend fun lyricPitch(fontSize: Int = PrintSettings().fontSize): Float {
        val texts = layout(source(song(lyrics(2))), PrintSettings(fontSize = fontSize)).pages.single().texts
        return texts.single { it.text == "Line 2" }.y - texts.single { it.text == "Line 1" }.y
    }

    @Test fun `formatted lyrics print as one text carrying their styles - under their chords`() = runTest {
        val line = ChordProLine.Lyrics(
            text = "Some bold and under",
            chords = listOf(ChordProLine.Lyrics.Chord(5, "Am", false)),
            formatting = listOf(
                ChordProLine.Lyrics.Formatting(5, 9, ChordProLine.Lyrics.Formatting.Style.BOLD),
                ChordProLine.Lyrics.Formatting(14, 19, ChordProLine.Lyrics.Formatting.Style.UNDERLINE),
            ),
        )
        val texts = layout(source(song(listOf(line)))).pages.single().texts
        val lyric = texts.single { it.text == "Some bold and under" }

        assertFalse(lyric.style.bold)
        assertEquals(
            listOf(
                ChordProLine.Lyrics.Formatting(5, 9, ChordProLine.Lyrics.Formatting.Style.BOLD),
                ChordProLine.Lyrics.Formatting(14, 19, ChordProLine.Lyrics.Formatting.Style.UNDERLINE),
            ),
            lyric.formatting,
        )
        assertEquals(lyric.x + measure("Some ", lyric.style), texts.single { it.text == "Am" }.x, 0.01f)
    }

    @Test fun `a right-to-left line with markup prints as one text which the renderer lays out in its order`() = runTest {
        val line = ChordProLine.Lyrics(
            text = "שלום עולם",
            chords = emptyList(),
            formatting = listOf(ChordProLine.Lyrics.Formatting(5, 9, ChordProLine.Lyrics.Formatting.Style.BOLD)),
        )
        val lyric = layout(source(song(listOf(line)))).pages.single().texts.single { it.text.startsWith("שלום") }

        assertEquals("שלום עולם", lyric.text)
        assertEquals(listOf(ChordProLine.Lyrics.Formatting(5, 9, ChordProLine.Lyrics.Formatting.Style.BOLD)), lyric.formatting)
    }

    @Test fun `markup’s bold is not written bold while the title and the chords are`() = runTest {
        val line = ChordProLine.Lyrics(
            text = "There is a house",
            chords = emptyList(),
            formatting = listOf(ChordProLine.Lyrics.Formatting(9, 10, ChordProLine.Lyrics.Formatting.Style.BOLD)),
        )
        val chorded = ChordProLine.Lyrics("In New Orleans", listOf(ChordProLine.Lyrics.Chord(0, "D", false)))
        val texts = layout(source(song(listOf(line, chorded)))).pages.single().texts

        assertFalse(texts.single { it.text == "There is a house" }.style.bold)
        assertTrue(texts.single { it.text == "A song" }.style.bold)
        assertTrue(texts.single { it.text == "D" }.style.bold)
    }

    @Test fun `a comment prints as one text carrying its markup - plain and boxed`() = runTest {
        listOf(CommentStyle.PLAIN, CommentStyle.BOX).forEach { style ->
            val comment = ChordProBlock.Comment("Play <u>slowly</u> here", style)
            val texts = layout(source(song(emptyList(), blocks = listOf(comment)))).pages.single().texts
            val text = texts.single { it.text.startsWith("Play") }

            assertEquals("Play slowly here", text.text)
            assertEquals(listOf(ChordProLine.Lyrics.Formatting(5, 11, ChordProLine.Lyrics.Formatting.Style.UNDERLINE)), text.formatting)
        }
    }

    @Test fun `a narrow column breaks the playing row between its values never between a label and its value`() = runTest {
        val entry = PrintSong("song.cho", "A song", "Artist", song = ChordProSong(
            ChordProMetadata(key = "Bb", capo = 3, tempo = "96", time = "6/8"), listOf(ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(2)))))
        val texts = layout(source(entry), PrintSettings(columns = 4)).pages.single().texts.map { it.text }
        val details = texts.filter { text -> listOf("Key:", "Capo:", "Tempo:", "Time:").any { it in text } }
        assertTrue(details.size > 1, details.toString())
        assertEquals(listOf("Key: Bb", "Capo: 3", "Tempo: 96 BPM", "Time: 6/8"), details.flatMap { it.split(METADATA_SEPARATOR) }, details.toString())
    }

    @Test fun `long songs keep every line and chord within printable columns`() = runTest {
        val lines = (1..180).map { ChordProLine.Lyrics("Line $it " + "words ".repeat(14), listOf(ChordProLine.Lyrics.Chord(0, "D", false))) }
        (2..PrintSettings.MAX_COLUMNS).forEach { columns ->
            val settings = PrintSettings(columns = columns, fontSize = 20, marginMm = 25)
            val document = layout(source(song(lines)), settings)
            assertTrue(document.pages.size > 1)
            val texts = document.pages.flatMap { it.texts }
            assertEquals(180, texts.count { it.text == "D" })
            val margin = settings.marginMm * 72f / 25.4f
            val columnWidth = columnsOf(settings).first().let { it.endInclusive - it.start }
            texts.forEach { item ->
                assertTrue(item.x >= margin)
                assertTrue(item.x + measure(item.text, item.style) <= document.width - margin + 0.01f, item.toString())
                assertTrue(item.y < document.height - margin + 0.01f)
                if (item.text != "D" && item.style.size != 9f) assertTrue(measure(item.text, item.style) <= columnWidth)
            }
            document.pages.forEach { page ->
                page.texts.filter { it.text == "D" }.forEach { chord ->
                    assertTrue(page.texts.any { it.x == chord.x && it.y > chord.y && it.y < chord.y + 30 && !it.style.bold })
                }
            }
        }
    }

    @Test fun `every column count is laid out in both orientations`() = runTest {
        val song = song(lyrics(400))
        listOf(false, true).forEach { isLandscape ->
            (1..PrintSettings.MAX_COLUMNS).forEach { columns ->
                val texts = layout(source(song), PrintSettings(isLandscape = isLandscape, columns = columns)).pages.first().texts
                assertEquals(columns, texts.filter { it.text.startsWith("Line ") }.map { it.x }.distinct().size, "$columns, landscape: $isLandscape")
            }
        }
    }

    @Test fun `the columns share the printable width evenly - apart from each other`() = runTest {
        listOf(false, true).forEach { isLandscape ->
            (2..PrintSettings.MAX_COLUMNS).forEach { count ->
                val settings = PrintSettings(isLandscape = isLandscape, columns = count)
                val columns = columnsOf(settings)
                assertEquals(count, columns.size)
                assertEquals(settings.marginMm * 72f / 25.4f, columns.first().start, 0.01f)
                columns.zipWithNext().forEach { (left, right) -> assertTrue(left.endInclusive < right.start, "$count, landscape: $isLandscape") }
                val pitches = columns.zipWithNext { left, right -> right.start - left.start }
                pitches.forEach { assertEquals(pitches.first(), it, 0.01f) }
            }
        }
    }

    @Test fun `adjacent chords pad the lyrics so they remain over their own syllables`() = runTest {
        val line = ChordProLine.Lyrics("ab", listOf(ChordProLine.Lyrics.Chord(0, "Cmaj7", false), ChordProLine.Lyrics.Chord(1, "D", false)))
        val texts = layout(source(song(listOf(line)))).pages.single().texts
        val lyrics = texts.first { it.text.startsWith("a") }
        val chord = texts.first { it.text == "D" }
        assertEquals(lyrics.x + measure(lyrics.text.substringBefore('b'), lyrics.style), chord.x, 0.01f)
        assertTrue(chord.y < lyrics.y)
    }

    @Test fun `chords too wide for their column overflow onto chord lines of their own and alone and over a lyric and after one`() = runTest {
        val names = listOf("Cmaj7(#11)", "Bbmaj9/D", "Gm7b5", "Am7add11")
        val settings = PrintSettings(columns = 4)
        suspend fun chordLines(line: ChordProLine.Lyrics) = layout(source(song(listOf(line))), settings).pages.single().texts
            .filter { it.text in names }.groupBy { it.y }.values.toList()
        val chordsOnly = chordLines(ChordProLine.Lyrics("", names.map { ChordProLine.Lyrics.Chord(0, it, false) }))
        assertTrue(chordsOnly.size > 1, chordsOnly.toString())
        // A chord name wider than the column is wrapped onto chord lines of its own, over the lyric it hangs from.
        val longName = "Cmaj7(#11)(b13)/G#"
        val underLyric = layout(source(song(listOf(ChordProLine.Lyrics("Hello world", listOf(ChordProLine.Lyrics.Chord(0, longName, false)))))), settings)
            .pages.single().texts.filter { it.text.isNotBlank() && it.text in longName }
        assertTrue(underLyric.size > 1, underLyric.toString())
        val ending = ChordProParser.parse("{start_of_verse}\nI [Cmaj7(#11)] [Bbmaj9/D] [Gm7b5]\n{end_of_verse}\n").blocks
            .filterIsInstance<ChordProBlock.Section>().single().lines.filterIsInstance<ChordProLine.Lyrics>().single()
        val trailing = layout(source(song(listOf(ending))), PrintSettings(columns = 3)).pages.single().texts
        val lyricY = trailing.single { it.text.startsWith("I") }.y
        val after = trailing.filter { it.text in names && it.y > lyricY }
        assertTrue(after.isNotEmpty(), trailing.toString())
    }

    @Test fun `a word is printed whole under a name about as wide as its column`() = runTest {
        // Whatever the words before it leave of the row, the last letter's room among them.
        for (isAnnotation in listOf(false, true)) for (before in 0..30) for (length in 15..45) {
            val text = "la ".repeat(before / 3) + "a".repeat(before % 3) + (if (before % 3 > 0) " " else "") + "it"
            val line = ChordProLine.Lyrics(text, listOf(ChordProLine.Lyrics.Chord(text.length - 2, "x".repeat(length), isAnnotation)))
            val texts = layout(source(song(listOf(line))), PrintSettings(columns = 4)).pages.flatMap { it.texts }
            assertTrue(texts.any { "it" in it.text.split(' ', '\u00A0', '\u200B', '\u2060') }, "A name of $length cuts the last word of \"$text\": ${texts.map { it.text }}")
        }
    }

    @Test fun `a key change is printed where it stands and only with the chords`() = runTest {
        val entry = song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(1)),
            ChordProBlock.Transpose(2, key = "E"),
            ChordProBlock.Section(SectionType.Verse, "Last", lyrics(1, prefix = "End")),
            ChordProBlock.Transpose(0),
        ))
        val texts = layout(source(entry)).pages.single().texts
        val keyChange = texts.single { it.text == "Key: E" }
        assertTrue(keyChange.y > texts.first { it.text == "Line 1" }.y && keyChange.y < texts.first { it.text == "End 1" }.y)
        assertTrue(layout(source(entry), PrintSettings(showKey = false)).pages.single().texts.none { it.text == "Key: E" })
    }

    @Test fun `a timing change is printed where it stands and kept with what follows`() = runTest {
        val entry = song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(1)),
            ChordProBlock.Timing(tempo = "90", time = "3/4"),
            ChordProBlock.Section(SectionType.Verse, "Last", lyrics(1, prefix = "End")),
            ChordProBlock.Timing(tempo = "60", time = "3/4"),
        ))
        val texts = layout(source(entry)).pages.single().texts
        val timing = texts.single { it.text == "Tempo: 90 BPM   Time: 3/4" }
        assertTrue(timing.y > texts.first { it.text == "Line 1" }.y && timing.y < texts.first { it.text == "End 1" }.y)
        assertTrue(texts.none { it.text.startsWith("Tempo: 60") })
        assertTrue(layout(source(entry), PrintSettings(showTempo = false)).pages.single().texts.none { it.text.startsWith("Tempo") })
    }

    @Test fun `a timing change is not left at the end of a column`() = runTest {
        val document = layout(source(song(emptyList(), (1..80).flatMap { index ->
            listOf(ChordProBlock.Timing(tempo = "${60 + index}", time = null), ChordProBlock.Section(SectionType.Verse, "Verse $index", lyrics(3, prefix = "V$index")))
        })))
        (1..80).forEach { index ->
            assertEquals(document.placeOf("Tempo: ${60 + index} BPM"), document.placeOf("Verse $index"))
        }
    }

    @Test fun `lyrics only omits chords tabs grids and comments when requested`() = runTest {
        val entry = song(emptyList(), listOf(
            ChordProBlock.Comment("A comment", CommentStyle.PLAIN),
            ChordProBlock.Section(SectionType.Paragraph, null, listOf(
                ChordProLine.Lyrics("Sung words", listOf(ChordProLine.Lyrics.Chord(0, "D", false))),
                ChordProLine.Tab("e|--0--2--|"), ChordProLine.Grid(listOf(GridToken.Chord("D"))),
            )),
        ))
        val text = layout(source(entry), PrintSettings(showChords = false, showTabs = false, showKey = false, showComments = false, showMetadata = false)).pages.flatMap { it.texts }.map { it.text }
        assertTrue("Sung words" in text)
        assertFalse(text.any { it.contains("comment") || it.contains("Capo") || it.contains("Artist") || it == "D" || it.contains("e|") })
    }

    @Test fun `a chord row’s repeat mark prints on the chords’ row and goes with the chords not the comments`() = runTest {
        fun entry(row: String) = song(ChordProParser.parse("$row\nSung words").blocks.filterIsInstance<ChordProBlock.Section>().single().lines)
        val withoutComments = PrintSettings(showComments = false)
        val marked = layout(source(entry("[G] [C] x4")), withoutComments).pages.single().texts
        val plain = layout(source(entry("[G] [C]")), withoutComments).pages.single().texts

        assertEquals(marked.single { it.text == "G" }.y, marked.single { it.text == "x4" }.y)
        assertEquals(plain.single { it.text == "Sung words" }.y, marked.single { it.text == "Sung words" }.y)
        assertFalse(layout(source(entry("[G] [C] x4")), PrintSettings(showChords = false)).pages.single().texts.any { it.text == "x4" })
    }

    @Test fun `hidden instrumental chord lines keep only their label`() = runTest {
        val instrumentalLines = (1..100).map {
            ChordProLine.Lyrics(if (it % 2 == 0) "    " else "", listOf(ChordProLine.Lyrics.Chord(0, "D", false)))
        }
        val verse = ChordProBlock.Section(SectionType.Verse, "Verse", listOf(ChordProLine.Lyrics("Sung words", emptyList())))
        fun entry(lines: List<ChordProLine>) = song(emptyList(), listOf(ChordProBlock.Section(SectionType.Custom("instrumental"), "Instrumental", lines), verse))
        val settings = PrintSettings(showChords = false)
        val document = layout(source(entry(instrumentalLines)), settings)
        assertEquals(layout(source(entry(emptyList())), settings), document)
        assertEquals(1, document.pages.size)
        assertTrue(document.pages.flatMap { it.texts }.any { it.text == "Instrumental" })
        assertTrue(layout(source(entry(instrumentalLines))).pages.size > 1)
    }

    @Test fun `a tab only section keeps its label when tablature is hidden`() = runTest {
        val riff = ChordProBlock.Section(SectionType.Custom("riff"), "Riff", listOf(ChordProLine.Tab("e|--0--2--|"), ChordProLine.Tab("B|--1--3--|", continuesEnvironment = true)))
        val texts = layout(source(song(emptyList(), listOf(riff))), PrintSettings(showTabs = false)).pages.flatMap { it.texts }.map { it.text }
        assertTrue("Riff" in texts)
        assertFalse(texts.any { it.startsWith("e|") })
        assertTrue("Riff" in layout(source(song(emptyList(), listOf(riff)))).pages.flatMap { it.texts }.map { it.text })
    }

    @Test fun `a bare tab is headed tab and keeps the heading alone when tablature is hidden`() = runTest {
        val tab = song(emptyList(), listOf(ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProLine.Tab("e|---0---|")))))
        val texts = layout(source(tab)).pages.flatMap { it.texts }
        val heading = texts.single { it.text == "Tab" }
        assertTrue(heading.style.bold)
        assertEquals(90, heading.style.gray)
        assertTrue(texts.any { it.text.startsWith("e|") && it.y > heading.y })
        val hidden = layout(source(tab), PrintSettings(showTabs = false)).pages.flatMap { it.texts }.map { it.text }
        assertTrue("Tab" in hidden)
        assertFalse(hidden.any { it.startsWith("e|") })
    }

    @Test fun `tablature is engraved - its strings ruled and its lines selectable as the file has them`() = runTest {
        val staff = listOf("Am      G", "e|---0---|---3---|", "B|---1---|-------|")
        val lines = staff.mapIndexed { index, text -> ChordProLine.Tab(text, continuesEnvironment = index > 0) }
        val page = layout(source(song(emptyList(), listOf(ChordProBlock.Section(SectionType.Paragraph, null, lines))))).pages.single()
        val selectable = page.texts.filter { it.isSelectable && !it.isDrawn }
        assertEquals(staff, selectable.map { it.text })
        assertTrue(selectable.all { it.style.monospace && !it.style.bold })
        val drawn = page.texts.filter { it.isDrawn && it.y in selectable.first().y - 1f..selectable.last().y + 12f }
        assertTrue(drawn.none { it.isSelectable || "-" in it.text || "|" in it.text })
        assertTrue(drawn.filter { it.text in listOf("0", "1", "3") }.all { it.style.bold && it.style.tabular })
        assertTrue(drawn.filter { it.text in listOf("e", "B") }.all { !it.style.bold })
        assertTrue(drawn.filter { it.text in listOf("Am", "G") }.all { it.style.bold && !it.style.monospace })
        val strings = page.rules.filter { it.width > it.height }
        assertEquals(2, strings.map { it.y }.distinct().size)
        assertTrue(page.rules.any { it.height > strings.maxOf { string -> string.y } - strings.minOf { string -> string.y } })
    }

    @Test fun `a tab run’s line of chords is printed bold and selectable in the regular weight`() = runTest {
        val lines = listOf("G       C", "Some words here").mapIndexed { index, text -> ChordProLine.Tab(text, continuesEnvironment = index > 0) }
        val texts = layout(source(song(emptyList(), listOf(ChordProBlock.Section(SectionType.Paragraph, null, lines))))).pages.single().texts
        val chords = texts.filter { it.text == "G       C" }
        assertTrue(chords.single { it.isDrawn }.let { it.style.bold && !it.isSelectable })
        assertTrue(chords.single { !it.isDrawn }.let { !it.style.bold && it.isSelectable })
    }

    @Test fun `tablature is printed or left out apart from the chords - its comments with it`() = runTest {
        val entry = song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProLine.Lyrics("Sung words", listOf(ChordProLine.Lyrics.Chord(0, "D", false))))),
            ChordProBlock.Comment("Palm muted", CommentStyle.PLAIN, isInTabOrGrid = true, isInTab = true),
            ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProLine.Tab("e|---0---|"))),
        ))
        suspend fun printed(settings: PrintSettings) = layout(source(entry), settings).pages.flatMap { it.texts }.map { it.text }
        val tabsOnly = printed(PrintSettings(showChords = false, showTabs = true))
        assertTrue(tabsOnly.any { it.startsWith("e|") } && "Palm muted" in tabsOnly && "Sung words" in tabsOnly)
        assertFalse("D" in tabsOnly)
        val chordsOnly = printed(PrintSettings(showChords = true, showTabs = false))
        assertTrue("D" in chordsOnly)
        assertFalse(chordsOnly.any { it.startsWith("e|") } || "Palm muted" in chordsOnly)
        assertTrue("Tab" in chordsOnly)
    }

    @Test fun `a grid line is drawn as boxes and reaches the text layer once as ChordPro writes it`() = runTest {
        val tokens = listOf(GridToken.Text("Intro"), GridToken.Bar("|:"), GridToken.Chord("Am"), GridToken.Beat, GridToken.Chord("C"), GridToken.Beat, GridToken.Bar(":|"), GridToken.Text("x2"))
        val page = layout(source(song(emptyList(), listOf(ChordProBlock.Section(SectionType.Paragraph, null, listOf(ChordProLine.Grid(tokens))))))).pages.single()
        val written = page.texts.single { !it.isDrawn }
        assertEquals("Intro |: Am . C . :| x2", written.text)
        assertTrue(written.isSelectable)
        assertEquals(listOf("Am", "C"), page.texts.filter { it.isDrawn && it.text in setOf("Am", "C") }.map { it.text })
        assertTrue(page.texts.filter { it.isSelectable }.none { it.text == "Am" || it.text == "Intro" || it.text == "x2" })
        assertTrue(page.boxes.isNotEmpty())
    }

    @Test fun `a bare grid is headed grid and keeps the heading alone when chords are hidden`() = runTest {
        val grid = song(emptyList(), listOf(ChordProBlock.Section(SectionType.Paragraph, null, listOf(
            ChordProLine.Grid(listOf(GridToken.Bar("|"), GridToken.Chord("G"), GridToken.Bar("|"))),
        ))))
        val texts = layout(source(grid)).pages.flatMap { it.texts }
        val heading = texts.single { it.text == "Grid" }
        assertTrue(heading.style.bold)
        assertEquals(90, heading.style.gray)
        assertTrue(texts.any { it.text.contains("G") && it.style.monospace && it.y > heading.y })
        val hiddenPages = layout(source(grid), PrintSettings(showChords = false)).pages
        val hidden = hiddenPages.flatMap { it.texts }.map { it.text }
        assertTrue("Grid" in hidden)
        assertFalse(hidden.any { it.contains("G |") })
        assertTrue(hiddenPages.all { it.boxes.isEmpty() })
    }

    @Test fun `an abc block prints preformatted and unselectable under its kind and is left out with the sheet music not with the chords`() = runTest {
        val tied = "|:G2-G2 A2-A2|B2-B2 c2-c2:|"
        val abc = song(emptyList(), listOf(ChordProBlock.Section(SectionType.Custom("abc"), null, listOf(
            ChordProLine.Verbatim("X:1", "abc"),
            ChordProLine.Verbatim("\"G\"[CEG]2 [A2B] |", "abc"),
            ChordProLine.Verbatim(tied, "abc"),
        ))))
        val texts = layout(source(abc), PrintSettings(showTabs = false)).pages.flatMap { it.texts }
        val heading = texts.single { it.text == "ABC notation" }
        val notation = texts.filter { it.y > heading.y && it.style.monospace }
        assertEquals(listOf("X:1", "\"G\"[CEG]2 [A2B] |", tied), notation.map { it.text })
        assertTrue(notation.all { it.style.monospace && !it.isSelectable })
        val withoutChords = layout(source(abc), PrintSettings(showChords = false, showTabs = false)).pages.flatMap { it.texts }.map { it.text }
        assertTrue("X:1" in withoutChords)
        val hidden = layout(source(abc), PrintSettings(showSheetMusic = false)).pages.flatMap { it.texts }.map { it.text }
        assertFalse("ABC notation" in hidden || "X:1" in hidden)
    }

    @Test fun `an engraved abc block prints a row per staff system - at the size the column allows - under its kind`() = runTest {
        val tune = listOf(ChordProLine.Verbatim("X:1", "abc"), ChordProLine.Verbatim("K:G", "abc"), ChordProLine.Verbatim("GAB|", "abc"))
        val abc = song(emptyList(), listOf(ChordProBlock.Section(SectionType.Custom("abc"), null, tune)))
        val system = NotationSystem(width = 400f, height = 60f, shapes = emptyList(), glyphs = emptyList(), texts = emptyList(), bars = 2)
        val drawing = NotationDrawing(listOf(system, system, system))
        val settings = PrintSettings(showTabs = false)
        val document = layoutPrintDocument(source(abc), settings, labels, measureText = ::measure, notations = mapOf("song.cho" to mapOf(AbcTune("X:1\nK:G\nGAB|", 0) to drawing)))
        val notations = document.pages.flatMap { it.notations }
        val heading = document.pages.flatMap { it.texts }.single { it.text == "ABC notation" }
        val scale = minOf(printNotationUnit(settings), printColumnWidth(settings) / 400f)
        assertEquals(listOf(0, 1, 2), notations.map { it.system })
        assertTrue(notations.all { it.drawing === drawing && it.scale == scale && it.y > heading.y })
        notations.zipWithNext { above, below -> below.y - above.y }.forEach { pitch -> assertEquals(60f * scale, pitch, 0.001f) }
        assertTrue(document.pages.flatMap { it.texts }.none { it.text == "GAB|" })
        val hidden = layoutPrintDocument(source(abc), PrintSettings(showSheetMusic = false), labels, measureText = ::measure, notations = mapOf("song.cho" to mapOf(AbcTune("X:1\nK:G\nGAB|", 0) to drawing)))
        assertTrue(hidden.pages.all { it.notations.isEmpty() })
    }

    @Test fun `sheet music that fits a page but not what is left of one starts where it is and flows onto the next`() = runTest {
        val lyrics = ChordProBlock.Section(SectionType.Verse, null, List(30) { ChordProLine.Lyrics("Line $it", emptyList()) })
        val abc = ChordProBlock.Section(SectionType.Custom("abc"), null, listOf(ChordProLine.Verbatim("GAB|", "abc")))
        val settings = PrintSettings(showTabs = false)
        val scale = minOf(printNotationUnit(settings), printColumnWidth(settings) / 400f)
        val system = NotationSystem(width = 400f, height = 40f / scale, shapes = emptyList(), glyphs = emptyList(), texts = emptyList(), bars = 2)
        val drawing = NotationDrawing(List(12) { system })
        val document = layoutPrintDocument(
            source(song(emptyList(), listOf(lyrics, abc))),
            settings,
            labels,
            measureText = ::measure,
            notations = mapOf("song.cho" to mapOf(AbcTune("GAB|", 0) to drawing)),
        )
        assertEquals(2, document.pages.size)
        assertTrue(document.pages[0].notations.isNotEmpty())
        assertTrue(document.pages[1].notations.isNotEmpty())
        assertEquals((0 until 12).toList(), document.pages.flatMap { page -> page.notations.map { it.system } })
    }

    @Test fun `a tune printed twice around a key change prints each copy in its own key`() = runTest {
        val tune = "X:1\nK:G\nGAB|"
        fun drawing(width: Float) = NotationDrawing(listOf(NotationSystem(width = width, height = 60f, shapes = emptyList(), glyphs = emptyList(), texts = emptyList(), bars = 2)))
        val notations = mapOf("song.cho" to mapOf(AbcTune(tune, 0) to drawing(100f), AbcTune(tune, 2) to drawing(120f)))
        listOf(
            "{start_of_abc}\n$tune\n{end_of_abc}\n{transpose: 2}\n{start_of_abc}\n$tune\n{end_of_abc}" to listOf(100f, 120f),
            // The recall repeats the chorus's key change, which moves nothing after it, as on the screen.
            "{soc}\n[C]la\n{transpose: 2}\n[D]lo\n{eoc}\n{transpose: 0}\n{chorus}\n{start_of_abc}\n$tune\n{end_of_abc}" to listOf(100f),
        ).forEach { (text, widths) ->
            val song = song(emptyList(), ChordProParser.parse(text).blocks)
            val printed = layoutPrintDocument(source(song), PrintSettings(), labels, measureText = ::measure, notations = notations).pages.flatMap { it.notations }
            assertEquals(widths, printed.map { it.drawing.systems.single().width }, text)
        }
    }

    @Test fun `a staff system wider than the column is printed smaller`() = runTest {
        val abc = song(emptyList(), listOf(ChordProBlock.Section(SectionType.Custom("abc"), null, listOf(ChordProLine.Verbatim("GAB|", "abc")))))
        val settings = PrintSettings(columns = 2)
        val wide = NotationDrawing(listOf(NotationSystem(width = 2000f, height = 60f, shapes = emptyList(), glyphs = emptyList(), texts = emptyList(), bars = 2)))
        val notation = layoutPrintDocument(source(abc), settings, labels, measureText = ::measure, notations = mapOf("song.cho" to mapOf(AbcTune("GAB|", 0) to wide))).pages.flatMap { it.notations }.single()
        assertEquals(printColumnWidth(settings) / 2000f, notation.scale, 0.0001f)
    }

    @Test fun `a section written without lines keeps its label`() = runTest {
        val cue = ChordProBlock.Section(SectionType.Bridge, "Bridge", emptyList())
        assertTrue("Bridge" in layout(source(song(emptyList(), listOf(cue)))).pages.flatMap { it.texts }.map { it.text })
    }

    @Test fun `chord only lines keep visible annotations when chords are hidden`() = runTest {
        val entry = song(listOf(ChordProLine.Lyrics("", listOf(
            ChordProLine.Lyrics.Chord(0, "D", false),
            ChordProLine.Lyrics.Chord(0, "Solo", true),
        ))))
        val settings = PrintSettings(showChords = false)
        val texts = layout(source(entry), settings).pages.single().texts
        assertTrue(texts.any { it.text == "Solo" })
        assertFalse(texts.any { it.text == "D" })
        assertEquals(layout(source(song(emptyList())), settings.copy(showComments = false)),
            layout(source(entry), settings.copy(showComments = false)))
    }

    @Test fun `a setlist’s running order page keeps every slot’s number and key and marks missing songs`() = runTest {
        val first = song(listOf(ChordProLine.Lyrics("First lyrics", emptyList()))).copy(title = "First", index = 1)
        val missing = first.copy(fileName = "missing.cho", title = "Missing song", index = 3, song = null)
        val last = first.copy(title = "Last", index = 5)
        val source = PrintSource("Concert", kind = PrintSource.Kind.SETLIST, songs = listOf(first, missing, last))
        val text = layout(source).pages.first().texts.map { it.text }
        assertEquals(listOf("1. First (Key: D)", "3. Missing song [Missing]", "5. Last (Key: D)"), text.filter { it.firstOrNull()?.isDigit() == true && it.length > 8 })
        assertFalse("First lyrics" in text)
    }

    @Test fun `the running order has the setlist’s breaks between its songs and its notes under them`() = runTest {
        val first = song(lyrics(1)).copy(title = "First", index = 1, note = "Capo on")
        val last = song(lyrics(1)).copy(title = "Last", index = 2, breaks = listOf(Setlist.Break(title = "Interval", length = 20.minutes), Setlist.Break()))
        val source = PrintSource("Concert", kind = PrintSource.Kind.SETLIST, songs = listOf(first, last), closingBreaks = listOf(Setlist.Break(title = "Encore")))
        val settings = PrintSettings(includeSongSheets = false, showKey = false)
        fun List<PrintText>.rows() = groupBy { it.y }.values.map { row -> row.joinToString("") { it.text }.filterNot { it in '\u2066'..'\u2069' } }
        val printed = layoutPrintDocument(source, settings, labels.copy(unnamedBreak = "Break"), ::measure).pages.single().texts.rows()
        assertEquals(listOf("Concert", "1. First", "Artist", "Capo on", "Interval · 20:00", "Break", "2. Last", "Artist", "Encore"), printed.dropLast(1), "Above the page’s number")
        assertFalse("Capo on" in layout(source, settings.copy(showOverviewDetails = false)).pages.single().texts.map { it.text })
    }

    @Test fun `the running order’s details follow their own switch not the song sheets’ artist`() = runTest {
        val entry = song(lyrics(1)).copy(title = "First", index = 1)
        val source = PrintSource("Concert", "Notes", date = "Today", kind = PrintSource.Kind.SETLIST, songs = listOf(entry))
        val withDetails = layout(source, PrintSettings(showMetadata = false)).pages.first().texts.map { it.text }
        assertTrue(listOf("Today", "Notes", "Artist").all { it in withDetails })
        val withoutDetails = layout(source, PrintSettings(showOverviewDetails = false)).pages.first().texts.map { it.text }
        assertTrue(listOf("Today", "Notes", "Artist").none { it in withoutDetails })
        assertTrue("Artist" in layout(source, PrintSettings(showOverviewDetails = false)).pages[1].texts.map { it.text })
    }

    @Test fun `the running order has columns of its own - starting under the heading that spans the page`() = runTest {
        val entries = (1..120).map { song(lyrics(1)).copy(title = "Song $it", index = it) }
        val source = PrintSource("Concert", "A description", kind = PrintSource.Kind.SETLIST, songs = entries)
        val page = layout(source, PrintSettings(columns = 1, overviewColumns = 3)).pages.first()
        val heading = page.texts.single { it.text == "A description" }
        val entryStarts = page.texts.filter { it.text.matches(Regex("""\d+\. Song \d+.*""")) }
        assertEquals(3, entryStarts.map { it.x }.distinct().size)
        assertTrue(entryStarts.all { it.y > heading.y })
        val sheets = layout(source, PrintSettings(columns = 1, overviewColumns = 3)).pages.drop(1).flatMap { it.texts }
        assertEquals(1, sheets.filter { it.text.startsWith("Line") }.map { it.x }.distinct().size)
    }

    @Test fun `setlist songs start on new pages and keep original order`() = runTest {
        val first = song(listOf(ChordProLine.Lyrics("First lyrics", emptyList()))).copy(title = "First", index = 1)
        val last = first.copy(title = "Last", index = 2)
        val document = layout(PrintSource("Concert", kind = PrintSource.Kind.SETLIST, songs = listOf(first, last)))
        assertEquals(3, document.pages.size)
        assertEquals(listOf("Concert", "1. First", "2. Last"), document.pages.map { it.texts.first().text })
    }

    @Test fun `a setlist’s running order can be printed without its song sheets which only a setlist can leave out`() = runTest {
        val first = song(listOf(ChordProLine.Lyrics("First lyrics", emptyList()))).copy(title = "First", index = 1)
        val last = first.copy(title = "Last", index = 2)
        val runningOrderOnly = layout(PrintSource("Concert", kind = PrintSource.Kind.SETLIST, songs = listOf(first, last)), PrintSettings(includeSongSheets = false))
        assertEquals(1, runningOrderOnly.pages.size)
        assertFalse("First lyrics" in runningOrderOnly.pages.single().texts.map { it.text })
        val songs = layout(PrintSource("Songs", kind = PrintSource.Kind.SONGS, songs = listOf(first, last)), PrintSettings(includeSongSheets = false))
        assertTrue("First lyrics" in songs.pages.flatMap { page -> page.texts.map { it.text } })
    }

    @Test fun `landscape letter uses physical paper size and empty selection produces no pages`() = runTest {
        val settings = PrintSettings(paper = PrintSettings.Paper.LETTER, isLandscape = true)
        val document = layout(PrintSource("Empty", songs = emptyList()), settings)
        assertEquals(792f, document.width)
        assertEquals(612f, document.height)
        assertTrue(document.pages.isEmpty())
    }

    @Test fun `wrapped text preserves spaces and surrogate pairs`() {
        val input = "Long words with  spaces and 🎸 " + "x".repeat(80)
        val parts = wrapPrintText(input, 12f) { it.length.toFloat() }
        assertEquals(input, parts.joinToString(""))
        assertTrue(parts.all { it.length <= 12 && !it.last().isHighSurrogate() && !it.first().isLowSurrogate() })
    }

    @Test fun `tablature wraps all strings at the same columns`() = runTest {
        val lines = listOf("e", "B", "G", "D", "A", "E").mapIndexed { i, prefix ->
            ChordProLine.Tab("$prefix|" + "--$i--|".repeat(30), continuesEnvironment = i > 0)
        }
        val document = layout(source(song(lines)), PrintSettings(columns = 2, fontSize = 16))
        val prefixes = document.pages.flatMap { it.texts }.filter { it.text.contains('|') }.map { it.text.substringBefore('|') }
        assertTrue(prefixes.size > 6)
        prefixes.chunked(6).forEach { assertEquals(listOf("e", "B", "G", "D", "A", "E"), it) }
        val strings = document.pages.first().texts.filter { it.text.contains('|') }
        assertTrue(strings[6].y - strings[5].y > strings[5].y - strings[4].y + 0.01f)
    }

    @Test fun `a wrapped preformatted run has no gap between its systems`() = runTest {
        val lines = listOf("G" + " ".repeat(60) + "C", "Words ".repeat(12)).mapIndexed { i, text -> ChordProLine.Tab(text, continuesEnvironment = i > 0) }
        val page = layout(source(song(lines)), PrintSettings(columns = 2, fontSize = 16)).pages.single().texts
        val texts = page.filter { it.isDrawn && it.style.size == 16f && it.y > page.first { label -> label.text == "Verse" }.y }
        assertTrue(texts.size > 2)
        val pitch = lyricPitch(fontSize = 16)
        texts.zipWithNext().forEach { (upper, lower) -> assertEquals(pitch, lower.y - upper.y, 0.01f) }
    }

    @Test fun `a heading stays in the column of its first section`() = runTest {
        val settings = PrintSettings(columns = 2, startSongsOnNewPage = false)
        (1..90).forEach { count ->
            val first = song(lyrics(count, "First")).copy(title = "First")
            val second = song(lyrics(10, "Second")).copy(title = "Second")
            val document = layout(PrintSource("Two songs", songs = listOf(first, second)), settings)
            assertEquals(document.placeOf("Second"), document.placeOf("Second 1"), "after $count lines")
        }
    }

    @Test fun `a break at the start of a song does not strand its heading`() = runTest {
        val entry = song(emptyList(), listOf(ChordProBlock.Break, ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(3))))
        val document = layout(source(entry), PrintSettings(columns = 2))
        assertEquals(document.placeOf("A song"), document.placeOf("Line 1"))
    }

    @Test fun `a section too tall to share a column with its heading starts under it`() = runTest {
        val settings = PrintSettings(columns = 2)
        val margin = settings.marginMm * 72f / 25.4f
        val capacity = settings.paper.height - 2 * margin - 18f
        // The section is one row shorter than a column: its label and all but two of the rows that would fill one.
        val document = layout(source(song(lyrics((capacity / (settings.fontSize * 1.45f)).toInt() - 2))), settings)
        assertEquals(document.placeOf("A song"), document.placeOf("Line 1"))
    }

    @Test fun `a missing song keeps its heading with its notice`() = runTest {
        val settings = PrintSettings(columns = 2, startSongsOnNewPage = false)
        (1..90).forEach { count ->
            val first = song(lyrics(count, "First")).copy(title = "First")
            val missing = first.copy(title = "Gone", song = null)
            val document = layout(PrintSource("Two songs", songs = listOf(first, missing)), settings)
            assertEquals(document.placeOf("Gone"), document.placeOf("Missing"), "after $count lines")
        }
    }

    @Test fun `the page number is centred inside the band reserved for it`() = runTest {
        listOf(10, 25).forEach { marginMm ->
            val settings = PrintSettings(marginMm = marginMm)
            val document = layout(source(song(lyrics(200))), settings)
            val margin = marginMm * 72f / 25.4f
            assertTrue(document.pages.size > 1)
            document.pages.forEachIndexed { index, page ->
                val number = page.texts.single { it.text == "${index + 1} / ${document.pages.size}" }
                assertTrue(number.y + number.style.size <= document.height - margin, number.toString())
                assertEquals(document.width / 2, number.x + measure(number.text, number.style) / 2, 0.01f)
                (page.texts - number).forEach { assertTrue(it.y + it.style.size * 1.45f <= number.y + 0.01f, it.toString()) }
            }
        }
    }

    @Test fun `a chord only line takes one row`() = runTest {
        val entry = song(listOf(
            ChordProLine.Lyrics("", listOf(ChordProLine.Lyrics.Chord(0, "G", false), ChordProLine.Lyrics.Chord(0, "C", false))),
            ChordProLine.Lyrics("Sung words", emptyList()),
        ))
        val texts = layout(source(entry)).pages.single().texts
        assertEquals(texts.first { it.text == "G" }.y + lyricPitch(), texts.first { it.text == "Sung words" }.y, 0.01f)
        assertFalse(texts.any { it.text.isBlank() || it.text.all { char -> char == '\u00A0' || char == ' ' } })
    }

    @Test fun `an annotation wider than the column neither opens with an empty row nor pushes the lyrics away`() = runTest {
        val settings = PrintSettings(columns = 2)
        val annotation = "Slowly, with the whole room singing along, ".repeat(3).trim()
        val entry = song(listOf(ChordProLine.Lyrics("Lyrics here follow", listOf(
            ChordProLine.Lyrics.Chord(0, annotation, true),
            ChordProLine.Lyrics.Chord(12, "G", false),
        ))))
        val document = layout(source(entry), settings)
        val texts = document.pages.single().texts
        val column = columnsOf(settings).first()
        val label = texts.first { it.text == "Verse" }
        val annotationRows = texts.filter { annotation.contains(it.text.trim()) && it.style.italic && it.text.isNotBlank() }
        val plain = layout(source(song(lyrics(1))), settings).pages.single().texts
        val firstRowGap = plain.single { it.text == "Line 1" }.y - plain.first { it.text == "Verse" }.y
        assertEquals(label.y + firstRowGap, annotationRows.minOf { it.y }, 0.01f)
        val lyrics = texts.first { it.text.contains("here") }
        val follow = texts.first { it.text.contains("follow") }
        assertTrue(follow.y <= lyrics.y + 12 * 2.75f + 0.01f, "$lyrics $follow")
        texts.filter { it.style.size != 9f }.forEach { assertTrue(it.x + measure(it.text, it.style) <= column.endInclusive + 0.01f, it.toString()) }
    }

    @Test fun `a chorus recall is headed by its own label`() = runTest {
        val chorus = ChordProBlock.Section(SectionType.Chorus, null, listOf(ChordProLine.Lyrics("Sing along", emptyList())))
        val texts = layout(source(song(emptyList(), listOf(chorus, ChordProBlock.ChorusRecall("Last time", listOf(chorus))))))
            .pages.flatMap { it.texts }.map { it.text }
        assertEquals(1, texts.count { it == "Chorus" })
        assertEquals(1, texts.count { it == "Last time" })
        assertEquals(2, texts.count { it == "Sing along" })
        assertTrue(texts.indexOf("Last time") > texts.indexOf("Chorus"))
    }

    @Test fun `a chorus recall opening with a comment is headed by the chorus label`() = runTest {
        val chorus = ChordProBlock.Section(SectionType.Chorus, "Refrain", lyrics(1))
        val comment = ChordProBlock.Comment("x", CommentStyle.PLAIN, CommentPlacement.START_OF_SECTION)
        val texts = layout(source(song(emptyList(), listOf(comment, chorus, ChordProBlock.ChorusRecall(null, listOf(comment, chorus))))))
            .pages.flatMap { it.texts }.map { it.text }
        assertEquals(2, texts.count { it == "Refrain" })
        assertEquals(0, texts.count { it == "Chorus" })
    }

    @Test fun `a chorus recall with nothing to recall prints its heading`() = runTest {
        val texts = layout(source(song(emptyList(), listOf(ChordProBlock.ChorusRecall(null))))).pages.flatMap { it.texts }
        assertEquals(1, texts.count { it.text == "Chorus" && it.style.bold })
    }

    @Test fun `an unnamed verse is headed as a verse and a paragraph is not headed`() = runTest {
        val unnamed = ChordProBlock.Section(SectionType.Verse, null, lyrics(2, "Plain"))
        val named = ChordProBlock.Section(SectionType.Verse, "Verse 2", lyrics(2, "Named"))
        val paragraph = ChordProBlock.Section(SectionType.Paragraph, null, lyrics(2, "Loose"))
        val texts = layout(source(song(emptyList(), listOf(unnamed, named, paragraph))), PrintSettings(showSectionNumbers = false)).pages.flatMap { it.texts }
        assertEquals(1, texts.count { it.text == "Verse" && it.style.bold })
        assertEquals(1, texts.count { it.text == "Verse 2" && it.style.bold })
        assertTrue(texts.first { it.text == "Verse" }.y < texts.first { it.text == "Plain 1" }.y)
        val labelSize = texts.first { it.text == "Verse 2" }.style.size
        assertEquals(listOf("Verse", "Verse 2"), texts.filter { it.style.bold && it.style.size == labelSize }.map { it.text })
    }

    @Test fun `a wrapped grid run breaks every line after the same bar - keeping its columns`() = runTest {
        fun line(vararg chords: String) = ChordProLine.Grid(
            chords.flatMap { listOf(GridToken.Bar("|"), GridToken.Chord(it), GridToken.Beat, GridToken.Beat, GridToken.Beat) } + GridToken.Bar("|"),
        )
        val run = listOf(line("C", "F", "G", "Am", "Dm", "Em", "F", "G"), line("Am", "Cmaj7", "G", "D", "E"))
        val entry = song(emptyList(), listOf(ChordProBlock.Section(SectionType.Paragraph, null, run)))
        val page = layout(source(entry), PrintSettings(columns = 2, fontSize = 20)).pages.first()
        val rows = page.boxes.filter { it.strokeGray != null }.groupBy { it.y }.values.map { row -> row.map { it.x } }
        assertTrue(rows.size > run.size, rows.toString())
        val columns = rows.maxBy { it.size }
        rows.forEach { assertEquals(columns.take(it.size), it, rows.toString()) }
        val written = page.texts.filter { !it.isDrawn }
        assertEquals(run.size, written.size)
        // The longer line as written would run into the next column, so it is set smaller rather than wrapped.
        assertTrue(written.first().style.size < 20f)
    }

    @Test fun `a grid line taller than a page goes on over the next pages - every bar inside one`() = runTest {
        val bars = 400
        val line = ChordProLine.Grid((1..bars).flatMap { listOf(GridToken.Bar("|"), GridToken.Chord("Am"), GridToken.Beat, GridToken.Beat, GridToken.Beat) } + GridToken.Bar("|"))
        val document = layout(source(song(emptyList(), listOf(ChordProBlock.Section(SectionType.Paragraph, null, listOf(line))))))
        val outlines = document.pages.map { page -> page.boxes.filter { it.strokeGray != null } }
        assertTrue(outlines.count { it.isNotEmpty() } > 1)
        assertEquals(bars, outlines.sumOf { it.size })
        outlines.flatten().forEach { box -> assertTrue(box.y >= 0f && box.y + box.height <= document.height, box.toString()) }
        assertEquals(1, document.pages.sumOf { page -> page.texts.count { !it.isDrawn } })
    }

    @Test fun `a multi line description takes a row per line`() = runTest {
        val entry = song(lyrics(1)).copy(index = 1)
        val document = layout(PrintSource("Concert", "a\nb", kind = PrintSource.Kind.SETLIST, songs = listOf(entry)))
        val texts = document.pages.flatMap { it.texts }
        assertEquals(texts.first { it.text == "a" }.y + 12 * 1.45f, texts.first { it.text == "b" }.y, 0.01f)
        assertFalse(texts.any { '\n' in it.text || '\r' in it.text })
    }

    @Test fun `wrapping breaks at the last space when the word after it fits a line`() {
        val word = "averyveryverylongwordthatalmostfits"
        assertEquals(listOf("Oh ", word), wrapPrintText("Oh $word", word.length + 1f) { it.length.toFloat() })
    }

    @Test fun `wrapping never splits a grapheme cluster`() {
        listOf("o\u030B", "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", "\uD83D\uDC4D\uD83C\uDFFD", "\uD83C\uDDED\uD83C\uDDFA").forEach { cluster ->
            val input = "ab" + cluster.repeat(3) + "cd"
            (1..input.length).forEach { width ->
                val parts = wrapPrintText(input, width.toFloat()) { it.length.toFloat() }
                assertEquals(input, parts.joinToString(""))
                val boundaries = parts.runningFold(0) { position, part -> position + part.length }
                // Every cut falls before "ab", between the two letters, at a cluster boundary or among "cd".
                val allowed = setOf(0, 1, 2) + (0..3).map { 2 + it * cluster.length } + setOf(input.length - 1, input.length)
                assertTrue(boundaries.all { it in allowed }, "$cluster at $width: $parts")
            }
        }
    }

    @Test fun `wrapping emoji into narrow columns always advances and keeps surrogates paired`() {
        val input = "\uD83D\uDE00".repeat(5)
        val parts = wrapPrintText(input, 1f) { it.length.toFloat() }
        assertEquals(input, parts.joinToString(""))
        assertTrue(parts.all { it.isNotEmpty() && !it.last().isHighSurrogate() && !it.first().isLowSurrogate() })
    }

    @Test fun `repeated chords are measured once`() = runTest {
        val chords = listOf("G", "C", "D", "Em")
        val lines = (1..40).map { line ->
            ChordProLine.Lyrics("Line $line of a short song", chords.mapIndexed { index, chord -> ChordProLine.Lyrics.Chord(index * 5, chord, false) })
        }
        var calls = 0
        layoutPrintDocument(source(song(lines)), PrintSettings(), labels, measureText = { text, style -> calls++; measure(text, style) })
        assertTrue(calls <= 12 * 40, "$calls measurements")
    }

    @Test fun `only tablature and grids are monospace and the title leads`() = runTest {
        val entry = song(listOf(
            ChordProLine.Lyrics("Sung words", listOf(ChordProLine.Lyrics.Chord(0, "D", false))),
            ChordProLine.Tab("e|--0--2--|"),
            ChordProLine.Grid(listOf(GridToken.Bar("|"), GridToken.Chord("G"), GridToken.Bar("|"))),
        ))
        val texts = layout(source(entry)).pages.single().texts
        assertTrue(texts.single { it.text == "e|--0--2--|" }.style.monospace)
        assertTrue(texts.single { it.text == "| G |" }.style.monospace)
        assertFalse(texts.single { it.text == "Sung words" }.style.monospace)
        assertFalse(texts.single { it.text == "D" }.style.monospace)
        assertEquals(PrintStyle(19f, bold = true, direction = WritingDirection.LEFT_TO_RIGHT), texts.single { it.text == "A song" }.style)
        assertEquals(90, texts.single { it.text == "Verse" }.style.gray)
    }

    @Test fun `an annotation is italic and not bold`() = runTest {
        val entry = song(listOf(ChordProLine.Lyrics("Sing", listOf(ChordProLine.Lyrics.Chord(0, "Everybody", true), ChordProLine.Lyrics.Chord(0, "D7", false)))))
        val texts = layout(source(entry)).pages.single().texts
        val annotation = texts.single { it.text == "Everybody" }
        assertTrue(annotation.style.italic && !annotation.style.bold)
        assertTrue(texts.single { it.text == "D7" }.style.bold)
    }

    @Test fun `a plain comment is italic`() = runTest {
        val texts = layout(source(song(emptyList(), listOf(ChordProBlock.Comment("Repeat twice", CommentStyle.PLAIN))))).pages.single().texts
        assertTrue(texts.single { it.text == "Repeat twice" }.style.italic)
    }

    @Test fun `a boxed comment is framed inside its column`() = runTest {
        val settings = PrintSettings(columns = 2)
        val document = layout(source(song(emptyList(), listOf(ChordProBlock.Comment("Boxed", CommentStyle.BOX)))), settings)
        val page = document.pages.single()
        val text = page.texts.single { it.text == "Boxed" }
        val column = columnsOf(settings).first()
        assertEquals(4, page.rules.size)
        page.rules.forEach { assertTrue(it.x >= column.start - 0.01f && it.x + it.width <= column.endInclusive + 0.01f, it.toString()) }
        assertTrue(page.rules.minOf { it.x } < text.x && page.rules.maxOf { it.x + it.width } > text.x + measure(text.text, text.style))
        assertTrue(page.rules.minOf { it.y } < text.y && page.rules.maxOf { it.y + it.height } > text.y + text.style.size * 1.2f)
    }

    @Test fun `a boxed comment split between columns stays an open frame`() = runTest {
        val settings = PrintSettings(columns = 2)
        val document = layout(source(song(emptyList(), listOf(ChordProBlock.Comment("Boxed words ".repeat(120).trim(), CommentStyle.BOX)))), settings)
        val rules = document.pages.first().rules
        val margin = settings.marginMm * 72f / 25.4f
        val horizontal = rules.filter { it.width > 1f }
        val vertical = rules.filter { it.width < 1f }
        assertEquals(2, horizontal.size)
        assertTrue(vertical.any { it.x < document.width / 2 } && vertical.any { it.x > document.width / 2 })
        assertTrue(horizontal.minOf { it.x } < document.width / 2 && horizontal.maxOf { it.x } > document.width / 2)
        assertTrue(rules.all { it.y >= margin - 0.01f })
    }

    @Test fun `a chorus is indented behind a bar and a verse is not`() = runTest {
        val settings = PrintSettings(columns = 2)
        val chorus = ChordProBlock.Section(SectionType.Chorus, null, listOf(ChordProLine.Lyrics("Chorus words " + "and more words ".repeat(6), emptyList())) + lyrics(3, "Sung"))
        val document = layout(source(song(emptyList(), listOf(chorus))), settings)
        val page = document.pages.single()
        val column = columnsOf(settings).first()
        val barEnd = page.rules.maxOf { it.x + it.width }
        val label = page.texts.single { it.text == "Chorus" }
        val chorusTexts = page.texts.filter { it.y >= label.y && it.style.size != 9f }
        assertTrue(chorusTexts.size > 5)
        chorusTexts.forEach { assertTrue(it.x > barEnd && it.x + measure(it.text, it.style) <= column.endInclusive + 0.01f, it.toString()) }
        // The label's row, then the wrapped first line and three more, each a lyric row tall.
        val lyricRows = chorusTexts.count { it.style == PrintStyle(12f, direction = WritingDirection.LEFT_TO_RIGHT) }
        assertTrue(lyricRows > 4)
        assertEquals(11 * 1.45f + lyricRows * lyricPitch(), page.rules.sumOf { it.height.toDouble() }.toFloat(), 0.01f)
        assertTrue(layout(source(song(lyrics(3)))).pages.single().rules.isEmpty())
    }

    @Test fun `a comment inside a chorus carries its bar`() = runTest {
        val document = layout(source(song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Chorus, null, lyrics(2, "Before")),
            ChordProBlock.Comment("Softly", CommentStyle.PLAIN, CommentPlacement.IN_SECTION),
            ChordProBlock.Section(SectionType.Chorus, null, lyrics(2, "After"), isContinuation = true),
        ))))
        val page = document.pages.single()
        val comment = page.texts.single { it.text == "Softly" }
        assertTrue(comment.x > page.rules.maxOf { it.x + it.width })
        assertTrue(page.rules.any { it.y <= comment.y && it.y + it.height >= comment.y + comment.style.size * 1.45f })
        // One bar from the label to the last line, with no gap where the comment cuts the chorus.
        val bars = page.rules.sortedBy { it.y }
        bars.zipWithNext().forEach { (upper, lower) -> assertEquals(upper.y + upper.height, lower.y, 0.01f) }
    }

    @Test fun `a chorus cut by a key change keeps one bar under its key line`() = runTest {
        val page = layout(source(song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Chorus, null, lyrics(2, "Before")),
            ChordProBlock.Transpose(2, key = "E"),
            ChordProBlock.Section(SectionType.Chorus, null, lyrics(2, "After"), isContinuation = true),
        )))).pages.single()
        val keyChange = page.texts.single { it.text == "Key: E" }
        assertTrue(keyChange.x > page.rules.maxOf { it.x + it.width })
        assertTrue(page.rules.any { it.y <= keyChange.y && it.y + it.height >= keyChange.y + keyChange.style.size * 1.45f })
        page.rules.sortedBy { it.y }.zipWithNext().forEach { (upper, lower) -> assertEquals(upper.y + upper.height, lower.y, 0.01f) }
    }

    @Test fun `a section cut by a comment stays in one column where it fits`() = runTest {
        (1..60).forEach { count ->
            val document = layout(source(song(emptyList(), listOf(
                ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(count)),
                ChordProBlock.Section(SectionType.Verse, "Second", lyrics(2, "Before")),
                ChordProBlock.Comment("Softly", CommentStyle.PLAIN, CommentPlacement.IN_SECTION),
                ChordProBlock.Section(SectionType.Verse, "Second", lyrics(2, "After"), isContinuation = true),
            ))), PrintSettings(columns = 2))
            assertEquals(document.placeOf("Before 1"), document.placeOf("After 2"), "after $count lines")
        }
    }

    @Test fun `a cut that prints nothing leaves no gap`() = runTest {
        val texts = layout(source(song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(2)),
            ChordProBlock.Transpose(0),
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(2, "End"), isContinuation = true),
        )))).pages.single().texts
        assertEquals(lyricPitch(), texts.single { it.text == "End 1" }.y - texts.single { it.text == "Line 2" }.y, 0.01f)
    }

    @Test fun `a comment opening a section is printed under its heading`() = runTest {
        val texts = layout(source(song(emptyList(), listOf(
            ChordProBlock.Comment("Softly", CommentStyle.PLAIN, CommentPlacement.START_OF_SECTION),
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(1)),
        )))).pages.single().texts
        assertTrue(texts.single { it.text == "Softly" }.y > texts.single { it.text == "Verse" }.y)
    }

    @Test fun `a section keeps its heading where only its first piece is hidden`() = runTest {
        val texts = layout(source(song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Custom("intro"), "Intro", listOf(ChordProLine.Tab("e|--0--2--|"))),
            ChordProBlock.Transpose(0),
            ChordProBlock.Section(SectionType.Custom("intro"), "Intro", lyrics(1), isContinuation = true),
        ))), PrintSettings(showChords = false)).pages.single().texts.map { it.text }
        assertTrue("Intro" in texts)
        assertTrue("Line 1" in texts)
    }

    @Test fun `back to back tab environments under one label are one run`() = runTest {
        val solo = ChordProBlock.Section(SectionType.Custom("solo"), "Solo", listOf(
            ChordProLine.Tab("e|--0--|", label = "Riff"),
            ChordProLine.Tab("B|--1--|", continuesEnvironment = true, label = "Riff"),
            ChordProLine.Tab("e|--3--|", continuesEnvironment = false, label = "Riff"),
        ))
        val texts = layout(source(song(emptyList(), listOf(solo)))).pages.single().texts.map { it.text }
        assertEquals(1, texts.count { it == "Riff" })
    }

    @Test fun `a break inside a section still starts a new column`() = runTest {
        val document = layout(source(song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(2)),
            ChordProBlock.Break,
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(2, "End"), isContinuation = true),
        ))), PrintSettings(columns = 2))
        val (page, x) = document.placeOf("Line 1")
        val (endPage, endX) = document.placeOf("End 1")
        assertEquals(page, endPage)
        assertTrue(endX > x)
    }

    @Test fun `a section’s label goes with its first printed piece across a break`() = runTest {
        val document = layout(source(song(emptyList(), listOf(
            ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(3)),
            ChordProBlock.Section(SectionType.Custom("intro"), "Intro", listOf(ChordProLine.Tab("e|--0--2--|"))),
            ChordProBlock.Break,
            ChordProBlock.Section(SectionType.Custom("intro"), "Intro", lyrics(1, "Sung"), isContinuation = true),
        ))), PrintSettings(showTabs = false, columns = 2))
        assertEquals(document.placeOf("Sung 1"), document.placeOf("Intro"))
    }

    @Test fun `a chorus that prints only a comment keeps its heading over it - and so does its recall`() = runTest {
        val chorus = ChordProBlock.Section(SectionType.Chorus, null, listOf(ChordProLine.Tab("e|--0--2--|")))
        val comment = ChordProBlock.Comment("Softly", CommentStyle.PLAIN, CommentPlacement.IN_SECTION)
        val texts = layout(source(song(emptyList(), listOf(chorus, comment, ChordProBlock.ChorusRecall(null, listOf(chorus, comment))))), PrintSettings(showTabs = false))
            .pages.single().texts.map { it.text }
        assertEquals(2, texts.count { it == "Softly" })
        assertEquals(2, texts.count { it == "Chorus" })
        assertTrue(texts.indexOf("Chorus") < texts.indexOf("Softly") && texts.lastIndexOf("Chorus") < texts.lastIndexOf("Softly"))
    }

    private fun guitarChord(name: String) = PrintChord(name, geometry = ChordDiagramGeometry.Fretted(6, 1, 4, List(6) { null }, emptyList(), emptyList()))

    @Test fun `chord diagrams are printed under the heading only when asked for - with or without the chords`() = runTest {
        val entry = song(lyrics(2)).copy(chords = listOf(guitarChord("D"), guitarChord("G")))
        assertTrue(layout(source(entry), PrintSettings(showChordDiagrams = false)).pages.single().diagrams.isEmpty())
        assertEquals(2, layout(source(entry), PrintSettings(showChordDiagrams = true, showChords = false)).pages.single().diagrams.size)
        val page = layout(source(entry), PrintSettings(showChordDiagrams = true)).pages.single()
        assertEquals(2, page.diagrams.size)
        val names = page.texts.filter { it.text == "D" || it.text == "G" }
        assertEquals(2, names.size)
        assertTrue(names.none { it.isSelectable })
        assertTrue(page.texts.single { it.text == "A song" }.y < names.first().y)
        assertTrue(page.diagrams.all { diagram -> diagram.y + diagram.height <= page.texts.first { it.text == "Line 1" }.y })
    }

    @Test fun `each labelled value of a right-to-left app language is set apart in a left-to-right song`() = runTest {
        val persian = labels.copy(key = "گام", capo = "کاپو", time = "میزان\u200cنما", scales = "گام\u200cها", isRightToLeft = true)
        val sung = ChordProSong(ChordProMetadata(key = "D", capo = 2, time = "6/8"), listOf(ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(1))))
        val entry = PrintSong("song.cho", "A song", "Artist", song = sung, chords = listOf(guitarChord("D")), scales = listOf(PrintScaleRow(title = "روی E7", text = "A مینور")))
        val settings = PrintSettings(showChordDiagrams = true, showScales = true)
        val texts = layoutPrintDocument(source(entry), settings, persian, ::measure).pages.single().texts.map { it.text }
        val details = listOf("گام: D", "کاپو: 2", "میزان\u200cنما: 6/8").joinToString(METADATA_SEPARATOR) { "\u2067$it\u2069" }

        assertTrue(details in texts, texts.toString())
        assertTrue("\u2067روی E7: A مینور\u2069" in texts, texts.toString())
        val untitled = entry.copy(scales = listOf(PrintScaleRow(title = null, text = "A مینور")), song = sung.copy(blocks = listOf(ChordProBlock.Image("chart.png"))))
        val sentences = layoutPrintDocument(source(untitled), settings, persian.copy(imageNotFound = "$LABELLED_VALUE پیدا نشد."), ::measure).pages.single().texts.map { it.text }
        assertTrue("\u2067A مینور\u2069" in sentences && "\u2067chart.png پیدا نشد.\u2069" in sentences, sentences.toString())
        val tuned = layoutPrintDocument(source(entry), settings, persian.copy(chordTuning = "کوک: Drop D"), ::measure).pages.single().texts.map { it.text }
        assertTrue("\u2067کوک: Drop D\u2069" in tuned, tuned.toString())
        val english = layoutPrintDocument(source(entry), settings, labels, ::measure).pages.single().texts.map { it.text }
        assertTrue(english.none { text -> text.any { it in '\u2066'..'\u2069' } }, english.toString())
    }

    @Test fun `a notice of the app’s that wraps is set apart on every line`() = runTest {
        val notice = "\u2067" + List(40) { "מוצג" }.joinToString(" ") + "\u2069"
        val entry = song(lyrics(1), blocks = listOf(ChordProBlock.Comment(notice, CommentStyle.ITALIC)))
        val lines = layout(source(entry)).pages.single().texts.map { it.text }.filter { "מוצג" in it }
        assertTrue(lines.size > 1 && lines.all { it.startsWith('\u2067') && it.endsWith('\u2069') }, lines.toString())
    }

    @Test fun `the app’s own lines are set apart whole in a right-to-left song`() = runTest {
        val sung = ChordProSong(ChordProMetadata(key = "Am", time = "6/8", languages = listOf("he")), listOf(ChordProBlock.Image("chart.png")))
        val entry = PrintSong("song.cho", "שיר", "אמן", song = sung, scales = listOf(PrintScaleRow(title = "Over E7", text = "B♭")))
        val texts = layout(source(entry), PrintSettings(showScales = true)).pages.single().texts.map { it.text }
        listOf("Key: Am${METADATA_SEPARATOR}Time: 6/8", "Over E7: B♭", "Image not found: chart.png").forEach { assertTrue("\u2066$it\u2069" in texts, texts.toString()) }
    }

    @Test fun `a right-to-left title keeps its own direction after its number in the running order`() = runTest {
        val texts = layout(PrintSource("Evening", kind = PrintSource.Kind.SETLIST, songs = listOf(song(lyrics(1)).copy(index = 1, title = "שלום!"), song(lyrics(1)).copy(index = 2)))).pages.first().texts.map { it.text }
        assertTrue(texts.any { it.startsWith("1. \u2068שלום!\u2069") } && texts.any { it.startsWith("2. A song") }, texts.toString())
    }

    @Test fun `suggested scales are printed under the diagrams only when asked for and with or without the chords and are not selectable`() = runTest {
        val scales = listOf(PrintScaleRow(title = null, text = "D major · B minor"), PrintScaleRow(title = "Over E7", text = "E Mixolydian"))
        val entry = song(lyrics(1)).copy(chords = listOf(guitarChord("D")), scales = scales)
        val scaleLabels = labels.copy(scales = "Scales")
        val page = layoutPrintDocument(source(entry), PrintSettings(showChordDiagrams = true, showScales = true), scaleLabels, ::measure).pages.single()
        val printed = listOf("Scales", "D major · B minor", "Over E7: E Mixolydian").map { text -> page.texts.single { it.text == text } }
        assertTrue(printed.none { it.isSelectable })
        assertEquals(printed, printed.sortedBy { it.y })
        assertTrue(page.diagrams.single().let { it.y + it.height } < printed.first().y)
        assertTrue(printed.last().y < page.texts.single { it.text == "Line 1" }.y)
        assertTrue(layoutPrintDocument(source(entry), PrintSettings(showScales = false), scaleLabels, ::measure).pages.single().texts.none { it.text == "Scales" })
        assertTrue(layoutPrintDocument(source(entry), PrintSettings(showScales = true, showChords = false), scaleLabels, ::measure).pages.single().texts.any { it.text == "Scales" })
    }

    @Test fun `the tuning line is printed above the diagrams only with them and is not selectable`() = runTest {
        val entry = song(lyrics(1)).copy(chords = listOf(guitarChord("G")))
        val tuningLabels = labels.copy(chordTuning = "Tuning: Drop D")
        val page = layoutPrintDocument(source(entry), PrintSettings(showChordDiagrams = true), tuningLabels, ::measure).pages.single()
        val tuning = page.texts.single { it.text == "Tuning: Drop D" }
        assertFalse(tuning.isSelectable)
        assertTrue(tuning.y < page.diagrams.first().y)
        val withoutDiagrams = layoutPrintDocument(source(entry), PrintSettings(showChordDiagrams = false), tuningLabels, ::measure).pages.single()
        assertTrue(withoutDiagrams.texts.none { it.text == "Tuning: Drop D" })
    }

    @Test fun `chord diagrams wrap into rows inside the column`() = runTest {
        val settings = PrintSettings(showChordDiagrams = true, columns = 4)
        val document = layout(source(song(lyrics(1)).copy(chords = (1..12).map { guitarChord("C$it") })), settings)
        val diagrams = document.pages.single().diagrams
        val column = columnsOf(settings).first()
        assertEquals(12, diagrams.size)
        assertTrue(diagrams.map { it.y }.distinct().size > 1)
        diagrams.forEach { assertTrue(it.x >= column.start - 0.01f && it.x + it.width <= column.endInclusive + 0.01f, it.toString()) }
    }

    @Test fun `chord diagram names stay inside their column`() = runTest {
        val settings = PrintSettings(showChordDiagrams = true, columns = 4, fontSize = 20, marginMm = 25)
        val chords = listOf(
            guitarChord("b7sus4").copy(letterName = "Bbsus4"),
            guitarChord("C#m7b5/G#"),
            guitarChord("1"),
            guitarChord("4").copy(letterName = "F"),
        )
        val document = layout(source(song(lyrics(1)).copy(chords = chords)), settings)
        val page = document.pages.single()
        val columns = columnsOf(settings)
        val names = page.texts.filter { !it.isSelectable }
        assertTrue(names.any { it.text == "Bbsus4" } && names.none { it.text.endsWith("Bbsus4") && it.text != "Bbsus4" })
        // The rows flow on into the next column where the first is full, so each name is held to the one it starts in.
        fun columnOf(x: Float) = columns.indexOfLast { x >= it.start - 0.01f }
        names.forEach {
            val column = columns[columnOf(it.x)]
            assertTrue(it.x + measure(it.text, it.style) <= column.endInclusive + 0.01f, it.toString())
        }
        names.forEach { name ->
            // The diagrams of a name's row are the first line of them below it in its column.
            val rowDiagrams = page.diagrams.filter { it.y > name.y && columnOf(it.x) == columnOf(name.x) }.minOf { it.y }
            assertTrue(rowDiagrams >= name.y + name.style.size * 1.45f - 0.01f, name.toString())
        }
    }

    @Test fun `a second name is printed on a line over its name - the same line for every cell`() = runTest {
        val chords = listOf(guitarChord("5").copy(letterName = "G"), guitarChord("G7").copy(degree = "V7"), guitarChord("Xyz"))
        val texts = layout(source(song(lyrics(1)).copy(chords = chords)), PrintSettings(showChordDiagrams = true, showChordDegrees = true)).pages.single().texts
        val names = listOf("5", "G7", "Xyz").map { name -> texts.single { it.text == name } }
        val seconds = listOf("G", "V7").map { second -> texts.single { it.text == second } }
        assertEquals(1, names.map { it.y }.distinct().size)
        assertEquals(1, seconds.map { it.y }.distinct().size)
        assertTrue(seconds.first().y < names.first().y)
        seconds.forEach { assertTrue(it.style.size < names.first().style.size && !it.style.bold) }
    }

    @Test fun `the printed chords name their degrees in the key the screen counts them against`() {
        val song = ChordProParser.parse("{key: C}\n[C]One [F]two [G7]three [Bb]four")
        val tuning = ChordTuning.standard(ChordInstrument.GUITAR)
        val chords = printChordsOf(song, ChordNotation.STANDARD, tuning, emptyMap(), showsDegrees = true, analysis = printScaleAnalysisOf(song, labels.sections))
        assertEquals(listOf("I", "IV", "V7", "♭VII"), chords.map { it.degree })
        assertTrue(printChordsOf(song, ChordNotation.STANDARD, tuning, emptyMap()).all { it.degree == null })
        assertTrue(printChordsOf(song, ChordNotation.ROMAN, tuning, emptyMap(), showsDegrees = true).all { it.degree == null })
    }

    @Test fun `each key’s chords start a row under a line naming the key`() = runTest {
        val home = listOf(guitarChord("F"), guitarChord("Bb")).map { it.copy(keyName = "F") }
        val chords = home + listOf(guitarChord("Ab"), guitarChord("Db")).map { it.copy(keyName = "A♭") }
        val page = layout(source(song(lyrics(1)).copy(chords = chords)), PrintSettings(showChordDiagrams = true)).pages.single()
        val homeHeading = page.texts.single { it.text == "${labels.key}: F" }
        val heading = page.texts.single { it.text == "${labels.key}: A♭" }
        val (f, bb, ab, db) = listOf("F", "Bb", "Ab", "Db").map { name -> page.texts.single { it.text == name } }
        assertEquals(f.y, bb.y)
        assertEquals(ab.y, db.y)
        assertTrue(homeHeading.y < f.y && f.y < heading.y && heading.y < ab.y)
        assertFalse(heading.isSelectable)
    }

    @Test fun `the printed chords are grouped by the key they are first played in`() {
        val verse = "{start_of_verse}\n[F]la [Bb]la [C]la [Dm]la [F]la\n{end_of_verse}"
        val raised = "{start_of_verse}\n[Ab]la [Db]la [Eb]la [Fm]la [Ab]la\n{end_of_verse}"
        val song = ChordProParser.parse("{key: F}\n$verse\n$verse\n$raised")
        val tuning = ChordTuning.standard(ChordInstrument.GUITAR)
        val chords = printChordsOf(song, ChordNotation.STANDARD, tuning, emptyMap(), showsDegrees = true, analysis = printScaleAnalysisOf(song, labels.sections))
        assertEquals(List(4) { "F" } + List(4) { "A♭" }, chords.map { it.keyName })
        assertEquals(listOf("I", "IV", "V", "vi", "I", "IV", "V", "vi"), chords.map { it.degree })
    }

    @Test fun `only one song’s sheet is printed without its title`() = runTest {
        val untitled = PrintSettings(showTitle = false, showMetadata = false, showKey = false)
        val entry = song(lyrics(1))
        fun PrintDocument.texts() = pages.flatMap { it.texts }.map { it.text }
        assertTrue("A song" in layout(source(entry)).texts())
        val page = layout(source(entry), untitled).pages.single()
        assertTrue(page.texts.none { it.text == "A song" })
        // The song moves up into the room its heading leaves.
        fun PrintPage.lineY() = texts.single { it.text == "Line 1" }.y
        assertTrue(page.lineY() < layout(source(entry), untitled.copy(showTitle = true)).pages.single().lineY())
        val setlist = PrintSource("A setlist", kind = PrintSource.Kind.SONGS, songs = listOf(entry, entry.copy(fileName = "other.cho", title = "Another")))
        assertTrue(layout(setlist, untitled).texts().containsAll(listOf("A song", "Another")))
    }

    @Test fun `a diagram a chord directive asks for is printed where it stands`() = runTest {
        val song = ChordProParser.parse("{sov}\n[G]One\n{chord: Am}\nTwo\n{eov}")
        val chords = printChordsOf(song, ChordNotation.STANDARD, ChordTuning.standard(ChordInstrument.GUITAR), emptyMap())
        val source = source(PrintSong("song.cho", "A song", null, song = song, chords = chords))
        val page = layout(source, PrintSettings(showChordDiagrams = true)).pages.single()
        fun y(text: String) = page.texts.last { it.text.contains(text) }.y
        // G among the song's chords and Am where it stands, which is not drawn among them again.
        assertEquals(2, page.diagrams.size)
        assertTrue(y("One") < page.diagrams.last().y && page.diagrams.last().y < y("Two"))
        assertTrue(layout(source, PrintSettings(showChordDiagrams = false)).pages.single().diagrams.isEmpty())
    }

    @Test fun `a section is printed whole over a diagram the options leave out`() = runTest {
        suspend fun secondLineOf(text: String): Float {
            val source = source(PrintSong("song.cho", "A song", null, song = ChordProParser.parse(text)))
            return layout(source, PrintSettings(showChordDiagrams = false)).pages.single().texts.single { it.text.contains("Two") }.y
        }
        assertEquals(secondLineOf("{soc}\n[G]One\nTwo\n{eoc}"), secondLineOf("{soc}\n[G]One\n{chord: Am}\nTwo\n{eoc}"))
    }

    @Test fun `a missing song prints no diagrams`() = runTest {
        val entry = PrintSong("gone.cho", "Gone", null, song = null, chords = listOf(guitarChord("D")))
        assertTrue(layout(source(entry), PrintSettings(showChordDiagrams = true)).pages.single().diagrams.isEmpty())
    }

    @Test fun `how a song is played is a row of its own under the heading with its transposition`() = runTest {
        val entry = PrintSong("song.cho", "A song", "Artist", transposition = -3, song = ChordProSong(
            ChordProMetadata(key = "B", capo = 2, tempo = "96", time = "3/4"), listOf(ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(1)))))
        val texts = layout(source(entry)).pages.single().texts
        assertEquals("Key: B   Transposition: -3   Capo: 2   Tempo: 96 BPM   Time: 3/4", texts.single { it.text.startsWith("Key:") }.text)
        assertTrue(texts.any { it.text == "Artist" })
        val withoutDetails = layout(source(entry), PrintSettings(showMetadata = false)).pages.single().texts
        assertTrue(withoutDetails.none { it.text == "Artist" } && withoutDetails.any { it.text.startsWith("Key: B") })
        assertEquals("Tempo: 96 BPM   Time: 3/4", layout(source(entry), PrintSettings(showKey = false)).pages.single().texts.single { it.text.startsWith("Tempo") }.text)
        assertEquals("Key: B   Transposition: -3   Capo: 2", layout(source(entry), PrintSettings(showTempo = false)).pages.single().texts.single { it.text.startsWith("Key") }.text)
        assertTrue(layout(source(entry.copy(transposition = 0, song = entry.song!!.copy(metadata = ChordProMetadata(capo = 0))))).pages.single().texts.none { it.style == PrintStyle(11f, gray = 90, direction = WritingDirection.LEFT_TO_RIGHT) })
    }

    @Test fun `a capo says how the chords under it are named`() = runTest {
        val entry = PrintSong("song.cho", "A song", null, song = ChordProSong(
            ChordProMetadata(key = "F#m", capo = 2), listOf(ChordProBlock.Section(SectionType.Verse, "Verse", lyrics(1)))))
        suspend fun row(entry: PrintSong) = layout(source(entry)).pages.single().texts.single { it.text.startsWith("Key:") }.text
        assertEquals("Key: F#m   Capo: 2 (chords as they sound)", row(entry.copy(areChordsSounding = true)))
        assertEquals("Key: F#m   Capo: 2 (Em shapes)", row(entry.copy(shapesKey = "Em")))
        assertEquals("Key: F#m   Capo: 2", row(entry))
    }

    @Test fun `the feature switches leave out what they take away whatever the options say`() {
        val chosen = PrintSettings(showChords = true, showTabs = true, showChordDiagrams = true, showScales = true, showKey = true, showTempo = true)
        assertEquals(chosen.copy(showScales = false), chosen.withinFeatures(areScalesEnabled = false, isMetronomeEnabled = true))
        assertEquals(chosen.copy(showTempo = false), chosen.withinFeatures(areScalesEnabled = true, isMetronomeEnabled = false))
        assertEquals(chosen, chosen.withinFeatures(areScalesEnabled = true, isMetronomeEnabled = true))
    }

    @Test fun `a hidden grid prints nothing - its section and heading neither`() = runTest {
        val text = "{start_of_intro}\n{start_of_grid}\n{x_campfire_hidden}\n| Fmaj7 | Bb |\n{end_of_grid}\n{end_of_intro}\n\n" +
            "{start_of_verse}\n{x_campfire_over: Intro}\n[C]Sung words\n{start_of_grid}\n{x_campfire_hidden}\n| Dm7 |\n{end_of_grid}\n{end_of_verse}"
        val texts = layout(source(song(emptyList(), ChordProParser.parse(text).blocks))).pages.flatMap { it.texts }.map { it.text }
        assertTrue("Sung words" in texts && "Verse" in texts, texts.toString())
        assertTrue(texts.none { it == "Intro" || it.startsWith("Fmaj7") || it.startsWith("Dm7") }, texts.toString())
    }
}
