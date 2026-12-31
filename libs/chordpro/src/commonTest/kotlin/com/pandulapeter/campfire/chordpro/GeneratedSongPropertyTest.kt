/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The module's promises held against generated songs: headers, sections and their recalls, chords of every shape and
 * words in brackets that are none, markup, comments, tabs, grids, `abc` tunes, pictures, attachments, and mid-song
 * changes, each line picked from a fixed vocabulary by a seeded random. A failure names its seed and the smallest text,
 * cut line by line, that still breaks the rule.
 *
 * Every rule but the round trip is also held to stray, unclosed, and repeated directives, which a text half typed is
 * full of. The round trip is held to well-formed songs only, as the corpus's are: [ChordProSerializer] writes the model
 * as a file would say it, and some of what the parser recovers from a broken file (a comment in a tab that never had a
 * line) no file says.
 */
internal class GeneratedSongPropertyTest {

    @Test
    fun `a generated song reads back the same after it is written`() = forEachGenerated(isWellFormed = true) { text ->
        val song = ChordProParser.parse(text)
        val written = ChordProSerializer.serialize(song)
        assertEquals(song, ChordProParser.parse(written), "Written as:\n$written")
    }

    @Test
    fun `prettifying a generated song keeps its blocks and changes nothing the second time`() = forEachGenerated { text ->
        val formatted = ChordProPrettifier.prettify(text)
        assertEquals(ChordProParser.parse(text).blocks, ChordProParser.parse(formatted).blocks, "Formatted as:\n$formatted")
        assertEquals(formatted, ChordProPrettifier.prettify(formatted))
    }

    @Test
    fun `transposing a generated text up and back down gives back every chord - perhaps respelled`() = forEachGenerated { text ->
        for (semitones in listOf(1, 2, 5, 6, 7, 11)) {
            val up = ChordProTransposer.transposeText(text, semitones)
            val back = ChordProTransposer.transposeText(up, -semitones)
            assertEquals(pitches(ChordProParser.parse(text)), pitches(ChordProParser.parse(back)), "By $semitones, back as:\n$back")
            assertEquals(
                lyrics(ChordProParser.parse(text).withChordRowSpacingFolded()),
                lyrics(ChordProParser.parse(back).withChordRowSpacingFolded()),
                "By $semitones, back as:\n$back",
            )
        }
    }

    @Test
    fun `transposing a generated text by an octave keeps every pitch`() = forEachGenerated { text ->
        for (semitones in listOf(12, -12)) {
            val moved = ChordProTransposer.transposeText(text, semitones)
            assertEquals(pitches(ChordProParser.parse(text)), pitches(ChordProParser.parse(moved)), "By $semitones, as:\n$moved")
        }
    }

    @Test
    fun `transposing a generated song moves every chord by the interval and back gives its pitches`() = forEachGenerated { text ->
        val song = ChordProParser.parse(text)
        // A model's own mid-song transpositions are applied by every move, so the moves are compared with the one as read.
        val unmoved = ChordProTransposer.transpose(song, 0)
        for (semitones in listOf(-7, -1, 1, 3, 6, 12)) {
            val moved = ChordProTransposer.transpose(song, semitones)
            val expected = pitches(unmoved).map { chord ->
                chord?.let { it.copy(root = (it.root + semitones).mod(12), bass = it.bass?.let { bass -> (bass + semitones).mod(12) }) }
            }
            assertEquals(expected, pitches(moved), "By $semitones")
            if (song.blocks.none { it is ChordProBlock.Transpose }) {
                assertEquals(pitches(song), pitches(ChordProTransposer.transpose(moved, -semitones)), "By $semitones and back")
            }
        }
    }

    @Test
    fun `a generated text converted to German or Latin and back reads as the same song`() = forEachGenerated { text ->
        for (notation in listOf(ChordNotation.GERMAN, ChordNotation.LATIN)) {
            val converted = ChordProNotation.convertText(text, ChordNotation.STANDARD, notation)
            assertEquals(pitches(ChordProParser.parse(text)), pitches(ChordProParser.parse(converted, notation)), "In $notation:\n$converted")
            val back = ChordProNotation.convertText(converted, notation, ChordNotation.STANDARD)
            assertEquals(
                ChordProParser.parse(text).withChordRowSpacingFolded(),
                ChordProParser.parse(back).withChordRowSpacingFolded(),
                "Back from $notation:\n$back",
            )
        }
    }

