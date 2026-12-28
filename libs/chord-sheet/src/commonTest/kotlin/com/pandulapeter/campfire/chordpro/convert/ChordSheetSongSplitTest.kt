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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordSheetSongSplitTest {

    private fun line(text: String, size: Double, baseline: Double, bold: Boolean = false) = ChordSheet.Line(
        spans = text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), 20.0 + index * size * 0.6, 20.0 + (index + 1) * size * 0.6, size, isBold = bold) },
        baseline = baseline,
    )

    private fun smallPrint(from: Double) = (0 until 40).map { line("Some small print about the cookies this page keeps, line $it", size = 6.0, baseline = from + it * 8.0) }

    @Test
    fun `a song printed beside a box of small print is not cut at every lyric under its chord row`() {
        // The page's only text in the song's size besides it is a line atop each page, which the small print makes stand out.
        val song = listOf("Am" to "Walking down the road", "G" to "Under the stars", "C" to "Singing all along", "F" to "Until the night is gone")
            .flatMapIndexed { index, (chord, lyric) ->
                listOf(line(chord, size = 9.0, baseline = 400.0 + index * 24.0, bold = true), line(lyric, size = 9.0, baseline = 412.0 + index * 24.0))
            }
        val pages = listOf(
            ChordSheet.Page(listOf(line("Back to the lyrics", size = 9.0, baseline = 20.0)) + smallPrint(from = 40.0) + song),
            ChordSheet.Page(listOf(line("More songs like it", size = 9.0, baseline = 20.0)) + smallPrint(from = 40.0)),
        )
        val songs = ChordSheetConverter.convert(ChordSheet(pages), guessesTitle = false)
        assertTrue(songs.any { "[Am]Walking down the road\n[G]Under the stars\n[C]Singing" in it }, songs.joinToString("\n---\n"))
    }

    /** A song's lines, [verses] chord rows over a lyric each, in the body's size. */
    private fun song(name: String, verses: Int = 4) = (1..verses).flatMap { listOf(line("G    D", 10.0, 0.0), line("Words of $name sung in line $it", 10.0, 0.0)) }

    private fun songs(pages: List<List<ChordSheet.Line>>) = ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) }))

    private fun titles(pages: List<List<ChordSheet.Line>>) = songs(pages).map { Regex("\\{title: (.*?)\\}").find(it)?.groupValues?.get(1) }

    private val names = listOf("Alder", "Birch", "Cedar", "Dogwood", "Elm", "Fir", "Ginkgo", "Hazel", "Ivy", "Juniper", "Larch", "Maple")

    @Test
    fun `titles a little larger than the text open their songs anywhere in a book`() {
        val pages = names.chunked(2).map { (first, second) -> song("before").take(2) + line(first, 11.5, 0.0, bold = true) + song(first) + line(second, 11.5, 0.0, bold = true) + song(second) }
        assertEquals(names, titles(pages).drop(1))
    }

    @Test
    fun `bold titles of the text’s size open their songs anywhere in a book`() {
        val pages = names.chunked(2).map { (first, second) -> listOf(line(first, 10.0, 0.0, bold = true)) + song(first) + line("", 10.0, 0.0) + line(second, 10.0, 0.0, bold = true) + song(second) }
        assertEquals(names, titles(pages))
    }

    @Test
    fun `a song whose sections have bold labels in no known language is one song`() {
        val labels = listOf("Ensisäe", "Kertosäe", "Toinen säe", "Silta", "Kolmas säe", "Loppusoitto")
        val pages = labels.chunked(3).map { part -> part.flatMap { listOf(line(it, 11.5, 0.0, bold = true)) + song(it) } }.toMutableList()
        pages[0] = listOf(line("Rowan", 16.0, 0.0, bold = true)) + pages[0]
        assertEquals(1, titles(pages).size)
    }

    @Test
    fun `a page of words over many sheets with headings of its own is one song`() {
        val prose = List(9) { line("What a reader of the page has to say about it, $it", 10.0, 0.0) }
        val pages = listOf(listOf(line("Rowan", 16.0, 0.0, bold = true)) + prose) +
            listOf("The meaning", "Rate it", "The band", "More of them", "Your comments", "The author").map { prose + line(it, 11.5, 0.0, bold = true) + prose }
        assertEquals(1, ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) })).size)
    }

    @Test
    fun `a long document that breaks into no pages is cut by its titles too`() {
        val songs = names + names.map { "$it tree" }
        assertEquals(songs, titles(listOf(songs.flatMap { listOf(line(it, 11.5, 0.0, bold = true)) + song(it, verses = 6) })))
    }

    @Test
    fun `titles with a key and a capo behind them open their songs`() {
        val titled = names.map { "$it [A Capo2]" }
        val pages = titled.chunked(2).map { (first, second) -> listOf(line(first, 14.0, 0.0, bold = true)) + song("one") + line(second, 14.0, 0.0, bold = true) + song("the other") }
        assertEquals(titled, titles(pages))
    }

    @Test
    fun `titles with a strumming style and a capo and an artist behind them open their songs`() {
        val titled = names.map { "$it folk strum capo 3 Dana Levi" }
        assertEquals(titled, titles(titled.map { listOf(line(it, 14.0, 0.0, bold = true)) + song("one") }))
    }

    @Test
    fun `a line in a title’s type that says its capo behind other words is the title of the only song`() {
        assertEquals(listOf<String?>("Lantern Hill capo 3"), titles(listOf(listOf(line("Lantern Hill capo 3", 14.0, 0.0, bold = true)) + song("one"))))
        assertTrue("{capo: 3}" in songs(listOf(listOf(line("Lantern Hill", 14.0, 0.0, bold = true), line("Standard tuning, capo 3", 10.0, 0.0)) + song("one"))).single())
    }

    @Test
    fun `the credit in bold under every title opens no song`() {
        val pages = names.mapIndexed { index, name ->
            (if (index == 0) listOf(line("Songs to sing", 10.0, 0.0, bold = true)) else emptyList()) + line(name, 14.0, 0.0, bold = true) + line("Writer of $name", 10.0, 0.0, bold = true) + song(name)
        }
        assertEquals(names, titles(pages))
    }

    @Test
    fun `the line a song goes on under past its page’s end is left out`() {
        val pages = names.map { listOf(line(it, 10.0, 0.0, bold = true)) + song(it) }
        val songs = ChordSheetConverter.convert(ChordSheet((pages + listOf(listOf(line("(continued)", 10.0, 0.0)) + song("Maple"))).map { ChordSheet.Page(it) }))

        assertEquals(names.size, songs.size)
        assertTrue("(continued)" !in songs.last() && Regex("sung in line 4").findAll(songs.last()).count() == 2, songs.last())
    }

    @Test
    fun `the chords and the address under a title are nobody’s name`() {
        val under = listOf("P.: C F G C", "https://songs.example/watch", "Rhythm: \u25ae\u25af \u25ae |")
        val pages = names.mapIndexed { index, name -> listOf(line(name, 14.0, 0.0, bold = true), line(under[index % 3], 9.0, 0.0), line("", 10.0, 0.0)) + song(name) }
        val songs = ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) }))

        assertEquals(names.size, songs.size)
        assertTrue(songs.none { "{artist" in it || "{subtitle" in it }, songs.take(2).joinToString("\n---\n"))
    }

    /** A book of [names], their titles larger than the text, after an index naming them and [others]. */
    private fun indexedBook(others: List<String>, song: (String) -> List<ChordSheet.Line>) =
        listOf((names + others).sorted().mapIndexed { index, entry -> line("$entry ........ ${index + 2}", 10.0, 0.0) }) +
            names.map { listOf(line(it, 14.0, 0.0, bold = true)) + song(it) }

    @Test
    fun `an index of first lines opens no song in the middle of another`() {
        val inside = names.map { "The $it stands alone" }
        val pages = indexedBook(inside) { name -> song(name) + line("", 10.0, 0.0) + line("The $name stands alone", 10.0, 0.0) + song(name) }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `a song printing its refrain again over the page is no index`() {
        fun refrain(name: String) = (1..4).map { line("Sing the $name $it times again", 10.0, 0.0) }
        val pages = names.flatMap { name ->
            listOf(
                listOf(line(name, 14.0, 0.0, bold = true)) + song(name, verses = 2) + refrain(name),
                refrain(name) + (if (name == "Fir") listOf("Alder", "Cedar").map { line("Sing the $it 2 times again", 10.0, 0.0) } else emptyList()) + song("more of $name"),
            )
        }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `numbered verses printed again on the pages after them are no index`() {
        // Each page sings again the numbered verses of two songs beside its own, so its lines are found on three pages.
        fun verses(name: String) = (1..4).map { line("$it. Sing of $name $it times again", 10.0, 0.0) }
        val trees = names.map { "The $it" }
        val pages = trees.mapIndexed { index, name ->
            listOf(line(name, 14.0, 0.0, bold = true)) + (0..2).flatMap { verses(trees[(index + it * 4) % 12]) + line("", 10.0, 0.0) }
        }

        assertEquals(trees, titles(pages))
    }

    @Test
    fun `a song the index names opens in a type of its own or with its number`() {
        val pages = indexedBook(listOf("Willow", "Yew")) { name -> song(name) + if (name == "Fir") listOf(line("Willow", 10.0, 0.0, bold = true)) + song("Willow") + line("7. Yew", 10.0, 0.0) + song("Yew") else emptyList() }

        assertEquals(names.flatMap { if (it == "Fir") listOf(it, "Willow", "Yew") else listOf(it) }, titles(pages))
    }

    @Test
    fun `a label ending in a colon opens no song though the index names it`() {
        val pages = indexedBook(listOf("Willow")) { name -> song(name) + if (name == "Fir") listOf(line("Willow:", 12.0, 0.0, bold = true)) + song("Willow") else emptyList() }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `a song the index names opens atop its page in a size of its own over a credit as bold`() {
        val pages = (indexedBook(listOf("Willow")) { song(it) }).toMutableList()
        pages.add(6, listOf(line("Willow", 9.0, 0.0, bold = true), line("The Invented Band", 9.0, 0.0, bold = true)) + song("Willow"))

        assertEquals(names.toMutableList().apply { add(5, "Willow") }, titles(pages))
    }

    @Test
    fun `a song the index names opens under the label of a box printed beside its title over a credit as bold`() {
        val songs = names + "Willow"
        // The bold chorus of each song keeps the titles' type from opening one anywhere but atop a page.
        val pages = songs.map { name ->
            val title = listOf(line(name, 10.0, 0.0, bold = true), line("The Invented Band", 10.0, 0.0, bold = true)) + song(name) + (1..4).map { line("Bold words of $name in line $it", 10.0, 0.0, bold = true) }
            if (name == "Willow") listOf(line("Picking pattern:", 8.0, 0.0, bold = true)) + title else title
        }

        assertEquals(songs, titles(listOf(songs.mapIndexed { index, name -> line("$name ........ ${index + 2}", 10.0, 0.0) }) + pages).map { it?.trim() })
    }

    @Test
    fun `the name in small type under a shorter title is its artist`() {
        val pages = names.map { listOf(line(it, 18.0, 0.0, bold = true), line("The Invented Band", 12.0, 0.0)) + song(it) }
        val songs = ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) }))

        assertTrue(songs.all { "{artist: The Invented Band}" in it }, songs.first())
    }

    @Test
    fun `a title wrapped after a number in larger type is read whole`() {
        val pages = names.mapIndexed { index, name ->
            val number = line("1A${index + 1}", 18.0, 0.0)
            listOf(number.copy(spans = number.spans + line(" The road of", 15.0, 0.0).shifted(40.0)), line("the $name", 15.0, 0.0)) + song(name)
        }

        assertEquals(names.mapIndexed { index, name -> "1A${index + 1} The road of the $name" }, titles(pages))
    }

    @Test
    fun `a title wrapped behind a number and a stroke of another weight is read whole`() {
        val pages = names.mapIndexed { index, name ->
            val number = line("${index + 1} |", 13.0, 0.0)
            listOf(number.copy(spans = number.spans + line(" $name (sung on the", 13.0, 0.0, bold = true).shifted(40.0)), line("road home)", 13.0, 0.0, bold = true)) + song(name)
        }

        assertEquals(names.map { "$it (sung on the road home)" }, titles(pages).map { it?.substringAfter("| ") })
    }

    @Test
    fun `the first line of a book’s song centred as a whole is sung`() {
        fun centred(text: String, size: Double, bold: Boolean = false) = line(text, size, 0.0, bold).let { it.copy(spans = it.shifted(280.0 - text.length * size * 0.3)) }
        val songs = List(48) { "${names[it % 12]} ${names[it / 12]}" }
        val pages = songs.map { name ->
            listOf(centred(name, 16.0, bold = true), centred("Morning on the river $name", 10.0), centred("Lanterns on the water", 10.0), centred("And all of us are singing the song of the river again", 10.0), centred("Until the night", 10.0), centred("Is gone", 10.0))
        }
        val converted = ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) }))

        assertEquals(songs.map { "{title: $it}\n\nMorning on the river $it\nLanterns on the water" }, converted.map { it.lines().take(4).joinToString("\n") })
    }

    @Test
    fun `two songs of one title are two where a song stands between them on the page`() {
        val pages = names.map { listOf(line(it, 14.0, 0.0, bold = true)) + song(it) + if (it == "Fir") listOf(line(it, 14.0, 0.0, bold = true)) + song("another") else emptyList() }

        assertEquals(names.flatMap { if (it == "Fir") listOf(it, it) else listOf(it) }, titles(pages))
    }

    @Test
    fun `a refrain in bold singing its song’s title opens no other`() {
        val pages = names.map { listOf(line(it, 10.0, 0.0, bold = true)) + song(it) + if (it == "Fir") listOf(line(it, 10.0, 0.0, bold = true)) + song("more of $it") else emptyList() }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `a bold section’s name before its chords opens no song`() {
        val pages = names.map { listOf(line(it, 10.0, 0.0, bold = true)) + song(it) + line("Interlude: G D", 10.0, 0.0, bold = true) + song(it) }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `a chapter’s name before a title is no song`() {
        val pages = names.mapIndexed { index, name ->
            (if (index % 2 == 0) listOf(line("Chapter ${"ABCDEF"[index / 2]}", 20.0, 0.0, bold = true)) else emptyList()) + line(name, 13.0, 0.0, bold = true) + song(name)
        }
        assertEquals(names, titles(pages))
    }

    @Test
    fun `a book in one type counting its songs is split by its numbers and their titles lose them`() {
        val songs = (1..24).map { "$it. ${names[it % 12]} ${names[it / 2 % 12]}" }
        val pages = songs.chunked(3).map { part -> part.flatMap { listOf(line(it, 10.0, 0.0)) + song(it.substringAfter(' ')) + line("", 10.0, 0.0) } }
        assertEquals(songs.map { it.substringAfter(' ') }, titles(pages))
    }

    @Test
    fun `a book’s numbers are its songs’ where their verses are numbered too`() {
        fun verse(number: Int) = listOf(line("$number. A verse of the song", 10.0, 0.0)) + List(3) { line("And line $it of the verse", 10.0, 0.0) } + line("", 10.0, 0.0)
        val songs = (1..24).map { "$it. ${names[it % 12]} ${names[it / 2 % 12]}" }
        val withChords = songs.map { listOf(line(it, 10.0, 0.0), line("G    D", 10.0, 0.0)) + verse(1) + verse(2) + verse(3) }
        val withoutChords = songs.map { listOf(line(it, 10.0, 0.0), line("G    D", 10.0, 0.0), line("Words over the first verse", 10.0, 0.0)) + verse(1) + verse(2) + verse(3) }

        listOf(withChords, withoutChords).forEach { book ->
            assertEquals(songs.map { it.substringAfter(' ') }, titles(book.chunked(3).map { it.flatten() }))
        }
    }

    @Test
    fun `a book’s numbers name the songs its titles’ type misses`() {
        val songs = (1..24).map { "$it. ${names[it % 12]} ${names[it / 2 % 12]}" }
        val pages = songs.mapIndexed { index, it -> listOf(if (index % 6 == 5) line(it, 10.0, 0.0) else line(it, 14.0, 0.0, bold = true)) + song(it.substringAfter(' ')) }

        assertEquals(songs.map { it.substringAfter(' ') }, titles(pages.chunked(2).map { it.flatten() }))
    }

    @Test
    fun `a note in the titles’ type between two songs the book counts opens none`() {
        val songs = (1..24).map { "$it. ${names[it % 12]} ${names[it / 2 % 12]}" }
        val pages = songs.map { listOf(line(it, 10.0, 0.0, bold = true)) + song(it.substringAfter(' ')) + if (it.startsWith("9.")) listOf(line("Then the ${it.takeLast(3)} once more", 10.0, 0.0, bold = true)) + song("another") else emptyList() }

        assertEquals(songs.map { it.substringAfter(' ') }, titles(pages.chunked(2).map { it.flatten() }))
    }

    @Test
    fun `a page’s header counting the pages names no songs`() {
        val songs = List(24) { "${names[it % 12]} ${names[it / 2 % 12]}" }
        val pages = songs.mapIndexed { page, name -> listOf(line("${page + 1} The river songbook", 10.0, 0.0), line(name, 14.0, 0.0, bold = true)) + song(name) }

        assertEquals(songs, titles(pages))
    }

    @Test
    fun `a song put in between two the book counts opens too`() {
        val songs = (1..24).flatMap { number -> listOf("$number ${names[number % 12]} ${names[number / 2 % 12]}") + if (number == 9) listOf("9a Willow lights") else emptyList() }

        assertTrue(titles(songs.map { listOf(line(it, 14.0, 0.0, bold = true)) + song(it) }.chunked(2).map { it.flatten() }).let { it.size == 25 && it.any { title -> title != null && "Willow lights" in title } })
    }

    @Test
    fun `a line sung behind a section’s name in the titles’ weight opens no song`() {
        val pages = names.map { listOf(line(it, 10.0, 0.0, bold = true)) + song(it) + behind(line("Ref.", 10.0, 0.0, bold = true), line("Sing the river song with me", 10.0, 0.0)) + song("more of $it") }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `a refrain in the titles’ weight under its section’s name opens no song`() {
        val pages = names.map { listOf(line(it, 10.0, 0.0, bold = true)) + song(it) + line("Chorus", 10.0, 0.0, bold = true) + line("Sing the $it song again", 10.0, 0.0, bold = true) + song("more of $it") }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `a title with its credit behind it in another weight opens its song`() {
        val pages = names.mapIndexed { index, name -> listOf(if (index % 3 == 1) behind(line(name, 14.0, 0.0, bold = true), line("A Songwriter", 10.0, 0.0)) else line(name, 14.0, 0.0, bold = true)) + song(name) }

        assertEquals(names, titles(pages.chunked(2).map { it.flatten() }).map { it?.removeSuffix(" A Songwriter") })
    }

    @Test
    fun `what stands behind a book’s title in another weight is its artist or its subtitle`() {
        fun converted(rest: String) = names.map { listOf(behind(line(it, 14.0, 0.0, bold = true), line(rest, 14.0, 0.0))) + song(it) }
            .let { pages -> ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) })) }.map { it.lines().take(2) }

        assertEquals(names.map { listOf("{title: $it}", "{artist: The Invented Band}") }, converted("\u2013 The Invented Band"))
        assertEquals(names.map { listOf("{title: $it}", "{subtitle: (to the tune of the river song)}") }, converted("(to the tune of the river song)"))
    }

    @Test
    fun `a title keeps a letter whose font does not say it is bold`() {
        val pages = names.map { name -> listOf(line("$name lights", 14.0, 0.0, bold = true).let { title -> title.copy(spans = title.spans.mapIndexed { index, span -> if (index >= name.length + 5) span.copy(isBold = false) else span }) }) + song(name) }

        assertEquals(names.map { "$it lights" }, titles(pages))
    }

    @Test
    fun `a letter of the thumb index beside a title is no chord over it`() {
        val pages = names.map { name -> listOfNotNull(line("G", 14.0, 0.0, bold = true).let { it.copy(spans = it.shifted(500.0)) }.takeIf { name != "Alder" }, line(name, 14.0, 0.0, bold = true)) + song(name) }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `a numbered title under its chapter’s name in the same type opens its song`() {
        val songs = (1..24).map { "$it. ${names[it % 12]} ${names[it / 2 % 12]}" }
        val pages = songs.map { title -> listOf(line(title, 14.0, 0.0, bold = true)) + song(title) }.toMutableList()
        pages[7] = listOf(line("Songs of the sea", 14.0, 0.0, bold = true)) + pages[7]

        assertTrue("${names[8]} ${names[4]}" in titles(pages.chunked(2).map { it.flatten() }))
    }

    @Test
    fun `a number in the margin beside the first line of each song of a book opens it where no title does`() {
        val songs = (1..24).map { "${names[it % 12]} ${names[it / 2 % 12]}" }
        // Every third song has its title printed beside its number, which is set as the first lines of the others are, and every fifth its number in the line itself.
        val pages = songs.mapIndexed { index, name ->
            val lines = listOf(line(name, 10.0, 0.0)).filter { index % 3 == 0 } + song(name)
            val number = "${index + 1}"
            if (index % 5 == 4) listOf(line("$number  ${lines.first().spans.joinToString("") { it.text }}", 10.0, 40.0)) + lines.drop(1).shiftedFrom(52.0) else listOf(line(number, 10.0, 40.0)) + lines.shiftedFrom(40.0)
        }.chunked(3).map { it.flatten() }
        val text = songs(pages)

        assertEquals(24, text.size)
        assertEquals(songs.map { "Words of $it sung in line 1" }, text.map { song -> song.lines().first { "[G]" in it }.replace(Regex("\\[[GD]]"), "") })
        assertEquals(emptyList(), text.flatMap { it.lines() }.filter { it.trim().toIntOrNull() != null })
    }

    @Test
    fun `a long text whose stanzas are numbered is one song`() {
        val pages = (1..24).chunked(4).map { part -> part.flatMap { listOf(line("$it. The first line of a stanza", 10.0, 0.0), line("And its second line", 10.0, 0.0), line("And its third", 10.0, 0.0), line("", 10.0, 0.0)) } }
        assertEquals(1, titles(pages).size)
    }

    @Test
    fun `every line in a type of its own is counted in proportion to the lines`() = assertTakesTimeInProportion(
        wholeSize = 64_000,
        inputOf = { size -> List(8) { page -> List(size / 8) { splitLine("${it % 900} Title of line $it", 10.0 * (1 + (page * size / 8 + it) * 0.001)) } } },
    ) { pages -> ChordSheetTitleTypes.of(pages, ChordSheetProfile(10.0)) }

    @Test
    fun `a title at every fifth line is counted in proportion to the lines`() = assertTakesTimeInProportion(
        wholeSize = 64_000,
        inputOf = { size -> List(8) { page -> List(size / 8) { splitLine("${page * size / 8 + it} Line", if (it % 6 == 0) 14.0 else 10.0) } } },
    ) { pages -> ChordSheetTitleTypes.of(pages, ChordSheetProfile(10.0)) }

    @Test
    fun `contents naming the artist too open the song of the title alone atop each page`() {
        val contents = names.mapIndexed { index, name -> line("$name Road (The ${name}s) ........ ${index + 2}", 10.0, 0.0) }
        val songs = names.map { listOf(line("$it Road", 10.0, 0.0), line("(The ${it}s)", 10.0, 0.0)) + song(it) }

        assertEquals(names.map { "$it Road" }, titles(listOf(contents) + songs))
    }

    @Test
    fun `contents outweigh a type a few of the titles are set in`() {
        val contents = names.mapIndexed { index, name -> line("$name Road ........ ${index + 2}", 10.0, 0.0) }
        val songs = names.mapIndexed { index, name -> listOf(line("$name Road", if (index % 2 == 0 && index < 10) 14.0 else 10.0, 0.0)) + song(name) }

        assertEquals(names.map { "$it Road" }, titles(listOf(contents) + songs))
    }

    @Test
    fun `a title with plain text behind it opens its song among bold ones`() {
        val pages = names.mapIndexed { index, name ->
            val title = line("The $name tree", 14.0, 0.0, bold = true)
            listOf(if (index == 7) title.copy(spans = title.spans + line("          G  D", 10.0, 0.0).spans.map { it.copy(start = it.start + 100, end = it.end + 100) }) else title) + song(name)
        }

        assertEquals(names.size, titles(pages.chunked(2).map { it.flatten() }).size)
    }

    @Test
    fun `contents and pages naming the artist beside the title open its song`() {
        val contents = names.mapIndexed { index, name -> line("$name Road (The ${name}s) ........ ${index + 2}", 10.0, 0.0) }
        val songs = names.map { listOf(line("$it Road (The ${it}s)", 10.0, 0.0)) + song(it) }

        assertEquals(names.size, titles(listOf(contents) + songs).size)
    }

    @Test
    fun `who sings a verse in the titles’ type opens no song`() {
        val pages = names.map { listOf(line(it, 14.0, 0.0, bold = true)) + song(it) + line("All:", 14.0, 0.0, bold = true) + song(it) }

        assertEquals(names, titles(pages))
    }

    @Test
    fun `chords and a capo far behind a numbered title are no part of it wherever it stands`() {
        fun title(index: Int, tail: String) = line("${index + 1}.", 14.0, 0.0, bold = true).let { number ->
            number.copy(spans = number.spans + line("The ${names[index]} tree", 14.0, 0.0, bold = true).shifted(80.0) + line(tail, 10.0, 0.0).shifted(400.0))
        }
        val pages = names.indices.map { listOf(title(it, if (it % 2 == 0) "G  D" else "Capo 2")) + song(names[it], verses = 5) }

        assertEquals(names.map { "The $it tree" }, titles(pages.chunked(2).map { it.flatten() }))
    }

    @Test
    fun `a title opens its song whatever chords or label stand far behind it in larger type`() {
        val tails = listOf("Intro:", "Intro: a  a  G  G  F  a", "//: F  F")
        val pages = names.mapIndexed { index, name ->
            val title = line("The $name tree", 11.0, 0.0, bold = true)
            listOf(if (index % 2 == 0) title else title.copy(spans = title.spans + line(tails[index % 3], 16.0, 0.0).shifted(300.0))) + song(name, verses = 5)
        }

        assertEquals(names.map { "The $it tree" }, titles(pages.chunked(2).map { it.flatten() }))
    }

    @Test
    fun `a chapter’s page and a chapter’s name over the columns are no song`() {
        val pages = names.chunked(2).flatMapIndexed { index, (first, second) ->
            val chapter = if (index % 2 == 0) listOf(listOf(line("Part $index", 18.0, 0.0), line("Songs of the $first", 24.0, 0.0), line("${index + 3}", 9.0, 0.0))) else emptyList()
            fun column(name: String, number: Int) = (listOf(line("$name Road", 14.0, 0.0)) + song(name)).map { it.copy(column = number) }
            chapter + listOf(listOf(line("Songs for the way", 14.0, 0.0)).filter { index % 2 == 1 } + column(first, 0) + column(second, 1))
        }
        val songs = ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) }))

        assertEquals(names.map { "$it Road" }, titles(pages))
        assertEquals(emptyList(), songs.filter { "Songs" in it || "Part" in it })
    }

    @Test
    fun `verses behind bold labels open no song in a book of words`() {
        fun verse(label: String, text: String) = line(label, 10.0, 0.0, bold = true).let { it.copy(spans = it.spans + line(text, 10.0, 0.0).shifted(60.0)) }
        val pages = names.map { name -> listOf(line("The $name tree", 14.0, 0.0, bold = true)) + (1..4).flatMap { listOf(verse("$it.", "Of the $name $it we sing")) + List(4) { line("And sing on of it again", 10.0, 0.0) } } }

        assertEquals(names.size, titles(pages).size)
    }

    @Test
    fun `a song whose sections have bold labels in no known language is one song over many pages too`() {
        val labels = listOf("Ensisäe", "Kertosäe", "Toinen säe", "Silta", "Kolmas säe", "Loppusoitto")
        val pages = List(6) { page -> labels.drop(page % 3).take(2).flatMap { listOf(line(it, 10.0, 0.0, bold = true)) + song(it) } }.toMutableList()
        pages[0] = listOf(line("Rowan", 16.0, 0.0, bold = true)) + pages[0]

        assertEquals(1, titles(pages).size)
    }

    @Test
    fun `a song in type larger than its book’s titles is no chapter’s page`() {
        val pages = names.map { listOf(line(it, 14.0, 0.0, bold = true)) + song(it) }.toMutableList()
        pages.add(5, listOf(line("Willow", 16.0, 0.0, bold = true)) + (1..9).map { line("Words of Willow sung in line $it", 16.0, 0.0) })

        assertTrue(ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) })).any { "Willow sung in line 9" in it })
    }

    @Test
    fun `a short song in type larger than its book’s titles is no chapter’s page`() {
        val round = listOf(line("Willow", 16.0, 0.0, bold = true)) + listOf("Willow bends over the stream", "Bends in the wind and the rain", "Under the willow we dream", "Till we come round here again").map { line(it, 16.0, 0.0) }
        val pages = names.map { listOf(line(it, 14.0, 0.0, bold = true)) + song(it) }.toMutableList()
        pages.add(5, round)

        assertTrue(songs(pages).any { "Bends in the wind" in it && "Till we come round" in it })
    }

    @Test
    fun `a chapter’s page of four long lines is no part of the song before it`() {
        val chapter = listOf("Songs for the evening", "gathered by the river scouts", "for all who sit around", "the fire of the camp").map { line(it, 18.0, 0.0) }
        val pages = names.map { listOf(line(it, 14.0, 0.0, bold = true)) + song(it) }.toMutableList()
        pages.add(5, chapter)

        assertEquals(names, titles(pages))
        assertEquals(emptyList(), songs(pages).filter { "river scouts" in it })
    }

    @Test
    fun `the small print closing the songs of a book stays where it starts a page`() {
        val pages = names.mapIndexed { index, name -> listOf(line("Words of the ${names[(index + 11) % 12]} song by its singer", 8.0, 0.0)).filter { index in 3..7 } + line(name, 14.0, 0.0, bold = true) + song(name) }

        assertEquals(names, titles(pages))
        assertEquals(5, songs(pages).count { "by its singer" in it })
    }

    @Test
    fun `the small line over most titles of a book is no line of the song before it`() {
        val headers = listOf<(Int) -> String>({ "Singer of ${names[it]}" }, { "Songs of the ${names[it / 2]}" })
        headers.forEach { header ->
            val pages = names.mapIndexed { index, name -> listOf(line(header(index), 8.0, 0.0), line(name, 14.0, 0.0, bold = true)) + song(name) }

            assertEquals(names, titles(pages))
            assertEquals(emptyList(), songs(pages).drop(1).filter { "Singer of" in it || "Songs of" in it })
        }
    }

    @Test
    fun `a chapter’s name in small type over the songs of a book is no line of the song before it`() {
        val pages = names.mapIndexed { index, name -> listOf(line("Songs of the hills", 8.0, 0.0)).filter { index % 4 == 2 } + line(name, 14.0, 0.0, bold = true) + song(name) }

        assertEquals(names, titles(pages))
        assertEquals(emptyList(), songs(pages).filter { "Songs of" in it })
    }

    @Test
    fun `the small print of a song ending on the page of the next one stays with its song`() {
        val pages = names.mapIndexed { index, name -> listOf(line("Printed by the friends of the camp", 8.0, 0.0)).filter { index == 4 } + line(name, 14.0, 0.0, bold = true) + song(name) }

        assertTrue("Printed by the friends" in songs(pages)[3])
    }

    @Test
    fun `verses numbered in the margin of a long text open no songs`() {
        val pages = (1..30).map { listOf(line("$it", 10.0, 0.0)) + (1..4).map { index -> line("Words of verse $it sung in line $index", 10.0, (index - 1) * 12.0) } }.chunked(5).map { it.flatten() }

        assertEquals(1, songs(pages).size)
    }

    @Test
    fun `a chapter’s name set as the numbered titles of a book are is no line of the song before it`() {
        val titles = names + names.map { "$it again" }
        val pages = titles.mapIndexed { index, name -> listOf(line("Songs of the sea", 13.0, 0.0, bold = true), line("", 10.0, 0.0)).filter { index % 4 == 2 } + line("${index + 1}. $name", 13.0, 0.0, bold = true) + song(name) }

        assertEquals(titles.size, titles(pages).size)
        assertEquals(emptyList(), songs(pages).filter { "Songs of" in it })
    }

    @Test
    fun `a note set as the numbered titles of a book are at the end of a song stays in it`() {
        val titles = names + names.map { "$it again" }
        val note = line("Ref. a cappella at the end", 13.0, 0.0, bold = true)
        val pages = titles.mapIndexed { index, name -> listOf(line("${index + 1}. $name", 13.0, 0.0, bold = true)) + song(name) + listOf(note).filter { index % 4 == 2 } }

        assertEquals(titles.size, titles(pages).size)
        assertEquals(6, songs(pages).count { "a cappella" in it })
    }

    @Test
    fun `the last line of a song on the page of the next one stays with its song`() {
        val pages = names.mapIndexed { index, name -> listOf(line("The end of the road in small print", 9.0, 0.0)).filter { index == 4 } + line(name, 14.0, 0.0, bold = true) + song(name) + line("A road in small print", 9.0, 0.0) }

        assertTrue("The end of the road in small print" in songs(pages)[3])
    }

    @Test
    fun `chapters’ names in the contents open no song over the title under them`() {
        val chapters = listOf("Songs of the hills", "Songs of the sea")
        val contents = (names + chapters).mapIndexed { index, name -> line("$name ........ ${index + 2}", 10.0, 0.0) }
        val songs = names.mapIndexed { index, name ->
            listOf(line(chapters[index / 6], 24.0, 0.0), line("$index", 9.0, 0.0)).filter { index % 6 == 0 } + line(name, 14.0, 0.0, bold = true) + song(name)
        }

        assertEquals(names, titles(listOf(contents) + songs))
    }

    @Test
    fun `contents telling a book name the second song of a page too`() {
        val all = names + "Willow"
        val contents = all.mapIndexed { index, name -> line("$name Road ........ ${index + 2}", 10.0, 0.0) }
        val songs = names.map { listOf(line("$it Road", 10.0, 0.0)) + song(it) }
        val last = songs.last() + line("", 10.0, 0.0) + line("Willow Road", 10.0, 0.0) + song("Willow")

        assertEquals(all.map { "$it Road" }, titles(listOf(contents) + songs.dropLast(1) + listOf(last)))
    }

    @Test
    fun `a number alone on the line over a title is no part of the song before it`() {
        val pages = names.withIndex().chunked(2).map { part -> part.flatMap { (index, name) -> listOf(line("${index + 1}", 10.0, 0.0), line(name, 14.0, 0.0, bold = true)) + song(name) } }
        val songs = ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) }))

        assertEquals(names, songs.map { Regex("\\{title: (.*?)\\}").find(it)?.groupValues?.get(1) })
        assertTrue(songs.none { song -> song.lines().any { it.isNotEmpty() && it.all(Char::isDigit) } }, songs.take(2).joinToString("\n---\n"))
    }

    @Test
    fun `a numbered title may end in a colon`() {
        val pages = names.mapIndexed { index, name -> listOf(line("${index + 1}. The $name says" + if (index == 7) ":" else "", 14.0, 0.0, bold = true)) + song(name) }

        assertEquals(names.size, titles(pages.chunked(2).map { it.flatten() }).size)
    }

    @Test
    fun `a book’s contents and songs are cut in proportion to their lines`() = assertTakesTimeInProportion(
        wholeSize = 64_000,
        inputOf = { size ->
            val songs = size / 32
            listOf(List(songs) { splitLine("Song number $it of all (Singer) .... ${it + 2}", 10.0) }) +
                List(songs) { song -> List(31) { splitLine(if (it == 0) "Song number $song of all" else "Line $it of song $song", 10.0) } }
        },
    ) { pages -> ChordSheetSongSplit.cuts(pages, ChordSheetProfile(10.0)) }

    @Test
    fun `one long page of titles and songs is cut in proportion to its lines`() = assertTakesTimeInProportion(
        wholeSize = 64_000,
        inputOf = { size -> listOf(List(size) { splitLine(if (it % 8 == 0) "Title $it" else "Line $it", if (it % 8 == 0) 14.0 else 10.0) }) },
    ) { pages -> ChordSheetSongSplit.cuts(pages, ChordSheetProfile(10.0)) }

    /** [title] with [rest] printed a little behind it on its line. */
    /** The lines set one under the other from [baseline] on. */
    private fun List<ChordSheet.Line>.shiftedFrom(baseline: Double) = mapIndexed { index, line -> line.copy(baseline = baseline + index * 12.0) }

    private fun behind(title: ChordSheet.Line, rest: ChordSheet.Line) = title.copy(spans = title.spans + rest.shifted(title.spans.last().end - 10.0))

    private fun ChordSheet.Line.shifted(x: Double) = spans.map { it.copy(start = it.start + x, end = it.end + x) }

    private fun splitLine(text: String, size: Double) =
        ChordSheetSongSplit.Line(text, ChordSheet.Line(listOf(ChordSheet.Span(text, 0.0, 100.0, size))), isChordRow = false, isTitleShaped = true, isTitle = false)
}
