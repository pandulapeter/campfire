/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PastedLyricsTest {

    private val newSong = "{title: Song}\n\n{start_of_verse}\n\n{end_of_verse}\n"

    private fun lyricsPasted(text: String, block: Int, before: Int?, pasted: String, notation: ChordNotation = ChordNotation.STANDARD) =
        withLyricsPasted(text, block, before, pasted, notation)

    @Test
    fun `three stanzas pasted into a new song’s verse become three verses`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "One\nTwo\n\nThree\nFour\n\n\nFive\n")!!
        assertEquals(PastedAs.LYRICS, pasted.readAs)
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nOne\nTwo\n{end_of_verse}\n\n{start_of_verse}\nThree\nFour\n{end_of_verse}\n\n" +
                "{start_of_verse}\nFive\n{end_of_verse}\n",
            pasted.text,
        )
    }

    @Test
    fun `the first stanza goes after the line pasted at and the rest after its part`() {
        val song = "{title: Song}\n\n{start_of_verse}\nA\nB\n{end_of_verse}\n\n{start_of_chorus}\nC\n{end_of_chorus}\n"
        val pasted = lyricsPasted(song, block = 0, before = 4, pasted = "x [y]\n\nz")!!
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\nA\nx y\nB\n{end_of_verse}\n\n{start_of_verse}\nz\n{end_of_verse}\n\n" +
                "{start_of_chorus}\nC\n{end_of_chorus}\n",
            pasted.text,
        )
    }

    @Test
    fun `a chord sheet pasted has its chords set into the words`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "G        C\nPaper boat on the river\nD\nDrifting\n")!!
        assertEquals(PastedAs.CHORD_SHEET, pasted.readAs)
        assertEquals("{title: Song}\n\n{start_of_verse}\n[G]Paper boa[C]t on the river\n[D]Drifting\n{end_of_verse}\n", pasted.text)
    }

    @Test
    fun `bracketed chords on lines of their own over the words are pasted as written`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "[G]     [C]\nPaper boat on the river\n[D]     [G]\nDrifting away\n")!!
        assertEquals(PastedAs.CHORDPRO, pasted.readAs)
        assertEquals("{title: Song}\n\n{start_of_verse}\n[G]     [C]\nPaper boat on the river\n[D]     [G]\nDrifting away\n{end_of_verse}\n", pasted.text)
    }

    @Test
    fun `a chord sheet with headings brings its sections and leaves no empty verse`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "[Verse 1]\nG       C\nPaper boat on the river\n\n[Chorus]\nC       G\nSing it loud and clear\n")!!
        assertEquals(PastedAs.CHORD_SHEET, pasted.readAs)
        assertEquals(
            "{title: Song}\n\n{start_of_verse: Verse 1}\n[G]Paper bo[C]at on the river\n{end_of_verse}\n\n" +
                "{start_of_chorus: Chorus}\n[C]Sing it [G]loud and clear\n{end_of_chorus}\n",
            pasted.text,
        )
    }

    @Test
    fun `lyrics whose parts are named bring their sections with no chord among them`() {
        listOf("Verse 1" to "Chorus", "Verse 1:" to "Chorus:", "VERSE 1" to "CHORUS", "[Verse 1]" to "[Chorus]").forEach { (verse, chorus) ->
            val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "$verse\nPaper boat on the river\n\n$chorus\nSing it loud and clear\nChorus of angels\n")!!.text
            val names = listOf(verse, chorus).map { it.trim('[', ']', ':') }
            assertEquals(
                "{title: Song}\n\n{start_of_verse: ${names[0]}}\nPaper boat on the river\n{end_of_verse}\n\n" +
                    "{start_of_chorus: ${names[1]}}\nSing it loud and clear\nChorus of angels\n{end_of_chorus}\n",
                pasted,
            )
        }
    }

    @Test
    fun `a stanza opening with words that only look like a heading is pasted as its words`() {
        listOf("Chorus of angels\nSinging low", "Bridge over water\nCarry me", "Verse by verse we go\nOn and on").forEach { words ->
            val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "$words\n\nPaper boat\n")!!
            assertEquals(PastedAs.LYRICS, pasted.readAs, words)
            assertEquals(words.lines() + "Paper boat", wordsOf(pasted.text))
        }
    }

    @Test
    fun `lyrics with a heading of a part only played hold no directive among their words`() {
        listOf("Solo", "Intro", "Instrumental", "Outro:", "[Interlude]", "Guitar solo", "Coda").forEach { heading ->
            listOf(
                "Paper boat\nGoing down\n\n$heading\n\nI walk alone",
                "$heading\n\nPaper boat\nGoing down\n\nI walk alone",
                "Verse 1\nPaper boat\nGoing down\n\n$heading\n\nI walk alone",
            ).forEach { words ->
                val text = lyricsPasted(newSong, block = 0, before = null, pasted = words)!!.text
                assertFalse("&#" in text, text)
                listOf("Paper boat", "Going down", "I walk alone").forEach { line -> assertTrue(line in text.lines(), text) }
                assertTrue(heading.trim('[', ']', ':') in text, text)
            }
        }
    }

    @Test
    fun `every word pasted is kept whatever heading stands among them`() {
        val sung = listOf("Paper boat", "Going down", "I walk alone", "On the water")
        HEADINGS.flatMap { listOf(it, "$it:", "[$it]", "$it 2") }.forEach { heading ->
            listOf(
                "Paper boat\nGoing down\n\n$heading\n\nI walk alone\nOn the water",
                "Paper boat\nGoing down\n\n$heading\nI walk alone\nOn the water",
                "$heading\nPaper boat\nGoing down\n\nI walk alone\nOn the water",
                "Paper boat\nGoing down\nI walk alone\nOn the water\n\n$heading",
            ).forEach { words ->
                val text = lyricsPasted(newSong, block = 0, before = null, pasted = words)!!.text
                assertEquals(sung, wordsOf(text).filter { it in sung }, "$words\n---\n$text")
                assertFalse("&#" in text, "$words\n---\n$text")
                // A chorus named with no words under it, standing apart, is sung again.
                assertTrue(heading.trim('[', ']', ':') in text || "\n\n$heading" in words && "\n{chorus" in text, "$words\n---\n$text")
            }
        }
        // The last line of a stanza is sung, whatever word it is, unless it is written as a heading.
        HEADINGS.filterNot { it.any(Char::isDigit) }.forEach { word ->
            listOf(
                "Verse 1\nPaper boat\nGoing down\n$word\n\nChorus 1\nI walk alone\nOn the water",
                "Paper boat\nGoing down\n$word\n\nI walk alone\nOn the water",
                "Verse 1\nPaper boat\nGoing down\n\nChorus 1\nI walk alone\nOn the water\n$word",
            ).forEach { words ->
                val text = lyricsPasted(newSong, block = 0, before = null, pasted = words)!!.text
                assertEquals(words.lines().filter { it in sung || it == word }, wordsOf(text).filter { it in sung || it == word }, "$words\n---\n$text")
            }
        }
    }

    @Test
    fun `each line pasted ends up in the part its heading names`() = repeat(1_000) { seed ->
        val random = Random(seed)
        val isWritten = random.nextBoolean()
        // Each part's heading, the section it opens (none for one only played), and its lines.
        val parts = (listOf("verse", "chorus") + List(random.nextInt(5)) { PART_HEADINGS.keys.random(random) }).shuffled(random).mapIndexed { index, environment ->
            val name = PART_HEADINGS.getValue(environment).random(random).let { if (random.nextInt(4) == 0) it.uppercase() else it }
            val heading = if (isWritten && random.nextBoolean()) listOf("$name:", "[$name]", "$name ${index + 1}").random(random) else name
            Triple(heading, environment, List(random.nextInt(1, 4)) { "${LINE_WORDS.random(random)} number${'a' + index}${'a' + it}" })
        }.let { parts ->
            // A stanza may end in a word that heads others, which one in brackets has read as a heading anywhere.
            if (parts.any { it.first.startsWith('[') }) parts else parts.map { (heading, environment, lines) ->
                Triple(heading, environment, if (random.nextInt(4) == 0) lines + PART_HEADINGS.values.flatten().filterNot { it.any(Char::isDigit) }.random(random) else lines)
            }
        }
        val pasted = parts.joinToString("\n\n") { (heading, _, lines) -> "$heading\n${lines.joinToString("\n")}" }
        val text = lyricsPasted(newSong, block = 0, before = null, pasted = pasted)!!.text
        // What is sung in a part only played stands apart under the part's name, in a verse with none where it is several lines.
        assertEquals(parts.map { (_, environment, lines) -> environment.ifEmpty { "verse" } to lines }, partsOf(text), "seed $seed: $pasted\n---\n$text")
    }

    @Test
    fun `a part only played ends the one before it and is left out of the chorus sung again`() {
        val pasted = "Chorus\nSing it loud\n\nInterlude\nOoh ooh ooh\n\nVerse 2\nPaper boat\n\nChorus\n"
        val text = lyricsPasted(newSong, block = 0, before = null, pasted = pasted)!!.text
        assertEquals(listOf("chorus" to listOf("Sing it loud"), "verse" to listOf("Ooh ooh ooh"), "verse" to listOf("Paper boat")), partsOf(text), text)
        assertTrue(text.trimEnd().endsWith("{chorus}"), text)
        val written = lyricsPasted(newSong, block = 0, before = null, pasted = "[Verse 1]\nPaper boat\n\n[Chorus]\nSing it loud\n\nOutro\nGoodbye")!!.text
        assertEquals(listOf("verse" to listOf("Paper boat"), "chorus" to listOf("Sing it loud"), "verse" to listOf("Goodbye")), partsOf(written), written)
        val headed = lyricsPasted(newSong, block = 0, before = null, pasted = "Hook\nSing it loud\n\nVerse\nPaper boat")!!.text
        assertEquals(listOf("chorus" to listOf("Sing it loud"), "verse" to listOf("Paper boat")), partsOf(headed), headed)
        val opened = lyricsPasted(newSong, block = 0, before = null, pasted = "Intro\n\nVerse\nPaper boat")!!.text
        assertEquals(listOf("verse" to listOf("Paper boat")), partsOf(opened), opened)
    }

    /** The sections of [text] holding words, each with its lyric lines; words in none, under a comment or not, are a verse of their own. */
    private fun partsOf(text: String): List<Pair<String, List<String>>> {
        val parts = mutableListOf<Pair<String, MutableList<String>>>()
        text.lines().drop(1).forEach { line ->
            when {
                line.startsWith("{start_of_") -> parts += line.substringAfter("{start_of_").takeWhile { it.isLetter() } to mutableListOf()
                line.startsWith("{end_of_") || line.startsWith("{comment: ") -> parts += "" to mutableListOf()
                line.isNotBlank() && !line.startsWith('{') -> parts.last().second += line
            }
        }
        return parts.filter { it.second.isNotEmpty() }.map { (environment, lines) -> environment.ifEmpty { "verse" } to lines }
    }

    @Test
    fun `a lone word opening a stanza is a lyric unless it is written as a heading`() {
        listOf("Solo\nVoy por la calle", "Coda\nMeine Liebe", "Refrain\nFrom calling me").forEach { words ->
            val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = words)!!
            assertEquals(PastedAs.LYRICS, pasted.readAs, words)
            assertEquals(words.lines(), wordsOf(pasted.text))
        }
        listOf("Refrain:", "[Refrain]", "Refrain 2").forEach { heading ->
            assertEquals(PastedAs.CHORD_SHEET, lyricsPasted(newSong, block = 0, before = null, pasted = "$heading\nSing it loud")!!.readAs, heading)
        }
    }

    @Test
    fun `chordpro lines pasted keep their chords and are cut by stanzas`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "[Am]There is a [C]house\n[D]In New Orleans\n\n[Am]They call the [C]Rising Sun\n")!!
        assertEquals(PastedAs.CHORDPRO, pasted.readAs)
        assertEquals(
            "{title: Song}\n\n{start_of_verse}\n[Am]There is a [C]house\n[D]In New Orleans\n{end_of_verse}\n\n" +
                "{start_of_verse}\n[Am]They call the [C]Rising Sun\n{end_of_verse}\n",
            pasted.text,
        )
    }

    @Test
    fun `chordpro pasted with sections and comments brings them as written`() {
        val pasted = lyricsPasted(
            newSong,
            block = 0,
            before = null,
            pasted = "{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}\n\n{comment: Slowly}\n[D]Last line\n",
        )!!
        assertEquals(PastedAs.CHORDPRO, pasted.readAs)
        assertTrue("{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}" in pasted.text, pasted.text)
        assertTrue("{comment: Slowly}" in pasted.text, pasted.text)
        assertTrue("[D]Last line" in pasted.text, pasted.text)
        assertFalse("{start_of_verse}\n\n{end_of_verse}" in pasted.text, pasted.text)
    }

    @Test
    fun `chordpro sections pasted into a part holding only a tab keep the tab`() {
        val riff = "{title: Riff}\n\n{start_of_verse}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n{end_of_verse}\n"
        val pasted = lyricsPasted(riff, block = 0, before = null, pasted = "{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}\n")!!
        assertTrue("{start_of_verse}\n{start_of_tab}\ne|--0--|\n{end_of_tab}\n{end_of_verse}" in pasted.text, pasted.text)
        assertTrue("{start_of_chorus}\n[G]Sing it [C]loud\n{end_of_chorus}" in pasted.text, pasted.text)
    }

    @Test
    fun `a paste too long to convert is pasted as the words it is`() {
        val pasted = lyricsPasted(newSong, block = 0, before = null, pasted = "G C\na b\n".repeat(100_000))!!
        assertEquals(PastedAs.LYRICS, pasted.readAs)
    }

    @Test
    fun `nothing but blank lines pastes nothing`() {
        assertEquals(null, lyricsPasted(newSong, block = 0, before = null, pasted = "\n \n"))
    }

    @Test
    fun `words pasted after a tab left open in a part with its own end line are all written`() {
        val open = "{start_of_verse}\nOne\n{start_of_tab}\ne|--1--|\n{end_of_verse}\n"
        val pasted = lyricsPasted(open, block = 0, before = 4, pasted = "Two\nThree\n\nFour")!!
        assertEquals("{start_of_verse}\nOne\n{start_of_tab}\ne|--1--|\n{end_of_tab}\nTwo\nThree\n{end_of_verse}\n\n{start_of_verse}\nFour\n{end_of_verse}\n", pasted.text)
    }

    @Test
    fun `comments and changes pasted with no words are kept as written where they are pasted`() {
        val song = { added: String -> "{title: Song}\n\n{start_of_verse}\nA\n${added}B\n{end_of_verse}\n\nC\n" }
        listOf("{comment: Softly}\n{comment: Twice}", "{tempo: 90}", "{time: 3/4}", "{key: G}", "{transpose: 2}", "{tempo: 90}\n{comment: Softly}").forEach { pasted ->
            assertEquals(song("$pasted\n"), lyricsPasted(song(""), block = 0, before = 4, pasted = pasted)!!.text)
        }
    }

    @Test
    fun `lines that only describe a song are words pasted alone or beside a change and left out beside a comment`() {
        val song = "{title: Song}\n\n{start_of_verse}\nA\n{end_of_verse}\n"
        fun added(pasted: String) = lyricsPasted(song, block = 0, before = 4, pasted = pasted)!!.text
        assertEquals(listOf("A", "{title: Other}", "{artist: One}"), wordsOf(added("{title: Other}\n{artist: One}")))
        assertEquals(song.replace("A\n", "A\n&#123;artist: One}\n{tempo: 90}\n"), added("{artist: One}\n{tempo: 90}"))
        assertEquals(song.replace("A\n", "A\n{comment: Softly}\n"), added("{artist: One}\n{comment: Softly}"))
    }

    @Test
    fun `a comment pasted into a new song’s empty verse takes its place and a tempo alone leaves it to type into`() {
        assertEquals("{title: Song}\n\n{comment: Softly}\n", lyricsPasted(newSong, block = 0, before = null, pasted = "{comment: Softly}")!!.text)
        assertEquals("{title: Song}\n\n{start_of_verse}\n{tempo: 90}\n{end_of_verse}\n", lyricsPasted(newSong, block = 0, before = null, pasted = "{tempo: 90}")!!.text)
    }

    @Test
    fun `words whose place is gone from the song go into a verse of their own`() {
        val song = "{start_of_verse}\nA\n{end_of_verse}\n"
        val written = "{start_of_verse}\nA\n{end_of_verse}\n\n{start_of_verse}\nx\ny\n{end_of_verse}\n"
        assertEquals("$written\n{start_of_verse}\nz\n{end_of_verse}\n", lyricsPasted(song, block = 3, before = 9, pasted = "x\ny\n\nz")!!.text)
        val typed = withWordsAdded(song, PendingLine(block = 0, before = 9), listOf("x", "y"), isChordPro = true)!!
        assertEquals(written, typed.text)
        assertEquals(listOf(5, 6), typed.lines)
        assertEquals(null, withWordsAdded(song, PendingLine(block = 0, before = 9), listOf(" "), isChordPro = true))
    }

    private fun wordsOf(text: String) = ChordProSongBlocks.blocksOf(text).flatMap { it.lines }.mapNotNull { it.lyrics?.text }

    @Test
    fun `the chords of lines pasted are read in the player’s notation as the Text pane reads them`() {
        listOf("[B]Paper [H7]boat\n[B]Drifting\n", "B     H7\nPaper boat\nB\nDrifting\n").forEach { pasted ->
            val read = lyricsPasted(newSong, block = 0, before = null, pasted = pasted, notation = ChordNotation.GERMAN)!!
            assertEquals("{title: Song}\n\n{start_of_verse}\n[Bb]Paper [B7]boat\n[Bb]Drifting\n{end_of_verse}\n", read.text)
        }
    }

    @Test
    fun `a page of stanzas pasted takes time in proportion to its length`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        assertTakesTimeInProportion(
            wholeSize = 64 * 16,
            inputOf = { size -> List(size) { "Line number $it of the page" }.joinToString("\n\n") },
            read = { pasted -> lyricsPasted(newSong, block = 0, before = null, pasted = pasted) },
        )
    }

    private companion object {

        /** Headings by the section they open, by none where the part is only played. */
        val PART_HEADINGS = mapOf(
            "verse" to listOf("Verse", "Strophe", "Couplet", "Second verse", "Vers"),
            "chorus" to listOf("Chorus", "Refrain", "Hook", "Coro", "Final chorus"),
            "bridge" to listOf("Bridge", "Middle 8", "Ponte"),
            "" to listOf("Intro", "Outro", "Interlude", "Solo", "Breakdown", "Finale", "Instrumental", "Guitar solo", "Break", "Riff"),
        )
        val LINE_WORDS = listOf("Paper boat", "Going down", "I walk alone", "On the water", "Sing it loud", "Ooh ooh ooh")

        /** Every heading the converter knows (`ChordSheetHeadingWords`). */
        val HEADINGS = """
            Verse, Verses, Vers, Versszak, Vsz, Stanza, Strophe, Strofa, Strofă, Strofe, Zwrotka, Zwr, Couplet,
            Estrofa, Estrofe, Verso, בית, Sloka, Sloha, Куплет, Κουπλέ, Κουπλε, Στροφή, Στροφη, بند, Antra, Ver,
            Заспів, приспіву, припева, Chorus, Refrain, Refrén, Ref, Refr, Reff, R, Ritornello, Rit, Refren, Refrein,
            Refrão, Refrao, Coro, Estribillo, Hook, פזמון, Приспів, Припев, Ρεφρέν, Ρεφρεν, Ρεφραίν, Ρεφραιν,
            ترجیع‌بند, ترجیع بند, کورس, کر, کُر, Curfá, Chorous, Chourus, Припів, Bridge, Puente, Ponte, Pont, Brug,
            Átkötés, Átvezetés, Átvezető, גשר, Bridž, Бридж, Брідж, Міст, Γέφυρα, Γεφυρα, پل, Middle 8, Middle Eight,
            מעבר, Post-Chorus, Post Chorus, Postchorus, Post-refrain, Pós-Refrão, Post-coro, Pre-Chorus, Pre Chorus,
            Prechorus, Pré-Refrão, Pre-Refrão, Pre-Coro, Precoro, Pre-Estribillo, Preestribillo, Pré-refrain,
            Pre-refrain, Pre-ritornello, Pre-refren, Pre-refrén, טרום־פזמון, Predrefrén, Předrefrén, Передприспів,
            Перед приспів, Предприпев, Προρεφρέν, Προρεφρεν, پیش‌ترجیع, پیش ترجیع, پیش‌کورس, Przed refrenem, Pre coro,
            Pre-Refrein, Intro, Intró, Introduction, Introducción, Introdução, Introduzione, Introduktion, Vorspiel,
            Előjáték, פתיחה, Вступ, Вступление, Інтро, Интро, Předehra, Predohra, Wstęp, Εισαγωγή, Εισαγωγη, مقدمه,
            اینترو, Outro, Nachspiel, Schluss, Utójáték, סיום, Кода, Аутро, Фінал, Финал, Dohra, Závěr, Záver,
            Zakończenie, Koniec, Final, Finale, Fin, Fade out, Φινάλε, Φιναλε, پایان‌بندی, پایان بندی, پایان, اوترو,
            Solo, Szóló, Assolo, סולו, Sólo, Solówka, Соло, Σόλο, Σολο, تک‌نوازی, تک نوازی, سولو, Interlude,
            Interludio, Interlúdio, Interludium, Interval, Inter, Intermezzo, Intermedio, Zwischenspiel, Tussenspel,
            Közjáték, Mezihra, Medzihra, Przejście, Програш, Проигрыш, Перехід, Ιντερλούδιο, Ιντερλουδιο, Γύρισμα,
            Γυρισμα, میان‌پرده, میان پرده, Instrumental, Instrumental break, Instrumentaal, Strumentale, Інструментал,
            Riff, Coda, Tag, Тег, Ending, Break, Breakdown, Stacco, Vamp, Turnaround, Parte, Part, Adlib, Ad lib,
            Λόγια, Λογια
        """.split(',').map { it.trim() }
    }
}