    @Test
    fun `a generated text reads the same to every player in German and once it is converted back`() = forEachGenerated { text ->
        val german = ChordProNotation.convertText(text, ChordNotation.STANDARD, ChordNotation.GERMAN)
        val back = ChordProNotation.convertText(german, ChordNotation.GERMAN, ChordNotation.STANDARD)
        // Only an `H` in what everyone may read says that a file is German; without one its `B` is read as it stands.
        val versions = listOfNotNull(back, german.takeIf { ChordProNotation.isGermanNotated(ChordProParser.parseAsWritten(it)) })
        for (player in PLAYERS) {
            val expected = pitches(ChordProParser.parse(ChordProConditionals.resolved(text, player)))
            versions.forEach { assertEquals(expected, pitches(ChordProParser.parse(ChordProConditionals.resolved(it, player))), "To $player:\n$it") }
        }
    }

    @Test
    fun `transposing a generated text moves the key and every chord of every player`() = forEachGenerated { text ->
        val moved = ChordProTransposer.transposeText(text, 3)
        for (player in PLAYERS) {
            val expected = pitches(ChordProParser.parse(ChordProConditionals.resolved(text, player))).map { chord ->
                chord?.let { it.copy(root = (it.root + 3).mod(12), bass = it.bass?.let { bass -> (bass + 3).mod(12) }) }
            }
            assertEquals(expected, pitches(ChordProParser.parse(ChordProConditionals.resolved(moved, player))), "To $player:\n$moved")
        }
    }

    @Test
    fun `lines written over several read and move and convert as they do on one`() = forEachGenerated { text ->
        val broken = Random(text.length).withLinesOverSeveral(text)
        assertEquals(ChordProParser.parse(text), ChordProParser.parse(broken), "Broken as:\n$broken")
        val changes = listOf<(String) -> String>(
            { ChordProTransposer.transposeText(it, 3) },
            { ChordProTransposer.transposeText(it, -4) },
            { ChordProNotation.convertText(it, ChordNotation.STANDARD, ChordNotation.GERMAN) },
            { ChordProNotation.convertText(it, ChordNotation.STANDARD, ChordNotation.LATIN) },
        )
        changes.forEachIndexed { index, change ->
            val changed = change(broken)
            val expected = change(text)
            assertEquals(ChordProLineScanner.scan(expected).map { it.raw }.toList(), ChordProLineScanner.read(changed).map { it.raw }.toList(), "Change $index of:\n$broken\nas:\n$changed")
            // A move may add a line of its own, to a tune.
            assertEquals(broken.lines().size - text.lines().size, changed.lines().size - expected.lines().size, "Change $index of:\n$broken\nas:\n$changed")
        }
    }

    @Test
    fun `a generated text told to be in the standard notation by its lines converts to itself in every notation it is typed in`() = forEachGenerated { text ->
        for (written in listOf(text) + listOf(ChordNotation.GERMAN, ChordNotation.LATIN).map { ChordProNotation.convertText(text, ChordNotation.STANDARD, it) }) {
            if (ChordProNotation.isWrittenInStandard(written, ChordProLineScanner.read(written).toList())) {
                assertEquals(written, ChordProNotation.convertText(written, ChordNotation.STANDARD, ChordNotation.STANDARD))
            }
        }
    }

    @Test
    fun `a generated song’s summary names the same library files as the reading the library keeps them by`() = forEachGenerated { text ->
        assertEquals(libraryFilesNamedBy(text), ChordProParser.summarize(text).librarySources)
    }

    private fun forEachGenerated(isWellFormed: Boolean = false, check: (String) -> Unit) =
        forEachGeneratedSong(SEEDS, ITERATIONS, generate = { nextSong(isWellFormed) }, check = check)

    private fun Random.nextSong(isWellFormed: Boolean): List<String> = buildList {
        repeat(nextInt(0, 6)) { add(nextHeaderLine()) }
        repeat(nextInt(1, 7)) { addAll(nextPart(isWellFormed)) }
    }

    private fun Random.nextHeaderLine() = when (nextInt(13)) {
        0 -> "{title: ${nextWords()}}"
        1 -> "{artist: ${nextWords()}}"
        2 -> "{key: ${nextKey()}}"
        3 -> "{tempo: ${nextInt(40, 220)}}"
        4 -> "{time: ${listOf("3/4", "4/4", "6/8", "2/2")[nextInt(4)]}}"
        5 -> "{capo: ${nextInt(0, 8)}}"
        6 -> "{tag: ${nextWords()}}"
        7 -> "# ${nextWords()}"
        8 -> "{transpose: ${nextInt(-5, 6)}}"
        9 -> "{define: ${nextChord()} base-fret 1 frets x 3 2 0 1 0}"
        10 -> "{subtitle: ${nextWords()}}"
        11 -> "{key${nextSelector()}: ${listOf("B", "Bb", nextKey())[nextInt(3)]}}"
        else -> "{meta: album ${nextWords()}}"
    }

