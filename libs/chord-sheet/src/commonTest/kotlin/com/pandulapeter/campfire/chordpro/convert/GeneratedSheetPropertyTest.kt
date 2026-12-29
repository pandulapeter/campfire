/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.convert.GeneratedSheet.LabelStyle
import com.pandulapeter.campfire.chordpro.convert.GeneratedSheet.Layout
import com.pandulapeter.campfire.chordpro.convert.GeneratedSheet.Spacing
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * What is promised of any song pasted as a chord sheet: every word and chord comes back once, in order, and over the
 * syllable it stood over, under the label it stood under, no line of the song is read as anything else, and a converted
 * song converted again is the same song.
 *
 * Left out, since a reader could not tell them either: right-to-left songs (`PlainTextRoundTripTest` writes those), a line of
 * chord names alone, a name sung behind the room its line's chords need, a chord one column into a word, a row whose chords
 * stand one space apart, a song with no row of several chords, one of too few lines to show that its blank lines only space
 * them, and, with the chords behind the words, a line of chords alone right over a line that has none.
 */
class GeneratedSheetPropertyTest {

    @Test
    fun `a song pasted with its chords over the words comes back whole`() = SEEDS.forEach { seed ->
        val random = Random(seed)
        val sheet = random.sheet()
        val layout = random.layout()
        val text = sheet.asRows(layout)
        val kept = sheet.unreadLines(layout)
        val read = read(seed, text, isPage = false, kept = kept)
        assertSameSong(sheet, read, seed, text)
        if (layout.spacing != Spacing.NONE) assertSameStanzas(sheet, read, seed, text)
        assertEquals(sheet.withoutNamesIn(kept).header, read.header, "Seed $seed\n$text")

        val plain = Layout(Spacing.ONE, hasTabs = false, indent = 0, LabelStyle.BRACKETS)
        val keptAgain = read.unreadLines(plain)
        val again = read(seed, read.asRows(plain), isPage = false, kept = keptAgain)
        assertEquals(read.withoutNamesIn(keptAgain), again, "Seed $seed, read again\n$text")
    }

    @Test
    fun `a song pasted with its chords behind the words comes back whole`() = SEEDS.forEach { seed ->
        val random = Random(seed)
        val layout = random.layout()
        val sheet = random.sheetBehind(layout.spacing)
        val text = sheet.asBehind(layout, areRowsBehind = random.nextBoolean())
        val kept = sheet.unreadLines(layout)
        val read = read(seed, text, isPage = false, kept = kept).withFullMinors()
        assertSameSong(sheet.withFullMinors(), read, seed, text)
        // With a blank line after every line as well, each stays a stanza of its own.
        if (layout.spacing == Spacing.ONE) assertSameStanzas(sheet, read, seed, text)
        assertEquals(sheet.withoutNamesIn(kept).header, read.header, "Seed $seed\n$text")
    }

