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

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class ChordSheetWrappedLinesTest {

    /** [text] typed from [start], with [chords] far enough behind it that no words leave the gap. */
    private fun line(text: String, column: Int = 0, start: Double = 0.0, chords: String = "") = ChordSheet.Line(
        spans = listOf(text to start, chords to start + 240.0).flatMap { (typed, from) ->
            typed.mapIndexed { index, c -> ChordSheet.Span(c.toString(), from + index * 6.0, from + (index + 1) * 6.0, 10.0) }
        },
        column = column,
    )

    /** A song of two columns, the first as wide as its [widest] line, the second holding the row [wrapped] under the line [lyric] that fills it. */
    private fun song(lyric: String, wrapped: String, chords: String = "", title: String = "Song", widest: String = "Paper boats are going down the river to the wide open sea", typed: (String) -> String = { it }) = listOf(
        ChordSheet.Line(listOf(ChordSheet.Span(title, 0.0, 80.0, 20.0, isBold = true))),
        line("G         C"),
        line(typed(widest)),
        line(typed("Lanterns on the water")),
        line(typed("Candles in the window")),
        line(lyric, 1, 370.0, chords),
        line(wrapped, 1, 370.0, chords),
        line(typed("Sails are drying"), 1, 370.0, chords),
        line(typed("Nets are on the stone"), 1, 370.0, chords),
        line(typed("Evening falls upon the tired old"), 1, 370.0, chords),
    )

    private fun convert(vararg songs: List<ChordSheet.Line>) =
        ChordSheetConverter.convert(ChordSheet(songs.map { ChordSheet.Page(it) })).last().replace(Regex(" +"), " ").replace(" \n", "\n")

    @Test
    fun `a row opening small goes on with the lyric above it in a narrower column where the other lines open with a capital`() {
        assertContains(convert(song("Morning comes along the harbour", "slowly")), "\nMorning comes along the harbour slowly\nSails are drying\n")
        // Verse opening its lines small fills its column too.
        assertContains(convert(song("morning comes along the harbour", "slowly") { it.lowercase() }), "\nmorning comes along the harbour\nslowly\n")
    }

    @Test
    fun `a song of too few lines to tell how they open is read as its book is`() {
        val short = song("Morning comes along the harbour", "slowly", title = "Tide").let { lines -> lines.take(4) + lines.subList(5, 7) + lines.last() }
        assertContains(convert(short), "\nMorning comes along the harbour\nslowly\n")
        assertContains(convert(song("Morning comes along the harbour", "slowly"), short), "\nMorning comes along the harbour slowly\n")
    }

    @Test
    fun `a lyric ending in a closing mark or in the chords printed behind it is not gone on with`() {
        assertContains(convert(song("Morning comes along the harbour,", "slowly")), "\nMorning comes along the harbour,\nslowly\n")
        assertContains(convert(song("Morning comes along the harbour", "slowly", chords = "G C")), "\nMorning comes along the harbour [G] [C]\nslowly [G] [C]\n")
    }

    @Test
    fun `a lyric ending in a chord set in another type than its words is not gone on with`() {
        fun withChord(text: String) = line(text, 1, 370.0).let { line -> line.copy(spans = line.spans + ChordSheet.Span("A", line.spans.last().end + 6.0, line.spans.last().end + 12.0, 10.0, isBold = true)) }
        val lines = song("Morning comes along the harbour", "slowly").map { line -> if (line.spans.joinToString("") { it.text } in listOf("Morning comes along the harbour", "slowly")) withChord(line.spans.joinToString("") { it.text }) else line }

        assertFalse("harbour [A] slowly" in convert(lines), convert(lines))
    }

    @Test
    fun `any row goes on with a line of the widest column that alone ends in a space`() {
        val wide = "Paper boats are going down the river to the wide open sea, "
        val lines = song("Morning comes along the harbour", "Sails").flatMapIndexed { index, line -> if (index == 2) listOf(line(wide), line("Lanterns on their masts and all the sails are set")) else listOf(line) }

        assertContains(convert(lines), "\n[G]Paper boat[C]s are going down the river to the wide open sea, Lanterns on their masts and all the sails are set\n")
        assertContains(convert(lines.map { line -> if (line.spans.joinToString("") { it.text } == wide) line(wide.trimEnd()) else line }), "open sea,\nLanterns on their masts")
    }

    @Test
    fun `a song none of whose lines stops short of the others goes on with none of them`() {
        val lines = listOf("Morning comes along the river", "slowly comes along the river", "Waters come along the river", "Sails come along the river")
        val even = song("Morning comes along the harbour", "slowly", title = "Tide").take(4) + lines.map { line(it, 1, 370.0) }

        assertContains(convert(song("Morning comes along the harbour", "slowly"), even), "\nMorning comes along the river\nslowly comes along the river\n")
    }

    @Test
    fun `a long row is a line of its own in a song that opens more of its lines small than its book does`() {
        val own = song("Morning comes along the harbour", "slowly over all the masts", title = "Tide") + listOf("Sails", "and nets", "and boats", "and birds").map { line(it, 1, 370.0) }

        assertContains(convert(song("Morning comes along the harbour", "slowly"), song("Morning comes along the harbour", "slowly"), own), "\nMorning comes along the harbour\nslowly over all the masts\n")
    }

    @Test
    fun `a song of short lines goes on with none of them`() {
        val lines = listOf("Morning comes along", "slowly over", "Waters", "Lanterns", "Sails", "Nets")
        val short = listOf(ChordSheet.Line(listOf(ChordSheet.Span("Tide", 0.0, 80.0, 20.0, isBold = true))), line("G  C")) + lines.map(::line) + lines.map { line(it, 1, 370.0) }

        assertContains(convert(song("Morning comes along the harbour", "slowly"), short), "\nMorning comes along\nslowly over\n")
    }

    @Test
    fun `a long row under a line of the widest column is a line of its own where the others open small`() {
        fun longest(rest: String) = song("morning comes along the harbour", "sails") { it.lowercase() }.flatMapIndexed { index, line -> if (index == 2) listOf(line, line(rest)) else listOf(line) }

        assertContains(convert(longest("lanterns on their masts and all are set")), " open sea\nlanterns on their masts and all are set\n")
        assertContains(convert(longest("and beyond")), " open sea and beyond\n")
    }

    @Test
    fun `a long word broken off a line that ends well before its column’s edge tells the space it was broken at`() {
        // The space ends lines broken at it alone, one of them short, as the word after it was too long for the room.
        val book = song("Morning comes along the ", "unbelievably-far-reaching", widest = "Paper boats are going down the r")
        val wide = "Paper boats are going down the river to the wide open sea, "
        val lines = song("Morning comes along the harbour", "Sails", title = "Tide").flatMapIndexed { index, line -> if (index == 2) listOf(line(wide), line("Lanterns on their masts and all the sails are set")) else listOf(line) }

        assertContains(convert(book, lines), "open sea, Lanterns on their masts")
    }

    @Test
    fun `a word cut by a hyphen goes on without a space`() {
        assertContains(convert(song("morning comes along the har-", "bour") { it.lowercase() }), "\nmorning comes along the har-bour\nsails are drying\n")
        // The second hyphen some languages open the rest with is no letter of it, and a dash closing what one opened cuts no word.
        assertContains(convert(song("morning comes along the har-", "-bour") { it.lowercase() }), "\nmorning comes along the har-bour\nsails are drying\n")
        assertContains(convert(song("morning -says the harbour-", "slowly") { it.lowercase() }), "\nmorning -says the harbour-\nslowly\n")
    }

    @Test
    fun `a short row goes on with a lyric broken at one space more than the other lines end in`() {
        val typed = { text: String -> "${text.lowercase()} " }
        val widest = "Paper boats are going down the river"
        assertContains(convert(song("morning comes along the harbour  ", "slowly ", widest = widest, typed = typed)), "\nmorning comes along the harbour slowly\nsails are drying\n")
        assertContains(convert(song("morning comes along the harbour ", "slowly ", widest = widest, typed = typed)), "\nmorning comes along the harbour\nslowly\n")
        // Another column of the song has room for the word.
        assertContains(convert(song("morning comes along the harbour  ", "slowly ", typed = typed)), "\nmorning comes along the harbour\nslowly\n")
        // A long row is as likely a line of its own.
        assertContains(convert(song("morning comes along the harbour  ", "Slowly on a quiet tide ", widest = widest, typed = typed)), "\nmorning comes along the harbour\nSlowly on a quiet tide\n")
    }
}