    private fun Random.nextPart(isWellFormed: Boolean): List<String> = when (nextInt(19)) {
        0, 1 -> nextSection("verse")
        2 -> nextSection("chorus")
        3 -> nextSection("bridge")
        4 -> listOf("{chorus}")
        5 -> listOf("{${listOf("c", "ci", "comment", "comment_italic", "highlight")[nextInt(5)]}: ${nextLyrics()}}")
        6 -> listOf("{start_of_tab}", "e|--${nextInt(0, 12)}--3--|", "B|--1-----|", "{end_of_tab}")
        7 -> listOf("{start_of_grid}", "| ${nextChord()} . | ${nextChord()} . |", "{end_of_grid}")
        // Closed by their own end: another environment's end closes one too, which is how the parser recovers a block
        // whose end was forgotten, and what it leaves is no song a writer of the model would write.
        8 -> when (nextInt(3)) {
            0 -> listOf("{start_of_abc}", "X:1", "K:${nextKey()}", "\"${nextChord()}\"cde|f2", "{end_of_abc}")
            1 -> listOf("{start_of_textblock}", nextWords(), "{end_of_textblock}")
            else -> listOf("{start_of_ly}", "{ c d e }", "{end_of_ly}")
        }
        9 -> listOf(listOf("{key: ${nextKey()}}", "{tempo: ${nextInt(40, 220)}}", "{time: 3/4}", "{transpose: ${nextInt(-3, 4)}}", "{np}")[nextInt(5)])
        10 -> listOf("")
        11 -> if (isWellFormed) listOf("") else listOf(if (nextInt(3) == 0) HARD_LINES.random(this) else ODD_LINES[nextInt(ODD_LINES.size)])
        12 -> nextLibraryFileLines()
        13 -> when (nextInt(3)) {
            0 -> listOf("{comment${nextSelector()}: ${nextLyrics()}}")
            1 -> listOf("{start_of_grid${nextSelector()}}", "| ${nextChord()} . | ${nextChord()} . |", "{end_of_grid}")
            else -> listOf("{start_of_verse${nextSelector()}}", nextLyrics(), "{end_of_verse}")
        }
        // Chords alone, each placed over the words under it.
        14 -> listOf(List(nextInt(2, 6)) { "[${nextChord()}]" + " ".repeat(nextInt(1, 7)) }.joinToString("").trimEnd(), nextWords())
        else -> List(nextInt(1, 4)) { nextLyrics() }
    }

    /**
     * A picture or an attachment, as a song names one: drawn, defined as an asset or drawn by its id, for another
     * instrument, commented out, or inside an environment handed to another program, where it is still the song's file.
     */
    private fun Random.nextLibraryFileLines(): List<String> {
        val picture = PICTURES[nextInt(PICTURES.size)]
        val attachment = ATTACHMENTS[nextInt(ATTACHMENTS.size)]
        val line = listOf(
            "{image: $picture}",
            "{image: src=$picture width=50% title=\"${nextWords()}\"}",
            "{image: id=logo src=$picture}",
            "{image: id=logo scale=0.5}",
            "{image-piano: $picture}",
            "{meta: attachment $attachment}",
            "{meta: attachment $attachment ${nextWords()}}",
        )[nextInt(7)]
        return when (nextInt(4)) {
            0 -> listOf("# $line")
            1 -> listOf("{start_of_abc}", "X:1", line, "K:C", "cde|", "{end_of_abc}")
            2 -> listOf("{start_of_textblock}", line, "{end_of_textblock}")
            else -> listOf(line)
        }
    }

    private fun Random.nextSection(name: String): List<String> {
        val label = if (nextBoolean()) ": ${nextWords()}" else ""
        return listOf("{start_of_$name$label}") + List(nextInt(0, 4)) { if (nextInt(5) == 0) "" else nextLyrics() } + "{end_of_$name}"
    }

    private fun Random.nextLyrics(): String = buildString {
        repeat(nextInt(0, 6)) {
            when (nextInt(9)) {
                0, 1, 2 -> append("[${nextChord()}]")
                3 -> append("[${NOT_CHORDS[nextInt(NOT_CHORDS.size)]}]")
                4 -> {
                    val tag = "biu"[nextInt(3)]
                    append("<$tag>${nextWords()}</$tag>")
                }
                else -> append(nextWords())
            }
            if (nextBoolean()) append(' ')
        }
    }

    private fun Random.nextSelector() = "-" + listOf("guitar", "ukulele")[nextInt(2)] + if (nextInt(3) == 0) "!" else ""

    private fun Random.nextWords() = List(nextInt(1, 4)) { WORDS[nextInt(WORDS.size)] }.joinToString(" ")

    private fun Random.nextKey() = NOTES[nextInt(NOTES.size)] + if (nextBoolean()) "m" else ""

