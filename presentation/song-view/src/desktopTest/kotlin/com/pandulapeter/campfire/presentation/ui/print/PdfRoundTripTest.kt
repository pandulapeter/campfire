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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.formats.document.PdfTextExtractor
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.LocalizedStrings
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.print_capo_sounding
import com.pandulapeter.campfire.presentation.resources.print_label_value
import com.pandulapeter.campfire.presentation.resources.print_time
import com.pandulapeter.campfire.presentation.resources.song_details_capo_shapes
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_transposition
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_capo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Every song of :libs:chordpro's corpus printed as the export prints it in one column at the default size, and its PDF read
 * back as the import reads any PDF: the title, every lyric in reading order, and every chord over its syllable come back.
 * The export's other layouts are measured by the import corpus's Campfire documents rather than pinned here.
 */
class PdfRoundTripTest {

    init {
        registerComposeUiRuntime()
    }

    private val renderer = PrintRenderer(
        measurer = TextMeasurer(createFontFamilyResolver(), LocaleList("en"), Density(1f), LayoutDirection.Ltr),
        monospaceFontFamily = bundledFontFamily("jetbrains_mono_regular" to FontWeight.Normal, "jetbrains_mono_bold" to FontWeight.Bold),
        textFontFamily = bundledFontFamily("inter_regular" to FontWeight.Normal, "inter_medium" to FontWeight.Medium, "inter_bold" to FontWeight.Bold),
    )
    private val songRenderer = testSongRenderer()
    private val labels = PrintLabels(
        "Key", "Transposition", "Capo", "Tempo", "$TEMPO_VALUE BPM", "Time", "Missing",
        DefaultSectionLabels(
            verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus",
            solo = "Solo", outro = "Outro", abc = "ABC notation", lilyPond = "LilyPond", svg = "SVG",
        ),
    )

    private val corpus = File(requireNotNull(javaClass.getResource("/corpus")).toURI()).listFiles().orEmpty()
        .filter { it.extension == "cho" }.sortedBy { it.name }.associate { it.name to printable(it.readText().removePrefix("\uFEFF")) }

    /**
     * [text] without what the export prints but the import does not read back as it was: a text block, whose prose comes
     * back as lyrics, and a bracket naming no chord (`[x]`), which is printed in bold like a chord but not taken for one.
     */
    private fun printable(text: String) = text
        .replace(Regex("\\{start_of_textblock\\}.*?\\{end_of_textblock\\}\n", RegexOption.DOT_MATCHES_ALL), "")
        .replace("[x]", "")

    @Test
    fun `a song printed to a PDF in one column and imported back keeps its title, its lyrics in order, and every chord on its word`() =
        assertRoundTrips(PrintSettings())

    @Test
    fun `a song printed at the tightest and the widest line spacing and imported back keeps its lyrics and every chord on its word`() {
        assertRoundTrips(PrintSettings(lineSpacing = LineSpacing.MIN))
        assertRoundTrips(PrintSettings(lineSpacing = LineSpacing.MAX))
    }

    @Test
    fun `a song printed with its chords furthest from its words and imported back keeps every chord on its word at every line spacing`() =
        listOf(LineSpacing.MIN, 0, LineSpacing.MAX).forEach { assertRoundTrips(PrintSettings(lineSpacing = it, chordDistance = ChordDistance.MAX)) }

    @Test
    fun `a song printed with its chords on backgrounds and its lyrics in bold and imported back keeps every chord on its word`() =
        assertRoundTrips(PrintSettings(showChordBackgrounds = true, showLyricsBold = true))

    @Test
    fun `a song printed with its chords inline and imported back keeps every chord on its word`() {
        // An annotation (`[*Riff]`) is only words in brackets once it is among the others.
        fun chordsOnly(text: String) = text.replace("[*Riff]", "").replace("[*twice]", "")
        assertRoundTrips(PrintSettings(showChordsInline = true), ::chordsOnly)
        assertRoundTrips(PrintSettings(showChordsInline = true, showChordBackgrounds = true, showLyricsBold = true), ::chordsOnly)
    }

    @Test
    fun `a song drawn all over is imported back from its PDF as one with no drawing`() = runBlocking {
        val text = "{title: River song}\n\n{start_of_verse}\n[Bm]Hello [A]river\nFlow on to the sea\n{end_of_verse}\n"
        val stroke = "{x_campfire_mark: tool=\"%s\" color=\"red\" at=\"0\" to=\"8\" span=\"400\" path=\"-20 -30 440 0\"}\n"
        val drawn = text.replace("[Bm]", stroke.format("highlighter") + stroke.format("pen") + "[Bm]").replace("Flow", stroke.format("pen") + "Flow")
        val (plain, imported) = listOf(text, drawn).map { songRenderer.transposedSong(it, transposition = 0, spelling = UserPreferences.ChordSpelling.Default) }.map { roundTrip(it, PrintSettings()) }
        assertEquals(plain, imported)
    }

