/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.presentation.ui.print.paddingRuns
import kotlin.math.ceil
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordPaddingTest {

    /** The line the way ChordPro writes it, each chord in brackets where it sits. */
    private fun lyrics(line: String): ChordProLine.Lyrics {
        val text = StringBuilder()
        val chords = mutableListOf<ChordProLine.Lyrics.Chord>()
        var index = 0
        while (index < line.length) {
            if (line[index] == '[') {
                val end = line.indexOf(']', index)
                chords += ChordProLine.Lyrics.Chord(position = text.length, name = line.substring(index + 1, end), isAnnotation = false)
                index = end + 1
            } else {
                text.append(line[index++])
            }
        }
        return ChordProLine.Lyrics(text = text.toString(), chords = chords)
    }

    /** Every character is 10 wide, and every chord [chordWidth], the gap included. */
    private fun ChordProLine.Lyrics.padded(
        chordWidth: Float = 45f,
        paragraphDirection: WritingDirection? = WritingDirection.LEFT_TO_RIGHT,
        widestJoined: Float = 200f,
    ) =
        padLyricsToFitChords(
            chordWidths = chords.map { chordWidth },
            gap = 0f,
            paddingWidth = 10f,
            measureWidth = { it.length * 10f },
            widestJoined = widestJoined,
            paragraphDirection = paragraphDirection,
        )

    @Test
    fun `marked padding opens each run of padding with a mark and leaves the text’s own spaces unmarked`() {
        fun ChordProLine.Lyrics.padded(marksPadding: Boolean) =
            padLyricsToFitChords(chordWidths = listOf(70f, 10f), gap = 0f, paddingWidth = 10f, measureWidth = { it.length * 10f }, widestJoined = 200f, paragraphDirection = null, marksPadding = marksPadding)
        val line = lyrics("[Am]is a [C]house")
        assertEquals("is\u00A0a\u00A0\u2060\u00A0\u00A0\u200Bhouse", line.padded(marksPadding = true).text)
        assertEquals(line.padded(marksPadding = false).text, line.padded(marksPadding = true).text.replace("\u2060", ""))
    }

    @Test
    fun `extra padding goes before the offsets asked for - the chords and formatting moving with the text`() {
        val line = lyrics("lo[Em]ve and [C]more").copy(
            formatting = listOf(
                ChordProLine.Lyrics.Formatting(0, 4, ChordProLine.Lyrics.Formatting.Style.BOLD),
                ChordProLine.Lyrics.Formatting(9, 13, ChordProLine.Lyrics.Formatting.Style.ITALIC),
            ),
        )
        val padded = line.padLyricsToFitChords(
            chordWidths = listOf(10f, 10f),
            gap = 0f,
            paddingWidth = 10f,
            measureWidth = { it.length * 10f },
            widestJoined = 200f,
            paragraphDirection = null,
            marksPadding = true,
            extraPadding = mapOf(0 to 2, 5 to 1, 9 to 1),
        )

        assertEquals("\u2060\u00A0\u00A0love \u2060\u00A0and \u200B\u2060\u00A0more", padded.text)
        assertEquals(listOf('v', 'm'), padded.chords.map { padded.text[it.position] })
        assertEquals(listOf("love", "more"), padded.formatting.map { padded.text.substring(it.start, it.end) })
    }

    @Test
    fun `a chord only line breaks between its chords and nowhere else`() {
        val padded = lyrics("[C] [G] [Am] [F]").padded()
        assertFalse(' ' in padded.text)
        assertEquals(3, padded.text.count { it == '​' })
        assertFalse(padded.text.endsWith('​'))
        padded.chords.drop(1).forEach { chord -> assertEquals('​', padded.text[chord.position - 1]) }
    }

    @Test
    fun `formatting covers the same words after padding never the padding`() {
        val line = lyrics("[C]a b [G]cd").copy(
            formatting = listOf(
                ChordProLine.Lyrics.Formatting(0, 1, ChordProLine.Lyrics.Formatting.Style.BOLD),
                ChordProLine.Lyrics.Formatting(2, 6, ChordProLine.Lyrics.Formatting.Style.ITALIC),
            ),
        )
        val padded = line.padded(chordWidth = 80f)

        assertEquals("a", padded.text.substring(padded.formatting[0].start, padded.formatting[0].end))
        assertTrue(padded.text.substring(padded.formatting[1].start, padded.formatting[1].end).endsWith("cd"))
        assertEquals('b', padded.text[padded.formatting[1].start])
    }

    @Test
    fun `a chord row breaks before its chords and never before a mark`() {
        val line = ChordProParser.parse("[C]   | [G] x4").blocks.filterIsInstance<ChordProBlock.Section>().single().lines.single() as ChordProLine.Lyrics
        listOf(5f, 45f).forEach { chordWidth ->
            val padded = line.padded(chordWidth = chordWidth)

            padded.chords.zipWithNext().filter { (_, next) -> next.isMark }.forEach { (chord, mark) ->
                val before = padded.text.substring(chord.position, mark.position)
                assertFalse(before.any { it == ' ' || it == '\u200B' }, "$chordWidth: ${chord.name} ${mark.name}")
            }
            assertEquals('\u200B', padded.text[padded.chords.single { it.name == "G" }.position - 1])
        }
    }

    @Test
    fun `a word is never broken between its chords`() {
        assertFalse('​' in lyrics("wo[C]n[G]der").padded().text)
    }

    @Test
    fun `a padded fragment keeps its trailing space with its chord`() {
        val padded = lyrics("[C]Hello [G]world").padded(chordWidth = 100f)
        assertEquals(1, padded.text.count { it == '​' })
        assertFalse(padded.text.endsWith('​'))
        assertTrue(padded.text.startsWith("Hello "))
        assertEquals('​', padded.text[padded.chords[1].position - 1])
    }

    @Test
    fun `the inner spaces of a fragment stay ordinary`() {
        val padded = lyrics("[C]Hello world [G]x").padded(chordWidth = 30f)
        assertTrue(padded.text.startsWith("Hello world ​"))
    }

    @Test
    fun `no row ends under a chord’s name - the words it reaches over stay together`() {
        val padded = lyrics("[C]I will go on [G]a[D]nd on").padded(chordWidth = 60f)
        assertEquals("I\u00A0will go on ​a", padded.text.substringBefore("\u00A0\u00A0"))
        assertEquals("nd\u00A0on", padded.text.substring(padded.chords[2].position).trimEnd('\u00A0'))
        // A name wider than any column has room for joins no more words than one has room for.
        assertEquals("a\u00A0b\u00A0c d", lyrics("[C]a b c d").padded(chordWidth = 300f, widestJoined = 50f).text.trimEnd('\u00A0'))
    }

    @Test
    fun `however a line is wrapped a chord’s name ends within its row and a last chord follows its word - unless they are wider than any column`() {
        var joinCount = 0
        repeat(5_000) { seed ->
            val random = Random(seed)
            val line = randomLine(random)
            // Some names are wider than all that is kept together, as a long annotation is, or are once they have their gap and
            // the rest of a space beside them.
            val widths = line.chords.map { 5f * if (random.nextInt(6) == 0) random.nextInt(36, 81) else random.nextInt(2, 41) }
            fun isWide(index: Int) = widths.getOrElse(index) { 0f } + 20f > WIDEST_JOINED
            fun padded(widestJoined: Float) =
                line.padLyricsToFitChords(chordWidths = widths, gap = 10f, paddingWidth = 10f, measureWidth = { it.length * 10f }, widestJoined = widestJoined, paragraphDirection = null)
            val padded = padded(widestJoined = WIDEST_JOINED)
            val runs = runsOf(padded.text)
            // What wraps where nothing is joined is a run of its own however wide it is.
            val unjoinedText = padded(widestJoined = 0f).text
            val widestUnjoined = runsOf(unjoinedText).maxOf { unjoinedText.widthOf(it) }
            val case = "Seed $seed: ${padded.text.replace(BREAK_OPPORTUNITY, '|').replace(PADDING, '_')} under $widths at ${padded.chords.map { it.position }}"
            assertEquals(line.text.filterNot(Char::isWhitespace), padded.text.filterNot { it.isWhitespace() || it == PADDING || it == BREAK_OPPORTUNITY }, case)
            joinCount += runsOf(unjoinedText).size - runs.size
            runs.forEach { run ->
                val wideNames = widths.filterIndexed { index, _ -> isWide(index) && padded.chords[index].position <= run.last && (padded.chords.getOrNull(index + 1)?.position ?: padded.text.length) > run.first }.sumOf { it + 20.0 }.toFloat()
                assertTrue(padded.text.widthOf(run) <= maxOf(WIDEST_JOINED + wideNames, widestUnjoined), "A run is too wide. $case")
            }
            // Cards and columns are cut as wide as the widest line is unwrapped.
            padded.chords.forEachIndexed { index, chord ->
                assertTrue(padded.text.widthOf(0 until chord.position, isTrimmed = false) + widths[index] <= padded.text.widthOf(padded.text.indices, isTrimmed = false), "The name of chord $index is past the line’s end. $case")
            }
            // The padding under such a name is not what decides how far its words are kept together.
            fun countedWidthOf(range: IntRange) = padded.text.widthOf(range) - widths.indices.filter { isWide(it) && (padded.chords.getOrNull(it + 1)?.position ?: padded.text.length) - 1 in range }
                .sumOf { 10 * maxOf(0, ceil(widths[it] / 10 + 1).toInt() - (line.chords.getOrNull(it + 1)?.position ?: line.text.length) + line.chords[it].position) }
            for (column in listOf(WIDEST_JOINED, WIDEST_JOINED + 10f, 2 * WIDEST_JOINED, 4 * WIDEST_JOINED)) {
                if (runs.any { padded.text.widthOf(it) > column }) continue
                padded.chords.forEachIndexed { index, chord ->
                    val run = runs.indexOfFirst { chord.position in it }.takeIf { it >= 0 } ?: return@forEachIndexed
                    val row = rowsOf(padded.text, runs, column).first { chord.position in it }
                    fun isJoinedAsFarAsItMay(first: Int) = first !in 0 until runs.lastIndex || countedWidthOf(runs[first].first..runs[first + 1].last) > WIDEST_JOINED
                    val end = padded.text.widthOf(row.first until chord.position, isTrimmed = false) + widths[index]
                    assertTrue(end <= column || isJoinedAsFarAsItMay(run), "The name of chord $index is cut off at $column. $case")
                    val isAlone = index == line.chords.lastIndex && line.text.substring(line.chords[index].position).isBlank() && row.first == chord.position
                    val hasWordBefore = line.text.substring(line.chords.getOrNull(index - 1)?.position ?: 0, line.chords[index].position).isNotBlank()
                    val isBesideWide = isWide(index) || isWide(index - 1)
                    assertTrue(!isAlone || !hasWordBefore || isBesideWide || isJoinedAsFarAsItMay(run - 1), "The last chord stands alone at $column. $case")
                }
            }
        }
        assertTrue(joinCount > 1_000, "Only $joinCount breaks were left out.")
    }

    /** A line of up to eight words, chords before, inside, and after them, some of the first words having none. */
    private fun randomLine(random: Random): ChordProLine.Lyrics {
        val text = StringBuilder()
        repeat(random.nextInt(1, 9)) { word ->
            if (word > 0) text.append(" ".repeat(if (random.nextInt(8) == 0) 2 else 1))
            repeat(random.nextInt(1, 9)) { text.append(if (random.nextInt(4) == 0) "[C]a" else "a") }
        }
        if (random.nextInt(3) == 0) text.append(if (random.nextBoolean()) " [D]" else "[D]")
        return lyrics(if ('[' in text) text.toString() else "$text [D]")
    }

    /** What [text] is wrapped between: what ends in a space or a break opportunity, none being empty of both. */
    private fun runsOf(text: String): List<IntRange> = buildList {
        var start = 0
        text.indices.forEach { index ->
            val isBreak = text[index] == ' ' || text[index] == BREAK_OPPORTUNITY
            val isNextBreak = text.getOrNull(index + 1).let { it == ' ' || it == BREAK_OPPORTUNITY }
            if (isBreak && !isNextBreak || index == text.lastIndex) {
                add(start..index)
                start = index + 1
            }
        }
    }

    /** The rows [text] is wrapped into in a column as wide as [column], between its [runs]. */
    private fun rowsOf(text: String, runs: List<IntRange>, column: Float): List<IntRange> = runs.fold(emptyList()) { rows, run ->
        val row = rows.lastOrNull()
        if (row != null && text.widthOf(row.first..run.last) <= column) rows.dropLast(1).plusElement(row.first..run.last) else rows.plusElement(run)
    }

    /** Every character but the break opportunities is 10 wide, and the spaces at a row's end are left out of it. */
    private fun String.widthOf(range: IntRange, isTrimmed: Boolean = true) =
        substring(range.first, range.last + 1).filter { it != BREAK_OPPORTUNITY }.let { if (isTrimmed) it.trimEnd(' ') else it }.length * 10f

    @Test
    fun `no more is kept together than a column has room for - whatever holds it together`() {
        // The padding of the word before the last chord, the start of that word before its own chord, and names inside words.
        fun runCount(line: String, chordWidth: Float) = runsOf(lyrics(line).padded(chordWidth = chordWidth).text).size
        assertEquals(2, runCount("[Cmaj7]me [Bbmaj7]", chordWidth = 110f))
        assertEquals(1, runCount("[Cmaj7]me [Bbmaj7]", chordWidth = 90f))
        assertEquals(2, runCount("some[C]where [Am7]", chordWidth = 90f))
        assertEquals(1, runCount("some[C]where [Am7]", chordWidth = 60f))
        assertEquals(2, runCount("lo[C]ve y[A]ou m[D]y", chordWidth = 90f))
    }

    @Test
    fun `the last chord of a line without any other goes with the word before it`() {
        assertEquals("Some long line to play\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0", lyrics("Some long line to play [D7]").padded().text)
    }

    @Test
    fun `numbers are never joined by a space in a line read from the right`() {
        val line = lyrics("[Am]1 2 3 4")
        assertTrue(line.padded(chordWidth = 60f, paragraphDirection = WritingDirection.RIGHT_TO_LEFT).text.startsWith("1 2 3 4"))
        assertTrue(line.padded(chordWidth = 60f).text.startsWith("1\u00A02\u00A03\u00A04"))
    }

    @Test
    fun `the padding is told from the spaces kept with it`() {
        val line = lyrics("play [D7] [G]next")
        val text = line.padLyricsToFitChords(chordWidths = listOf(20f, 20f), gap = 10f, paddingWidth = 10f, measureWidth = { it.length * 10f }, widestJoined = 200f, paragraphDirection = null, marksPadding = true).text
        val runs = text.paddingRuns()
        assertEquals("play  next", text.filterIndexed { index, character -> !runs[index] && character != PADDING_MARK && character != BREAK_OPPORTUNITY }.replace(PADDING, ' '))
    }

    @Test
    fun `a chord without words of its own is never sent off from the word it is played after`() {
        val padded = lyrics("[C]Hello world [G] [D]").padded(chordWidth = 30f)
        assertTrue(padded.text.startsWith("Hello world\u00A0\u00A0"))
        assertEquals(1, padded.text.count { it == '​' })
        assertEquals('​', padded.text[padded.chords[2].position - 1])
        // A word and a name too wide for a column together are two rows, as either would be broken inside it otherwise.
        assertEquals(2, lyrics("[C]Hello world [G] [D]").padded(chordWidth = 30f, widestJoined = 70f).text.count { it == '​' })
    }

    @Test
    fun `chord positions point at their fragments`() {
        val padded = lyrics("[C]Hello [G]world [Am]again").padded(chordWidth = 100f)
        assertEquals('H', padded.text[padded.chords[0].position])
        assertEquals('w', padded.text[padded.chords[1].position])
        assertEquals('a', padded.text[padded.chords[2].position])
    }

    @Test
    fun `a line read the paragraph’s way is padded the same in either direction or none`() {
        val latin = lyrics("[C]Hello [G]world [Am]again")
        assertEquals(latin.padded(paragraphDirection = null), latin.padded(paragraphDirection = WritingDirection.LEFT_TO_RIGHT))
        val hebrew = lyrics("[Am]שלום [C]עולם [G]שוב")
        assertEquals(hebrew.padded(paragraphDirection = null), hebrew.padded(paragraphDirection = WritingDirection.RIGHT_TO_LEFT))
    }

    @Test
    fun `the padding of a latin word or a number in a hebrew line keeps to its own run`() {
        mapOf("[Am]שלום [C]Hello [G]עולם" to "Hello", "[Am]שיר [C]1 [D]2 [G]עולם" to "1").forEach { (line, word) ->
            val padded = lyrics(line).padded(chordWidth = 100f, paragraphDirection = WritingDirection.RIGHT_TO_LEFT)
            val piece = padded.text.substring(padded.chords[1].position, padded.chords[2].position)
            assertTrue(piece.startsWith("$word\u200E\u00A0"), line)
            assertTrue(piece.endsWith("\u00A0\u200E\u200B"), line)
        }
    }

    @Test
    fun `the padding of a hebrew word in a latin line keeps to its own run`() {
        val padded = lyrics("[C]Hello [Am]שלום [G]world").padded(chordWidth = 100f)
        val piece = padded.text.substring(padded.chords[1].position, padded.chords[2].position)
        assertEquals(2, piece.count { it == '\u200F' })
        assertTrue(piece.startsWith("שלום\u200F"))
    }

    @Test
    fun `formatting keeps its words around a direction mark`() {
        val line = lyrics("[Am]שלום [C]Hello [G]עולם").copy(
            formatting = listOf(ChordProLine.Lyrics.Formatting(5, 11, ChordProLine.Lyrics.Formatting.Style.BOLD)),
        )
        val padded = line.padded(chordWidth = 100f, paragraphDirection = WritingDirection.RIGHT_TO_LEFT)
        assertEquals("Hello\u200E\u00A0", padded.text.substring(padded.formatting.single().start, padded.formatting.single().end))
    }

    @Test
    fun `padding goes only between syllables of any script and leaves each one whole`() {
        listOf(
            "नमस[G]्ते दुनि[D]या",
            "म[C]हारा[G]ष्ट्र",
            "ಕನ[A]್ನಡ",
            "น้[Am]ำใจ",
            "Vie[F]̣̂t",
            "Hi 👨‍[D]👩‍👧 there",
            "我[C]爱[G]你",
        ).forEach { file ->
            val line = ChordProParser.parse(file).blocks.filterIsInstance<ChordProBlock.Section>().single().lines.single() as ChordProLine.Lyrics
            val padded = line.padded()
            // Spaces, padding, and break opportunities left out, what comes before each chord is a run of whole clusters.
            fun letters(text: String) = text.filterNot { it == ' ' || it == ' ' || it == '​' }
            padded.chords.forEach { chord ->
                val before = letters(padded.text.substring(0, chord.position))
                assertTrue(letters(line.text).startsWith(before), file)
                assertTrue(Graphemes.isBoundary(letters(line.text), before.length), "$file: ${chord.name}")
            }
        }
    }

    @Test
    fun `every script is padded with no-break spaces`() {
        listOf('a'.code, 'ש'.code, 'ب'.code, '1'.code, ' '.code).forEach { assertEquals('\u00A0', chordPaddingAfter(it)) }
    }

    private companion object {
        const val WIDEST_JOINED = 200f
    }
}