    private fun Random.nextChord(): String {
        val chord = NOTES[nextInt(NOTES.size)] + QUALITIES[nextInt(QUALITIES.size)] + if (nextInt(5) == 0) "/" + NOTES[nextInt(NOTES.size)] else ""
        return if (nextInt(10) == 0) "($chord)" else chord
    }

    /**
     * [this] with the spaces of every tab line but a staff line folded, and those of every line of bracketed chords alone
     * (its chords kept in order, at no column): a row of chord names in a tab, and a placed row of bracketed chords, keeps
     * each name in its column, which a longer name can only do by taking a space next to it, and the way back cannot tell
     * whether it took one (`Eb G` and `Eb  G` are both `Mib Sol`), so a cramped row's spacing does not come back.
     */
    private fun ChordProSong.withChordRowSpacingFolded(): ChordProSong = copy(blocks = blocks.map { it.withChordRowSpacingFolded() })

    private fun ChordProBlock.withChordRowSpacingFolded(): ChordProBlock = when (this) {
        is ChordProBlock.Section -> copy(
            lines = lines.map { line ->
                when {
                    line is ChordProLine.Lyrics && line.text.isBlank() -> line.copy(text = "", chords = line.chords.map { it.copy(position = 0) })
                    line !is ChordProLine.Tab || ChordProTokens.isStaffLine(line.text) -> line
                    else -> line.copy(text = line.text.split(' ').filter { it.isNotEmpty() }.joinToString(" "))
                }
            },
        )
        is ChordProBlock.ChorusRecall -> copy(blocks = blocks.map { it.withChordRowSpacingFolded() })
        else -> this
    }

    private fun lines(song: ChordProSong) = song.blocks.flatMap { block ->
        when (block) {
            is ChordProBlock.Section -> block.lines
            is ChordProBlock.ChorusRecall -> block.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
            else -> emptyList()
        }
    }

    private fun lyrics(song: ChordProSong) = lines(song).filterIsInstance<ChordProLine.Lyrics>().map { line -> line.text to line.chords.map { it.position } }

    /** The key and every chord of [song] played, as pitches, null for a name that is no chord. */
    private fun pitches(song: ChordProSong) = listOf(song.metadata.key?.let { ChordProChords.parse(it) }) +
        lines(song).filterIsInstance<ChordProLine.Lyrics>().flatMap { line ->
            line.chords.filterNot { it.isAnnotation || it.isMark }.map { chord -> ChordProChords.parse(chord.name) }
        }

    private companion object {
        val PLAYERS = listOf(emptyList(), listOf("guitar"), listOf("ukulele"))
        val SEEDS = 1..4
        const val ITERATIONS = 100
        val NOTES = listOf("C", "C#", "Db", "D", "D#", "Eb", "E", "F", "F#", "Gb", "G", "G#", "Ab", "A", "A#", "Bb", "B")
        val QUALITIES = listOf("", "", "m", "7", "maj7", "m7", "sus4", "sus2", "dim", "aug", "add9", "6", "9", "m7b5", "7#9", "13")
        val NOT_CHORDS = listOf("Intro", "Chorus 2x", "*x2", "N.C.", "Break", "Ebony", "|", "Am Bm")
        val ODD_LINES = listOf(
            "{start_of_verse}", "{end_of_chorus}", "{chorus: Again}", "{comment_box: [G]boxed}", "{column_break}",
            "{chordcolour: #ff0000}", "{chordcolour}", "{textcolour: blue}", "{end_of_textblock}", "{end_of_ly}", "{soc}", "{eoc}", "{sot: Riff [G]}", "{eot}", "[am]la [e7]lo [Bbm]li",
            "[*x2] [|] [G] . . . | [C]", "{key:}", "{tempo:}", "{x_custom: value}", "{new_page}",
            "{chord: Am}", "{chord: [G7] base-fret 1 frets 3 2 0 0 0 1}", "{define: [Bm] frets x 2 4 4 3 2}",
        )
        val PICTURES = listOf("0a1b2c.png", "photo.jpg", "\"two words.webp\"", "art/cover.gif")
        val ATTACHMENTS = listOf("3d4e5f.pdf", "take.mp3", "score.musicxml")
        val WORDS = listOf("la", "love", "Bad", "Eb", "and", "the", "fire", "árvíz", "שלום", "кино", "x2", "A", "!", "dog's", "<intro>", "a{b}", "x]y", "\u00A0", "am", "|", "%") +
            HardName.entries.map { it.text }.filter { name -> name.isNotBlank() && name == name.trim() && name.none { it in "[]{}\\" } }

        /** Any text at all, a line of its own or many. */
        val HARD_LINES = HardName.entries.map { it.text } + HardText.entries.map { it.text }
    }
}
