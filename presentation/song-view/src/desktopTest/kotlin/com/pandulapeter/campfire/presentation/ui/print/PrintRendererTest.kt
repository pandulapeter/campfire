/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.notation.NotationFixtures
import com.pandulapeter.campfire.presentation.ui.notation.parseNotationDrawing
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotNull

/** Exercises real shaping, canvas rasterization and PDF encoding, including Hungarian and musical symbols. */
internal class PrintRendererTest {

    init {
        registerComposeUiRuntime()
    }

    @Test fun `a text of no direction is read by its first letter`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        suspend fun leftmost(text: String) = renderer.selectableText(PrintPage(listOf(PrintText(text, 0f, 0f, PrintStyle(14f))))).minBy { it.x }.text
        assertEquals("!", leftmost("שלום!"))
        assertEquals("H", leftmost("Hello!"))
        assertEquals("1", leftmost("1. \u2068שלום!\u2069"))
    }

    @Test fun `selectable rectangles come from the same shaping as the page image`() = runBlocking {
        val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr)
        val renderer = PrintRenderer(measurer)
        val content = "Árvíztűrő e\u0301 \uD83D\uDE42 ♯ ♭ \u200Bpadding\u00A0"
        val page = PrintPage(listOf(PrintText(content, 23f, 31f, PrintStyle(14f)),
            PrintText("Am/G", 78f, 10f, PrintStyle(14f, bold = true))))
        val glyphs = renderer.selectableText(page)
        assertEquals(content.replace("\u200B", "").replace('\u00A0', ' ') + "Am/G", glyphs.joinToString("") { it.text })
        assertTrue(glyphs.all { it.width > 0 && it.height > 0 })
        assertTrue(glyphs.none { it.text.length == 1 && it.text.single().isSurrogate() })
        val textStyle = TextStyle(fontFamily = FontFamily.Default, fontSize = 14.sp,
            fontWeight = FontWeight.Normal, fontStyle = FontStyle.Normal, fontFeatureSettings = "liga=0")
        val layout = measurer.measure(content, textStyle,
            softWrap = false, density = Density(1f), layoutDirection = LayoutDirection.Ltr)
        val expected = layout.getBoundingBox(0)
        // The emoji's face is taller than the text's, and a reader takes rectangles of different bottoms for two lines.
        val tallest = content.indices.map { layout.getBoundingBox(it) }.maxBy { it.height }
        // Fallback font metrics can put the rectangle above the text's origin, notably on Linux with emoji.
        // Selection must follow the actual shaping, including that offset, rather than assume the origin is a corner.
        val first = glyphs.first()
        assertEquals(23f + expected.left, first.x, "First glyph's horizontal placement")
        assertEquals(setOf(31f + tallest.top to tallest.height), glyphs.filterNot { it.style.bold }.map { it.y to it.height }.toSet(), "The text's one line")
        assertEquals(expected.width, first.width, "First glyph's width")
        val expectedBold = measurer.measure("Am/G", textStyle.copy(fontWeight = FontWeight.Bold),
            softWrap = false, density = Density(1f), layoutDirection = LayoutDirection.Ltr).getBoundingBox(0)
        val bold = glyphs.first { it.style.bold }
        assertEquals(78f + expectedBold.left, bold.x, "Bold glyph's horizontal placement")
        assertEquals(10f + expectedBold.top, bold.y, "Bold glyph's vertical placement")
        assertEquals(expectedBold.width, bold.width, "Bold glyph's width")
        assertEquals(expectedBold.height, bold.height, "Bold glyph's height")
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "unicode.pdf").writeBytes(renderer.pdfBytes(PrintDocument(300f, 120f, listOf(page)), "Unicode"))
        }
        Unit
    }

    @Test fun `the text layer writes a lyric's spaces as spaces and only its marked padding as no-break spaces`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val page = PrintPage(listOf(PrintText("is a\u00A0\u2060\u00A0\u00A0\u200Bhouse", 10f, 10f, PrintStyle(14f))))
        assertEquals("is a \u00A0\u00A0house", renderer.selectableText(page).joinToString("") { it.text })
    }

    @Test fun `exports a positioned song for the importer regression fixture`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val parsed = ChordProParser.parse("""
            {title: Árvíztűrő dal}
            {artist: Péter}
            {key: Am}
            {start_of_verse: Verse 1}
            [Am]Őrizzük a [F]dalt!
            [C]Words and [G/B]chords.
            {end_of_verse}
        """.trimIndent())
        val document = layoutPrintDocument(PrintSource("Árvíztűrő dal", songs = listOf(
            PrintSong("round-trip.cho", "Árvíztűrő dal", "Péter", song = parsed))),
            PrintSettings(columns = 2), PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing",
                DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid",
                    intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG")), renderer::width)
        val glyphs = renderer.selectableText(document.pages.single())
        assertTrue(glyphs.any { it.style.bold })
        val lyric = assertNotNull(document.pages.single().texts.firstOrNull { it.text.startsWith("Őrizzük") })
        val chord = document.pages.single().texts.first { it.text == "Am" }
        assertEquals(lyric.x, chord.x)
        assertTrue(chord.y < lyric.y)
        val bytes = renderer.pdfBytes(document, "Árvíztűrő dal")
        assertTrue(bytes.decodeToString().contains("/ToUnicode"))
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "campfire.pdf").writeBytes(bytes)
        }
        Unit
    }

    @Test fun `exports both columns in song reading order`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val parsed = ChordProParser.parse("{title: Column song}\n{start_of_verse: Verse 1}\n" +
            (1..30).joinToString("\n") { "[Am]Line ${it.toString().padStart(2, '0')} singing [F]together." } + "\n{end_of_verse}")
        val document = layoutPrintDocument(PrintSource("Column song", songs = listOf(
            PrintSong("columns.cho", "Column song", null, song = parsed))), PrintSettings(columns = 2),
            PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus",
                bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG")), renderer::width)
        val page = document.pages.single()
        assertTrue(page.texts.first { it.text.startsWith("Line 01") }.x < document.width / 2)
        assertTrue(page.texts.first { it.text.startsWith("Line 30") }.x > document.width / 2)
        val lines = renderer.selectableText(page).joinToString("") { it.text }
        assertTrue(lines.indexOf("Line 01") < lines.indexOf("Line 30"))
        val bytes = renderer.pdfBytes(document, "Column song")
        val content = contentStreams(bytes).single().let(::inflate).decodeToString()
        assertEquals(63, Regex("] TJ").findAll(content).count(), "Each chord row and lyric row must be one text object, not isolated letters.")
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "campfire-columns.pdf").writeBytes(bytes)
        }
        Unit
    }

    @Test fun `exports every column of a full page in song reading order`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        // Short pairs that never wrap, as many as leave the last column with only a few of them (a single one in the
        // three columns), the way the page a song ends on does.
        listOf(Triple(3, true, 28), Triple(4, false, 68), Triple(4, true, 44)).forEach { (columns, isLandscape, lineCount) ->
            val name = "campfire-columns-$columns${if (isLandscape) "-landscape" else ""}"
            val parsed = ChordProParser.parse("{title: Column song}\n{start_of_verse: Verse 1}\n" +
                (1..lineCount).joinToString("\n") { "[Am]Line ${it.toString().padStart(3, '0')} [F]sung." } + "\n{end_of_verse}")
            val document = layoutPrintDocument(PrintSource("Column song", songs = listOf(
                PrintSong("$name.cho", "Column song", null, song = parsed))), PrintSettings(isLandscape = isLandscape, columns = columns),
                PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus",
                    bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG")), renderer::width)
            val page = document.pages.single()
            assertEquals(columns, page.texts.filter { it.text.startsWith("Line ") }.map { it.x }.distinct().size, name)
            val bytes = renderer.pdfBytes(document, "Column song")
            System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
                File(directory).mkdirs()
                File(directory, "$name.pdf").writeBytes(bytes)
            }
        }
    }

    @Test fun `exports four columns of the largest text filled to their edges`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val parsed = ChordProParser.parse("{title: Dense}\n{start_of_verse: Verse 1}\n" +
            (1..40).joinToString("\n") { "[Am]Line ${it.toString().padStart(3, '0')} singing all the [F]words of a long line together" } + "\n{end_of_verse}")
        val document = layoutPrintDocument(PrintSource("Dense", songs = listOf(PrintSong("dense.cho", "Dense", null, song = parsed))),
            PrintSettings(columns = 4, fontSize = 20, marginMm = 10),
            PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus",
                bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG")), renderer::width)
        assertTrue(document.pages.size > 1)
        val bytes = renderer.pdfBytes(document, "Dense")
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "campfire-columns-dense.pdf").writeBytes(bytes)
        }
        Unit
    }

    @Test fun `renders all pages of a multilingual setlist`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val parsed = ChordProParser.parse("""
            {title: Árvíztűrő tükörfúrógép}
            {artist: Péter}
            {key: D}
            {capo: 2}
            {tempo: 96}
            {time: 3/4}
            {start_of_verse: Verse 1}
            [D]Words and [A7]chords stay together, ♯ and ♭.
            [Bm]Őrizzük a [G]dalt, éljen a zene!
            {end_of_verse}
            {comment: Play gently}
            {start_of_chorus: Chorus}
            [*Everybody][G]Sing along [D]under the stars.
            {end_of_chorus}
            {chorus}
            {start_of_tab: Guitar}
            e|--0--2--3--2--0--|
            B|--3--3--3--3--3--|
            G|--2--2--2--2--2--|
            D|--0--0--0--0--0--|
            {end_of_tab}
            {start_of_grid}
            | D . | G . | A7 . | D . |
            {end_of_grid}
        """.trimIndent())
        val first = PrintSong("one.cho", "Árvíztűrő tükörfúrógép", "Péter", index = 1, song = parsed)
        val second = first.copy(fileName = "two.cho", title = "Under the stars", index = 2,
            song = parsed.copy(blocks = parsed.blocks + List(90) { ChordProParser.parse("[D]Another line of music [A7]to keep on the next page.").blocks.single() }))
        val document = layoutPrintDocument(PrintSource("Campfire concert", "Rehearsal with friends", "2026-10-01", PrintSource.Kind.SETLIST, listOf(first, second)),
            PrintSettings(columns = 2), PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG")), renderer::width)
        assertTrue(document.pages.size >= 4)
        val bytes = renderer.pdfBytes(document, "Campfire concert")
        val contents = bytes.decodeToString()
        assertEquals(document.pages.size, Regex("/Subtype /Image").findAll(contents).count())
        assertTrue(contents.contains("/Count ${document.pages.size}"))
        assertTrue(bytes.size < document.pages.size * 120_000, "A page of print should compress to well under 120 KB.")
        val width = ceil(document.width * 3).toInt()
        val height = ceil(document.height * 3).toInt()
        imageStreams(bytes).forEach { assertEquals((width + 1) / 2 * height, inflate(it).size) }
        // Opt-in output for manual visual QA. Ordinary test runs leave no files behind.
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "setlist.pdf").writeBytes(bytes)
        }
        Unit
    }

    @Test fun `exports a song of cut sections for visual QA`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val parsed = ChordProParser.parse("""
            {title: Cut sections}
            {key: D}
            {start_of_chorus: Chorus}
            [D]Sing along [G]under the stars,
            {comment: Softly}
            [A]hum it [D]low,
            {transpose: 2}
            [D]sing it once [G]again.
            {end_of_chorus}
            {start_of_verse: Verse 1}
            [D]Words before the break,
            {column_break}
            [G]words after it.
            {end_of_verse}
            {start_of_tab: Riff}
            e|--0--2--3--|
            B|--3--3--3--|
            {end_of_tab}
            {start_of_tab: Riff}
            e|--5--7--8--|
            B|--5--5--5--|
            {end_of_tab}
        """.trimIndent())
        val document = layoutPrintDocument(PrintSource("Cut sections", songs = listOf(PrintSong("cut.cho", "Cut sections", null, song = parsed))),
            PrintSettings(columns = 2), PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG")), renderer::width)
        assertTrue(document.pages.isNotEmpty())
        val bytes = renderer.pdfBytes(document, "Cut sections")
        // Opt-in output for manual visual QA. Ordinary test runs leave no files behind.
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "cut-sections.pdf").writeBytes(bytes)
        }
        Unit
    }

    @Test fun `exports a right-to-left song from the right edge for the importer regression fixture`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val labels = PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing",
            DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid",
                intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG"))
        val parsed = ChordProParser.parse("""
            {title: שיר ערש}
            {artist: נעמי}
            {key: Am}
            {start_of_verse: Verse 1}
            [Am]לילה [F]טוב, [C]ילדה [G]קטנה
            [Dm]שירי Hello [E7]world עכ[Am]שיו
            {end_of_verse}
        """.trimIndent())
        val document = layoutPrintDocument(PrintSource("שיר ערש", songs = listOf(PrintSong("hebrew.cho", "שיר ערש", "נעמי", song = parsed))),
            PrintSettings(), labels, renderer::width, measureLyric = renderer::lyricLayout)
        val texts = document.pages.single().texts
        val lyric = texts.single { it.text.startsWith("לילה") }
        assertEquals(document.width - PrintSettings().marginMm * 72f / 25.4f, lyric.x + renderer.width(lyric.text, lyric.style), 1f)
        // A Hebrew word's chord ends where its first letter starts, at the word's right, and a Latin word's chord starts
        // over its first letter, at the word's left.
        val am = texts.first { it.text == "Am" }
        assertEquals(lyric.x + renderer.width(lyric.text, lyric.style), am.x + renderer.width("Am", am.style), 1f)
        val mixed = texts.single { it.text.startsWith("שירי") }
        val world = renderer.lyricLayout(mixed.text, mixed.style, mixed.formatting, listOf(mixed.text.indexOf("world"))).anchors.single()
        assertTrue(!world.isRightToLeft)
        assertEquals(mixed.x + world.x, texts.single { it.text == "E7" }.x, 0.01f)
        val bytes = renderer.pdfBytes(document, "שיר ערש")
        val columns = layoutPrintDocument(PrintSource("שורות", songs = listOf(PrintSong("hebrew-columns.cho", "שורות", null, song = ChordProParser.parse(
            "{title: שורות}\n{start_of_verse: Verse 1}\n" + (1..30).joinToString("\n") { "[Am]שורה ${it.toString().padStart(2, '0')} שרים [F]ביחד." } + "\n{end_of_verse}",
        )))), PrintSettings(columns = 2), labels, renderer::width, measureLyric = renderer::lyricLayout)
        val page = columns.pages.single()
        assertTrue(page.texts.first { it.text.startsWith("שורה 01") }.x > columns.width / 2)
        assertTrue(page.texts.first { it.text.startsWith("שורה 30") }.x < columns.width / 2)
        val columnBytes = renderer.pdfBytes(columns, "שורות")
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "campfire-hebrew.pdf").writeBytes(bytes)
            File(directory, "campfire-hebrew-columns.pdf").writeBytes(columnBytes)
        }
        Unit
    }

    @Test fun `converts pixels to gray by luminance`() {
        assertEquals(76, printGray(0xFFFF0000.toInt()))
        assertEquals(149, printGray(0xFF00FF00.toInt()))
        assertEquals(255, printGray(0xFFFFFFFF.toInt()))
        assertEquals(0, printGray(0xFF000000.toInt()))
    }

    @Test fun `reusing the page bitmap leaks nothing between pages`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val top = PrintPage(listOf(PrintText(text = "MMMMMMMM", x = 10f, y = 5f, style = PrintStyle(20f))))
        val bottom = PrintPage(listOf(PrintText(text = "MMMMMMMM", x = 10f, y = 70f, style = PrintStyle(20f))))
        val bytes = renderer.pdfBytes(PrintDocument(width = 100f, height = 100f, pages = listOf(top, bottom, top)), "Pages")
        val width = 300
        val pages = imageStreams(bytes).map { stream -> unpack(inflate(stream), width) }
        assertEquals(3, pages.size)
        fun inked(page: IntArray, rows: IntRange) = rows.any { row -> (0 until width).any { page[row * width + it] != 15 } }
        assertTrue(inked(pages[0], 0 until 120))
        assertTrue(!inked(pages[1], 0 until 120), "The second page must not show the first page's text.")
        assertTrue(inked(pages[1], 200 until 300))
        assertContentEquals(pages[0], pages[2])
    }

    @Test fun `each page draws its own system of a tune, the same every time it is drawn`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val low = NotationFixtures.system("""<path d="M0 80h360v12h-360z"/>""")
        val drawing = assertNotNull(parseNotationDrawing(listOf(NotationFixtures.HEADER, NotationFixtures.SYSTEM, low)))
        fun page(system: Int) = PrintPage(texts = emptyList(), notations = listOf(PrintNotation(drawing, system, x = 5f, y = 5f, scale = 0.25f)))
        val first = page(0)
        val second = page(1)
        val bytes = renderer.pdfBytes(PrintDocument(width = 100f, height = 100f, pages = listOf(first, second, first)), "Systems")
        val width = 300
        val pages = imageStreams(bytes).map { stream -> unpack(inflate(stream), width) }
        fun inked(page: IntArray, rows: IntRange) = rows.any { row -> (0 until width).any { page[row * width + it] != 15 } }
        // At a quarter of a point to the unit and three pixels to the point, 5 points down: the first system's staff
        // lines, 55.6 and 61.6 units down, fall on rows 56 and 61, and the second system is a bar from row 75 to row 84.
        assertTrue(inked(pages[0], 55 until 63))
        assertTrue(!inked(pages[1], 0 until 74), "The second page must draw only the second system.")
        assertTrue(inked(pages[1], 76 until 83))
        assertContentEquals(pages[0], pages[2])
    }

    private fun imageStreams(bytes: ByteArray): List<ByteArray> {
        val text = String(bytes, Charsets.ISO_8859_1)
        return Regex("""/Subtype /Image [^>]*/Length (\d+) >>\nstream\n""").findAll(text).map { match ->
            bytes.copyOfRange(match.range.last + 1, match.range.last + 1 + match.groupValues[1].toInt())
        }.toList()
    }

    private fun contentStreams(bytes: ByteArray): List<ByteArray> {
        val text = String(bytes, Charsets.ISO_8859_1)
        return Regex("""<< /Filter /FlateDecode /Length (\d+) >>\nstream\n""").findAll(text).map { match ->
            bytes.copyOfRange(match.range.last + 1, match.range.last + 1 + match.groupValues[1].toInt())
        }.toList()
    }

    private fun inflate(stream: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(stream)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (!inflater.finished()) {
            val count = inflater.inflate(buffer)
            check(count > 0 || !inflater.needsInput()) { "The image stream ended early." }
            output.write(buffer, 0, count)
        }
        inflater.end()
        return output.toByteArray()
    }

    /** One four-bit level per pixel, 15 being white. */
    private fun unpack(packed: ByteArray, width: Int): IntArray {
        val rowBytes = (width + 1) / 2
        val height = packed.size / rowBytes
        return IntArray(width * height) { index ->
            val byte = packed[index / width * rowBytes + index % width / 2].toInt() and 255
            if (index % width % 2 == 0) byte shr 4 else byte and 15
        }
    }

    @Test fun `a page drawn on is written in colour with a highlighter under the words and a pen over them`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        fun mark(tool: LyricMark.Tool, color: LyricMark.Color, y: Float) = PrintMark(tool, color, listOf(Offset(0f, y), Offset(60f, y)), fontSize = 20f, left = Float.NEGATIVE_INFINITY, right = Float.POSITIVE_INFINITY)
        val words = PrintText("\u2588\u2588\u2588", 10f, 10f, PrintStyle(20f))
        val plain = PrintPage(listOf(words))
        val page = plain.copy(marks = listOf(mark(LyricMark.Tool.PEN, LyricMark.Color.RED, 20f), mark(LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.YELLOW, 40f)))
        val pdf = renderer.pdfBytes(PrintDocument(80f, 60f, listOf(plain, page)), "Drawn").decodeToString()
        assertEquals(listOf("DeviceGray /BitsPerComponent 4", "DeviceRGB /BitsPerComponent 8"), Regex("/ColorSpace /(\\w+ /BitsPerComponent \\d)").findAll(pdf).map { it.groupValues[1] }.toList())
        assertEquals(renderer.selectableText(plain), renderer.selectableText(page))
        val bitmap = ImageBitmap(80, 60)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(80f, 60f)) { renderer.draw(this, page, 1f) }
        val pixels = IntArray(80 * 60).also { bitmap.readPixels(it) }
        fun colorAt(x: Int, y: Int) = pixels[y * 80 + x].let { Triple(it shr 16 and 255, it shr 8 and 255, it and 255) }
        assertTrue(colorAt(20, 20).let { it.first > 180 && it.second < 100 }, "The pen is over the words: ${colorAt(20, 20)}")
        assertTrue(colorAt(3, 45).let { it.first > 240 && it.third < 220 }, "The highlighter is yellow: ${colorAt(3, 45)}")
    }

    @Test fun `a highlighter printed on several rows shows no seam where they meet`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        fun mark(top: Float, bottom: Float) =
            PrintMark(LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.YELLOW, listOf(Offset(30f, 5f), Offset(30f, 55f)), fontSize = 20f, left = Float.NEGATIVE_INFINITY, right = Float.POSITIVE_INFINITY, top = top, bottom = bottom)
        val page = PrintPage(emptyList(), marks = listOf(mark(Float.NEGATIVE_INFINITY, 20.3f), mark(20.3f, 40.7f), mark(40.7f, Float.POSITIVE_INFINITY)))
        listOf(1f, 1.7f, 3f).forEach { scale ->
            val size = (60 * scale).toInt()
            val bitmap = ImageBitmap(size, size)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(size.toFloat(), size.toFloat())) { renderer.draw(this, page, scale) }
            val column = IntArray(size).also { bitmap.readPixels(it, startX = (30 * scale).toInt(), startY = 0, width = 1, height = size) }
            assertEquals(1, column.slice((8 * scale).toInt()..(52 * scale).toInt()).distinct().size, "At $scale")
        }
    }

    @Test fun `details are printed gray and lyrics black`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val song = ChordProParser.parse("{title: Gray}\n{key: D}\n{tempo: 96}\nWords that are sung in black")
        val document = layoutPrintDocument(PrintSource("Gray", songs = listOf(PrintSong("gray.cho", "Gray", "Artist", song = song))),
            PrintSettings(), PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG")), renderer::width)
        val page = document.pages.first()
        val scale = 3f
        val width = ceil(document.width * scale).toInt()
        val height = ceil(document.height * scale).toInt()
        val bitmap = ImageBitmap(width, height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(width.toFloat(), height.toFloat())) {
            renderer.draw(this, page, scale)
        }
        fun darkest(text: PrintText): Int {
            val left = (text.x * scale).toInt()
            val top = (text.y * scale).toInt()
            val right = ((text.x + renderer.width(text.text, text.style)) * scale).toInt()
            val bottom = ((text.y + text.style.size * 1.2f) * scale).toInt()
            val pixels = IntArray((right - left) * (bottom - top))
            bitmap.readPixels(pixels, startX = left, startY = top, width = right - left, height = bottom - top)
            return pixels.minOf { it shr 16 and 255 }
        }
        assertTrue(darkest(page.texts.first { it.text.startsWith("Key:") }) >= 70)
        assertTrue(darkest(page.texts.first { it.text.startsWith("Words") }) <= 30)
    }

    @Test fun `chord diagrams are drawn in their boxes and left out of the selectable text`() = runBlocking {
        val renderer = PrintRenderer(TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr))
        val song = ChordProParser.parse("{title: Shapes}\n{define: F base-fret 1 frets 1 3 3 2 1 1 fingers 1 3 4 2 1 1}\n[G]Words [C]sung [D]over [F]chords and [Bm]a barre")
        val labels = PrintLabels("Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing", DefaultSectionLabels(verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG"))
        suspend fun page(chords: List<PrintChord>, settings: PrintSettings) = layoutPrintDocument(
            PrintSource("Shapes", songs = listOf(PrintSong("shapes.cho", "Shapes", "Artist", song = song, chords = chords))), settings, labels, renderer::width,
        ).pages.single()
        val withoutDiagrams = renderer.selectableText(page(emptyList(), PrintSettings())).joinToString("") { it.text }
        val pages = ChordInstrument.entries.map { ChordTuning.standard(it) }.map { instrument ->
            val chords = printChordsOf(song, ChordNotation.STANDARD, instrument, emptyMap())
            assertEquals(listOf("G", "C", "D", "F", "Bm"), chords.map { it.name })
            page(chords, PrintSettings(showChordDiagrams = true))
        }
        pages.forEach { page ->
            assertEquals(5, page.diagrams.size)
            assertEquals(withoutDiagrams, renderer.selectableText(page).joinToString("") { it.text })
            val scale = 3f
            val width = ceil(595.276f * scale).toInt()
            val height = ceil(841.89f * scale).toInt()
            val bitmap = ImageBitmap(width, height)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(width.toFloat(), height.toFloat())) {
                renderer.draw(this, page, scale)
            }
            page.diagrams.forEach { diagram ->
                val left = (diagram.x * scale).toInt()
                val top = (diagram.y * scale).toInt()
                val pixels = IntArray((diagram.width * scale).toInt() * (diagram.height * scale).toInt())
                bitmap.readPixels(pixels, startX = left, startY = top, width = (diagram.width * scale).toInt(), height = (diagram.height * scale).toInt())
                assertTrue(pixels.count { (it shr 16 and 255) < 60 } > pixels.size / 50, diagram.toString())
            }
        }
        System.getenv("CAMPFIRE_PRINT_QA_DIR")?.let { directory ->
            File(directory).mkdirs()
            File(directory, "chord-diagrams.pdf").writeBytes(renderer.pdfBytes(PrintDocument(595.276f, 841.89f, pages), "Chord diagrams"))
        }
        Unit
    }

    @Test fun `Hebrew and Persian are drawn in Inter in every weight and their lines are as tall as a Latin one`() {
        val fonts = File(System.getProperty("campfire.presentationResources"), "commonMain/composeResources/font")
        val inter = FontFamily(
            listOf("regular" to FontWeight.Normal, "medium" to FontWeight.Medium, "bold" to FontWeight.Bold)
                .map { (name, weight) -> Font("inter_$name", File(fonts, "inter_$name.ttf").readBytes(), weight) },
        )
        val measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr)
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).forEach { weight ->
            // A face fallen back to has a line height of its own. The second text holds a zero-width non-joiner.
            fun boxes(text: String) = measurer.measure(text, TextStyle(fontFamily = inter, fontWeight = weight, fontSize = 100.sp), softWrap = false)
                .let { layout -> text.indices.map { layout.getBoundingBox(it) }.filter { it.width > 0f }.map { it.top to it.bottom }.toSet() }
            val latin = boxes("Hello")
            listOf("הבה נגילה שָׁלוֹם", "من می\u200cروم، چطور؟ ۱۲۳", "Hello گل יום").forEach { assertEquals(latin, boxes(it), "$it $weight") }
        }
    }
}