    @Test
    fun `the lines of a short verse stay together in a PDF imported back at the widest line spacing and chord distance`() = runBlocking {
        val failures = mutableListOf<String>()
        listOf(listOf("[Am]Hello [G]river", "[F]Flow on to the [C]sea"), listOf("[Am]هر روز [G]میبینم", "[F]تو را در [C]خواب")).forEach { lines ->
            listOf(2, 4).forEach { count ->
                val verse = List(count) { lines[it % 2] }.joinToString("\n")
                listOf("{title: River song}\n\n$verse\n", "{title: River song}\n{artist: Somebody}\n{key: Am}\n\n{start_of_verse}\n$verse\n{end_of_verse}\n").forEach { text ->
                    val song = songRenderer.transposedSong(text, transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
                    listOf(ChordDistance.MIN, ChordDistance.MAX).forEach { chordDistance ->
                        val sizes = sungLinesBySection(roundTrip(song, PrintSettings(lineSpacing = LineSpacing.MAX, chordDistance = chordDistance)))
                        if (sizes != listOf(count)) failures += "$count lines at $chordDistance: $sizes"
                    }
                }
            }
        }
        assertEquals(emptyList(), failures)
    }

    /** How many sung lines each run of them without a blank line or another block between them has. */
    private fun sungLinesBySection(song: ChordProSong) = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { section ->
        section.lines.fold(mutableListOf(0)) { runs, line ->
            if ((line as? ChordProLine.Lyrics)?.text?.isNotBlank() == true) runs[runs.lastIndex]++ else runs += 0
            runs
        }
    }.filter { it > 0 }

    private fun assertRoundTrips(settings: PrintSettings, prepare: (String) -> String = { it }) = runBlocking {
        val failures = corpus.mapNotNull { (name, text) ->
            val original = songRenderer.transposedSong(prepare(text), transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
            val imported = roundTrip(original, settings)
            val expected = lyricsOf(original)
            val actual = lyricsOf(imported)
            if (titleOf(original) == titleOf(imported) && isInOrder(expected, actual)) null else "$name:\n  expected ${titleOf(original)} $expected\n  actual   ${titleOf(imported)} $actual"
        }
        assertEquals(emptyList(), failures, failures.joinToString("\n\n"))
    }

    /** Whatever its letters come out as where no font has them, the lines around them are printed whole and nothing ends the export. */
    @Test
    fun `a song of any title and words is printed with every line around them`() = runBlocking {
        (HardName.entries.map { it.name to it.text } + HardText.entries.map { it.name to it.text }).forEach { (name, text) ->
            // Pages long, a text is printed once, as the words of a song, which are where a song has so many.
            val isLong = text.length > 1_000
            val header = if (isLong) "{title: River}\n\n{start_of_verse}" else "{title: River $text}\n{artist: $text}\n\n{start_of_verse: $text}"
            val written = "$header\n[Am]Hello river\n[G]$text\n[C]Goodbye river\n{end_of_verse}\n" + if (isLong) "" else "{comment: $text}\n"
            val song = songRenderer.transposedSong(written, transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
            listOf(PrintSettings(), PrintSettings(showChordsInline = true, showLyricsBold = true)).take(if (isLong) 1 else 2).forEach { settings ->
                val printed = extracted(song, settings).pages.flatMap { it.lines }.joinToString("\n") { line -> line.spans.joinToString("") { it.text } }.filterNot(Char::isWhitespace)
                assertTrue("Hello" in printed && "Goodbye" in printed && printed.indexOf("Hello") < printed.indexOf("Goodbye"), "$name:\n${printed.take(500)}")
            }
        }
    }

    @Test
    fun `a drawn grid printed to a PDF and imported back is its grid lines again`() = runBlocking {
        val text = "{title: Grid song}\n\n{start_of_grid}\nIntro |: Am . . . | C . G . :| x2\n| F . . . |1 % :|2 E7 . . . |.\n{end_of_grid}\n"
        val original = songRenderer.transposedSong(text, transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
        val imported = roundTrip(original, PrintSettings())
        assertEquals(gridLinesOf(original), gridLinesOf(imported))
    }

    @Test
    fun `the details of a song printed in any language of the app are read back from its PDF`() = runBlocking {
        val text = "{title: River song}\n{key: Bm}\n{capo: 2}\n{tempo: 96}\n{time: 3/4}\n\n{start_of_verse}\n[Bm]Hello [A]river\n{end_of_verse}\n"
        val song = songRenderer.transposedSong(text, transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
        // Under a capo marked as either kind, the key comes back as the shapes', as an imported file holds it.
        val cases = listOf<Pair<String, (PrintSong) -> PrintSong>>(
            "Bm" to { it.copy(transposition = 2) },
            "Am" to { it.copy(transposition = 2, areChordsSounding = true) },
            "Am" to { it.copy(transposition = 2, shapesKey = "Am") },
        )
        for (language in AppLanguage.entries - AppLanguage.SYSTEM_DEFAULT) {
            val labels = labelsIn(language)
            for ((key, played) in cases) {
                val file = ChordSheetConverter.convert(extracted(song, PrintSettings(), labels, played)).single()
                val details = ChordProParser.parse(file).metadata
                assertEquals(listOf(key, 2, "96", "3/4"), listOf(details.key, details.capo, details.tempo, details.time), "$language:\n$file")
                assertFalse(labels.transposition in file, "$language:\n$file")
            }
        }
    }

    @Test
    fun `the marks setting a right-to-left language’s details apart stay out of the PDF’s text`() = runBlocking {
        val text = "{title: River song}\n{key: Bm}\n{tempo: 96}\n{time: 3/4}\n\n{start_of_verse}\n[Bm]Hello [A]river\n{end_of_verse}\n"
        val song = songRenderer.transposedSong(text, transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
        for (language in listOf(AppLanguage.HEBREW, AppLanguage.PERSIAN)) {
            val sheet = extracted(song, PrintSettings(), labelsIn(language))
            val printed = sheet.pages.flatMap { it.lines }.joinToString("\n") { line -> line.spans.joinToString("") { it.text } }
            assertFalse(printed.any { it in '\u2066'..'\u2069' }, "$language:\n$printed")
            val details = ChordProParser.parse(ChordSheetConverter.convert(sheet).single()).metadata
            assertEquals(listOf("Bm", "96", "3/4"), listOf(details.key, details.tempo, details.time), "$language:\n$printed")
        }
    }

    @Test
    fun `a line cut among words read against its song is imported back with its words apart and in order`() = runBlocking {
        val line = "שלום [Am]" + (1..12).joinToString(" ") { "hello, [G]river $it" }
        val song = songRenderer.transposedSong("{title: River song}\n{meta: language he}\n\n{start_of_verse}\n$line\n{end_of_verse}\n", transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
        val (expected, actual) = listOf(song, roundTrip(song, PrintSettings())).map { lyricsOf(it).joinToString(" ") }
        assertEquals(expected, actual)
    }

    @Test
    fun `chords over words and numbers read against their song are imported back on them from one row`() = runBlocking {
        val lines = mapOf(
            "he" to listOf("שלום [Am]hello [G]river", "שלום [Am]12 [G]34 [C]עולם", "[Am]hello [G]river 12 [C]sun [D]שלום", "שלום [Am]hello, [G]river [F]עולם [C]sun [D]moon"),
            "en" to listOf("hello [Am]שלום [G]עולם river", "[C]hello [Am]שלום [G]עולם [F]river"),
        )
        lines.forEach { (language, texts) ->
            texts.forEach { line ->
                val song = songRenderer.transposedSong("{title: River song}\n{meta: language $language}\n\n{start_of_verse}\n$line\n{end_of_verse}\n", transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
                assertEquals(lyricsOf(song), lyricsOf(roundTrip(song, PrintSettings())), line)
            }
        }
    }

    @Test
    fun `a wide chord wherever it stands in a phrase read against its song hangs from its word with no more room on a row than its name is wide`() = runBlocking {
        val failures = listOf("river", "(river)", "12").flatMap { word -> (0 until 40).map { word to it } }.mapNotNull { (word, index) ->
            val line = "שלום hello " + (0 until 40).joinToString(" ") { if (it == index) "$word [F#m7b5/C#]o" else "$word o" }
            val song = songRenderer.transposedSong("{title: River song}\n{meta: language he}\n\n{start_of_verse}\n$line\n{end_of_verse}\n", transposition = 0, spelling = UserPreferences.ChordSpelling.Default)
            val document = layoutPrintDocument(PrintSource("River song", songs = listOf(PrintSong("song.cho", "River song", null, song = song))), PrintSettings(), labels, renderer::width, measureLyric = renderer::lyricLayout)
            val texts = document.pages.single().texts
            val name = texts.single { it.text == "F#m7b5/C#" }
            val row = texts.filter { " o" in it.text.replace(PADDING, ' ') && it.y > name.y }.minBy { it.y }
            val letters = row.text.indices.filter { row.text[it] == 'o' }
            val anchors = renderer.lyricLayout(row.text, row.style, row.formatting, letters).anchors
            // A single one is a space of the song's own, which no row ends at.
            val room = texts.maxOf { text -> Regex("$PADDING{2,}").findAll(text.text).sumOf { it.value.length } } * renderer.width(" ", row.style)
            val nameWidth = renderer.width(name.text + " ", name.style)
            "$word $index: $room of $nameWidth".takeIf { room > nameWidth || anchors.none { abs(row.x + it.x - name.x) < 1f } }
        }
        assertEquals(emptyList(), failures)
    }

    /** The labels the export screen resolves in [language], from the strings themselves. */
    private fun labelsIn(language: AppLanguage): PrintLabels {
        val locale = AppLocale.findByCode(language.id)
        return labels.copy(
            key = LocalizedStrings.get(Res.string.song_editor_insert_key, locale),
            transposition = LocalizedStrings.get(Res.string.song_details_transposition, locale),
            capo = LocalizedStrings.get(Res.string.song_editor_insert_capo, locale),
            tempo = LocalizedStrings.get(Res.string.song_editor_insert_tempo, locale),
            tempoValue = LocalizedStrings.getFormatted(Res.string.song_details_tempo, TEMPO_VALUE, locale = locale),
            time = LocalizedStrings.get(Res.string.print_time, locale),
            labelledValue = LocalizedStrings.getFormatted(Res.string.print_label_value, LABELLED_LABEL, LABELLED_VALUE, locale = locale),
            capoWithShapes = LocalizedStrings.getFormatted(Res.string.song_details_capo_shapes, LABELLED_VALUE, SHAPES_KEY, locale = locale),
            capoSounding = LocalizedStrings.getFormatted(Res.string.print_capo_sounding, LABELLED_VALUE, locale = locale),
            isRightToLeft = language.layoutDirection == AppLanguage.Direction.RIGHT_TO_LEFT,
        )
    }

    private fun gridLinesOf(song: ChordProSong) = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
        .filterIsInstance<ChordProLine.Grid>().map { it.tokens }

    /** [song] printed as the export prints it and read back as the import reads it. */
    private suspend fun roundTrip(song: ChordProSong, settings: PrintSettings): ChordProSong =
        ChordProParser.parse(ChordSheetConverter.convert(extracted(song, settings)).single())

    /** What the import extracts from the PDF of [song], printed as [played] says it is played. */
    private suspend fun extracted(
        song: ChordProSong,
        settings: PrintSettings,
        labels: PrintLabels = this.labels,
        played: (PrintSong) -> PrintSong = { it },
    ): ChordSheet {
        val printed = songRenderer.notatedSong(song, UserPreferences.ChordSpelling.Default)
        val title = song.metadata.title.orEmpty()
        val entry = played(PrintSong("song.cho", title, song.metadata.artist, song = printed))
        val document = layoutPrintDocument(PrintSource(title, songs = listOf(entry)), settings, labels, renderer::width, measureLyric = renderer::lyricLayout)
        return PdfTextExtractor.extract(renderer.pdfBytes(document, title))
    }

    /** Whether every line of [expected] is one of [actual], in their order, whatever else [actual] holds between them. */
    private fun isInOrder(expected: List<String>, actual: List<String>): Boolean {
        val rest = actual.iterator()
        return expected.all { line -> rest.asSequence().any { it == line } }
    }

    private fun titleOf(song: ChordProSong) = song.metadata.title?.replace('\u00A0', ' ')

    /**
     * Every lyric line of [song] in order, each word with the chords set in it before it, and the chords after the last
     * word after the line. What a chord stands on within its word is left out, and so are comments and section labels,
     * which a reader of any PDF may take for lyrics: this test pins what every good reader gets, and what a reader of
     * Campfire's exports in particular gets is measured by the import corpus.
     */
    private fun lyricsOf(song: ChordProSong): List<String> = song.blocks.flatMap(::lyricsOf)

    private fun lyricsOf(block: ChordProBlock): List<String> = when (block) {
        is ChordProBlock.Section -> block.lines.filterIsInstance<ChordProLine.Lyrics>().map(::byWord)
        is ChordProBlock.ChorusRecall -> block.blocks.flatMap(::lyricsOf)
        else -> emptyList()
    }

    private fun byWord(line: ChordProLine.Lyrics): String {
        val words = Regex("[^\\s\u00A0]+").findAll(line.text).toList()
        val chords = line.chords.groupBy { chord -> words.indexOfFirst { chord.position <= it.range.last }.takeIf { it >= 0 } ?: words.size }
        return (words.mapIndexed { index, word -> chords[index].orEmpty().joinToString("") { "[${it.name}]" } + word.value } +
            chords[words.size].orEmpty().joinToString("") { "[${it.name}]" }).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /**
     * The faces the export prints in, read from the files the app bundles: the system's own faces, which a renderer
     * built without them falls back on, differ from one operating system to the next, and so would what is tested.
     */
    private fun bundledFontFamily(vararg faces: Pair<String, FontWeight>) = FontFamily(
        faces.map { (name, weight) -> Font(identity = name, data = File(System.getProperty("campfire.presentationResources"), "commonMain/composeResources/font/$name.ttf").readBytes(), weight = weight) },
    )
}