    @Test
    fun `stanzas of one line with their chords in brackets stay apart on a page`() = SEEDS.forEach { seed ->
        val random = Random(seed)
        val sheet = random.hymn()
        val text = sheet.asBrackets(Layout(Spacing.ONE, hasTabs = false, indent = 0, LabelStyle.BRACKETS))
        val knownTitle = PageTitle(sheet.header.title, sheet.header.artist)
        assertSameSong(sheet, read(seed, text, isPage = true, knownTitle = knownTitle), seed, text)
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), knownTitle = knownTitle, isPage = true).single()
        song.split("\n\n").forEach { stanza -> assertTrue(stanza.lines().count { it.isNotBlank() && !it.startsWith('{') } <= 1, "Seed $seed\n$text\n->\n$song") }
    }

    /** Its header is left to the caller, who knows the page's title. */
    @Test
    fun `a song a page writes with its chords in brackets among the words comes back whole`() = SEEDS.forEach { seed ->
        val random = Random(seed)
        val sheet = random.sheet(isLabelled = true).let { it.copy(header = it.header.copy(under = null)) }
        // A heading of a word also sung (`Coro`) needs its brackets or its colon to tell the page from finished ChordPro.
        val layout = random.layout().copy(labelStyle = listOf(LabelStyle.COLON, LabelStyle.BRACKETS).random(random))
        val text = sheet.asBrackets(layout)
        val read = read(seed, text, isPage = true, knownTitle = PageTitle(sheet.header.title, sheet.header.artist))
        assertSameSong(sheet, read, seed, text)
        if (layout.spacing != Spacing.NONE) assertChorusesEnd(sheet, read, seed, text)
    }

    /** No text pasted ends the conversion, and none of the song around it is lost for it. */
    @Test
    fun `a song around any text comes back whole`() = (HardName.entries.map { it.name to it.text } + HardText.entries.map { it.name to it.text }).forEach { (name, text) ->
        listOf(false, true).forEach { isPage ->
            listOf("G        D\nDown by the river\n$text\nC        G\nSang until morning", "$text\n\n[G]Down by the [D]river\nSang until morning", text).forEachIndexed { index, pasted ->
                val converted = ChordSheetConverter.convert(ChordSheet.ofPlainText(pasted), isPage = isPage).joinToString("\n").replace(CHORD, "")
                ChordProParser.parse(converted)
                if (index < 2) assertTrue("Down by the river" in converted && "Sang until morning" in converted, "$name, a page: $isPage\n${converted.take(500)}")
            }
            ChordSheetConverter.convertFragment(text)
        }
    }

    /** A minor's small letter spelled out, as the converter may or may not do. */
    private fun GeneratedSheet.withFullMinors() = copy(
        parts = parts.map { part ->
            part.copy(lines = part.lines.map { line -> line.copy(chords = line.chords.map { if (it.name.first().isLowerCase()) it.copy(name = "${it.name.uppercase()}m") else it }) })
        },
    )

    private fun assertSameSong(meant: GeneratedSheet, read: GeneratedSheet, seed: Int, text: String) {
        assertEquals(meant.parts.flatMap { it.lines }.joinToString("\n"), read.parts.flatMap { it.lines }.joinToString("\n"), "Seed $seed\n$text")
        assertEquals(meant.parts.mapNotNull { it.label?.lowercase() }, read.parts.mapNotNull { it.label?.lowercase() }, "Seed $seed\n$text")
        val types = read.parts.flatMap { part -> part.lines.map { part.type } }
        meant.parts.flatMap { part -> part.lines.map { part.type } }.forEachIndexed { index, type -> if (type != null) assertEquals(type, types[index], "Seed $seed, line $index\n$text") }
    }

    /** Whether no part with no label is read into the chorus or bridge over it. */
    private fun assertChorusesEnd(meant: GeneratedSheet, read: GeneratedSheet, seed: Int, text: String) {
        val types = read.parts.flatMap { part -> part.lines.map { part.type } }
        meant.parts.flatMap { part -> part.lines.map { part.label } }.forEachIndexed { index, label ->
            if (label == null) assertTrue(types[index] == null || types[index] == "verse", "Seed $seed, line $index is in a ${types[index]}\n$text")
        }
    }

    /** Whether every blank line between two stanzas with no label is still between them, and none is inside one. */
    private fun assertSameStanzas(meant: GeneratedSheet, read: GeneratedSheet, seed: Int, text: String) {
        val readParts = read.parts.flatMapIndexed { index, part -> part.lines.map { index } }
        val meantParts = meant.parts.flatMapIndexed { index, part -> part.lines.map { index } }
        for (line in 1 until meantParts.size) {
            val (above, under) = meantParts[line - 1] to meantParts[line]
            if (listOf(above, under).any { part -> meant.parts[part].let { it.label != null || it.lines.all { line -> line.words.isEmpty() } } }) continue
            assertEquals(above == under, readParts[line - 1] == readParts[line], "Seed $seed, stanza at line $line\n$text")
        }
    }

    /**
     * The lines heading this sheet that name nothing it means: the one under the title that is not its artist, and the title
     * and an artist with no label where the song is too far under them.
     */
    private fun GeneratedSheet.unreadLines(layout: Layout) = listOfNotNull(
        header.title.takeIf { it.isNotEmpty() && !isTitleClose(layout) },
        header.under,
        header.artist.takeIf { header.title.isNotEmpty() && header.under == null && !isTitleClose(layout) },
    )

    private fun GeneratedSheet.withoutNamesIn(kept: List<String>) =
        copy(header = header.copy(title = header.title.takeIf { it !in kept }.orEmpty(), under = null, artist = header.artist.takeIf { it !in kept }))

    /** The song [text] converts into, less the lines [kept] from its top, each a field of the song or a line of its text, never lost. */
    private fun read(seed: Int, text: String, isPage: Boolean, knownTitle: PageTitle? = null, kept: List<String> = emptyList()): GeneratedSheet {
        val converted = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), knownTitle = knownTitle, isPage = isPage)
        val chordPro = converted.singleOrNull() ?: throw AssertionError("Seed $seed, ${converted.size} songs\n$text")
        assertEquals(chordPro, ChordSheetConverter.convert(ChordSheet.ofPlainText(chordPro), knownTitle = knownTitle, isPage = isPage).single(), "Seed $seed, converted again\n$text")
        val names = kept.map { it.substringAfter(": ") }
        assertTrue(names.all { it in chordPro }, "Seed $seed, lost from the top\n$text\n->\n$chordPro")
        val song = ChordProParser.parse(kept.fold(chordPro.lines()) { lines, line -> lines - line }.joinToString("\n"))
        var comment: String? = null
        return GeneratedSheet(
            header = song.metadata.run { SheetHeader(title.orEmpty(), (artists - kept.toSet() - names.toSet()).takeIf { it.isNotEmpty() }?.joinToString(), key, capo, tempo?.toInt()) },
            parts = song.blocks.mapNotNull { block ->
                when (block) {
                    is ChordProBlock.Comment -> null.also { comment = block.text }
                    is ChordProBlock.Section -> SungPart(
                        label = block.label ?: comment.also { comment = null },
                        type = when (block.type) {
                            SectionType.Verse -> "verse"
                            SectionType.Chorus -> "chorus"
                            SectionType.Bridge -> "bridge"
                            else -> null
                        },
                        lines = block.lines.filterIsInstance<ChordProLine.Lyrics>().filter { it.text.isNotBlank() || it.chords.isNotEmpty() }.map(::sungLine),
                    )
                    else -> throw AssertionError("Seed $seed, read $block\n$text")
                }
            },
        )
    }

    private fun sungLine(line: ChordProLine.Lyrics): SungLine {
        val words = word.findAll(line.text).toList()
        return SungLine(
            words = words.map { it.value },
            chords = line.chords.map { chord ->
                val at = words.indexOfFirst { chord.position <= it.range.last }
                SungChord(if (at < 0) words.size else at, if (at < 0) 0 else chord.position - words[at].range.first, chord.name)
            },
        )
    }

    private companion object {
        val SEEDS = 0 until 400
        val word = Regex("\\S+")
        val CHORD = Regex("\\[[A-G]]")
    }
}
