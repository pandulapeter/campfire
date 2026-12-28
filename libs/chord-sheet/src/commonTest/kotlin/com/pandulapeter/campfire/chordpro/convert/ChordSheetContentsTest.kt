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

import com.pandulapeter.campfire.pageSong.PageLineScores
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordSheetContentsTest {

    @Test
    fun `an index after the last song is no part of it for all that its letter reads as a chord`() {
        val index = listOf("Songs by name", "A") + names.map { "$it . . . . 3" }

        assertEquals(converted(songs()), converted(songs() + listOf(index.map(::text))))
    }

    @Test
    fun `an index starting under the last song’s end leaves it whole`() {
        val end = listOf("And then the evening came", "And then the fire was lit", "And then we sang once more").map(::text)

        assertEquals(converted(songs().let { it.dropLast(1) + listOf(it.last() + end) }), converted(songs() + listOf(end + names.map(::text))))
    }

    @Test
    fun `a song singing two others’ titles is no list of them in a book`() {
        val alleluia = listOf(title("Alleluia")) + listOf("Alder, alleluia", "Birch, alleluia", "Alder, alleluia").map(::text)

        assertEquals(names + "Alleluia", titles(songs() + listOf(alleluia)))
    }

    @Test
    fun `contents setting each number on a line of its own are no song`() {
        val contents = listOf(title("Contents")) + names.flatMapIndexed { index, name -> listOf(text("${index + 1} |"), text(name), text("${index + 7}")) }

        assertEquals(converted(songs()), converted(listOf(contents) + songs()))
    }

    @Test
    fun `neither the cover nor the imprint nor the contents before a book’s first title are a song`() {
        val cover = listOf("Songs for the fire", "Collected by", "The Rowan Scouts", "Spring 2019").map(::text)
        val imprint = List(6) { text("Printed in a small number for the friends of the camp") } + text("ISBN 000-0-00-000000-0")
        val contents = listOf(text("Contents")) + names.map(::text)
        val numbered = (1..12).map { text("A name no title has . . . . $it") }

        assertEquals(converted(songs()), converted(listOf(cover, imprint, contents, numbered) + songs()))
        assertEquals(converted(songs()), converted(listOf(cover) + songs()))
    }

    @Test
    fun `a cover and lists set as the titles are no song where the songs have chords`() {
        val cover = listOf("Songs for the fire", "Version 3", "Spring 2019").map(::title)
        val contents = listOf(title("What is in it")) + (1..12).map { text("A name no title has . . . . $it") }
        val index = listOf(title("What it is about")) + (1..12).map { text("Hills and birds . . . . $it") }

        assertEquals(converted(songs()), converted(listOf(cover, contents) + songs() + listOf(index)))
    }

    @Test
    fun `a song of words alone before or after the songs with chords stays`() {
        val words = listOf(title("Rowan")) + listOf("Sing it x2", "Round and round x2", "Sing it x2", "Home again x2").map(::text)

        assertEquals(listOf("Rowan") + names + "Rowan", titles(listOf(words) + songs() + listOf(words)))
    }

    @Test
    fun `a last song of words alone stays where its page prints the imprint too`() {
        val words = listOf(title("Rowan")) + listOf("The rowan stands upon the hill", "The rowan stands alone", "And all the birds are singing still", "The songs that they have known").map(::text)
        val imprint = text("Printed for the friends of the camp, ISBN 000-0-00-000000-0")

        assertEquals(names + "Rowan", titles(songs() + listOf(words + imprint)))
        assertEquals(3, converted(songs().take(2) + listOf(words + imprint)).size)
        assertEquals(converted(songs()), converted(songs() + listOf(listOf(title("Songs for the fire")) + listOf("The Rowan Scouts", "Spring 2019", "ISBN 000-0-00-000000-0").map(::text))))
    }

    @Test
    fun `words without chords before a book’s first title are never left out`() {
        val cover = listOf(text("Songs for the fire"))
        val stanza = listOf("The rowan stands upon the hill", "The rowan stands alone", "And all the birds are singing still", "The songs that they have known")
        val contents = listOf(text("Contents")) + names.map(::text)
        val expected = listOf(stanza.joinToString("\n", postfix = "\n")) + converted(songs())

        assertEquals(expected, converted(listOf(cover, stanza.map(::text), contents) + songs()))
        assertEquals(expected, converted(listOf(cover, contents, stanza.map(::text)) + songs()))
        assertEquals(expected, converted(listOf(stanza.map(::text)) + songs()))
    }

    @Test
    fun `a page between two lists before a book’s first title is a part of its own`() {
        val preface = List(12) { text("The songs we have been singing for so many summers") }
        // The split knows a list by whole entries only, so this one is told when the songs are, and the three are one part.
        val contents = listOf(text("Contents")) + names.map { text("$it and its chords") }

        assertEquals(names.size + 2, converted(listOf(preface, contents, preface) + songs()).size)
    }

    @Test
    fun `the last lines of a first song under no title are no cover for standing on a page of their own`() {
        val stanza = List(6) { text("The rowan stands upon the hill alone") }

        assertTrue("\nAnd so it ends" in converted(listOf(stanza, listOf(text("And so it ends"))) + songs()).first())
    }

    @Test
    fun `a first song written without spaces is no cover`() {
        val stanza = List(4) { text("Therowanstandsuponthehill") }

        assertEquals(names.size + 1, converted(listOf(stanza) + songs()).size)
    }

    @Test
    fun `a round of three lines on a page after the cover is no second cover`() {
        val round = List(3) { text("Sing it round and round again") }

        assertEquals(names.size + 1, converted(listOf(listOf(text("Songs for the fire")), round) + songs()).size)
    }

    @Test
    fun `words above the contents on their page stay`() {
        val stanza = List(4) { text("The rowan stands upon the hill alone") }

        assertEquals(names.size + 1, converted(listOf(stanza + text("Contents") + names.map(::text)) + songs()).size)
    }

    @Test
    fun `a preface’s entries above the ones naming songs are no stanza`() {
        val preface = List(5) { text("A word about the capo number $it . . . . ${it + 3}") }

        assertEquals(names.size, converted(listOf(preface + names.map { text("$it . . . . 9") }) + songs()).size)
    }

    @Test
    fun `a first song under no title of its book’s type stays though the contents come before it`() {
        val first = listOf(text("Oak")) + song("Oak")
        val contents = (names + "Oak").map { text("$it . . . . 3") }

        assertEquals(converted(listOf(first) + songs()), converted(listOf(contents, first) + songs()))
    }

    @Test
    fun `no song of a book is cropped`() {
        val pages = songs()
        val junk = List(pages.sumOf { it.size }) { PageLineScores(if (it % 9 < 7) floatArrayOf(0f, 1f, 0f, 0f, 0f) else floatArrayOf(1f, 0f, 0f, 0f, 0f)) }

        assertEquals(converted(pages), converted(pages, junk))
    }

    @Test
    fun `a web page cut at its own headings is cropped`() {
        val prose = List(9) { text("What a reader of the page has to say about it") }
        val pages = listOf(listOf(title("Rowan")) + song("Rowan") + prose) + listOf("The meaning", "Rate it", "The band", "More of them", "The author").map { listOf(title(it)) + prose }
        val junk = List(pages.sumOf { it.size }) { PageLineScores(if (it < 9) floatArrayOf(0f, 1f, 0f, 0f, 0f) else floatArrayOf(1f, 0f, 0f, 0f, 0f)) }

        assertTrue("What a reader" !in converted(pages, junk).first())
    }

    private val names = listOf("Alder", "Birch", "Cedar", "Dogwood", "Elm", "Fir", "Ginkgo", "Hazel", "Ivy", "Juniper", "Larch", "Maple")

    private fun songs() = names.map { listOf(title(it)) + song(it) }

    private fun song(name: String) = (1..4).flatMap { listOf(text("G    D"), text("Words of $name sung in line $it")) }

    private fun title(text: String) = line(text, size = 14.0)

    private fun text(text: String) = line(text, size = 10.0)

    private fun line(text: String, size: Double) = ChordSheet.Line(
        text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), 20.0 + index * size * 0.6, 20.0 + (index + 1) * size * 0.6, size) },
    )

    private fun converted(pages: List<List<ChordSheet.Line>>, scores: List<PageLineScores>? = null) =
        ChordSheetConverter.convert(ChordSheet(pages.map { ChordSheet.Page(it) }), pageScores = scores)

    private fun titles(pages: List<List<ChordSheet.Line>>) = converted(pages).map { Regex("\\{title: (.*?)\\}").find(it)?.groupValues?.get(1) }
}
