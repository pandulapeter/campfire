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
import kotlin.test.assertEquals

class ChordProPlainHeaderTest {

    @Test
    fun `a title over labelled lines becomes the header of a text with its chords in brackets`() {
        assertEquals(
            "{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n{tempo: 96}\n{capo: 2}\n\n$BODY",
            ChordSheetConverter.withPlainHeader("Riverlight\nArtist: The Invented Band\nKey: G\nBPM: 96\nCapo 2\n\n$BODY"),
        )
    }

    @Test
    fun `a line between the title and a label is the artist`() {
        assertEquals("{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n\n$BODY", ChordSheetConverter.withPlainHeader("\nRiverlight  \r\nThe Invented Band\r\nkey: G\r\n\r\n$BODY"))
    }

    @Test
    fun `a credit under the title names the artist without its words`() =
        assertEquals("{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\nby The Invented Band\nKey: G\n\n$BODY"))

    @Test
    fun `a labelled credit of words and music names the artist`() =
        assertEquals("{title: Riverlight}\n{artist: Dana Levi}\n{key: G}\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\nWords and music by: Dana Levi\nKey: G\n\n$BODY"))

    @Test
    fun `labels left empty say nothing but stand under a title all the same`() {
        assertEquals("{title: Riverlight}\n{artist: The Invented Band}\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\nThe Invented Band\nKey: \nTempo: \n\n$BODY"))
    }

    @Test
    fun `a label left empty over its value is left out where the value is read and kept where it is not`() {
        assertEquals("{title: Riverlight}\n{tempo: 97}\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\nTempo:\n96.5 bpm\n\n$BODY"))
        assertEquals("{title: Riverlight}\n\nDown by the river\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\nCapo:\nDown by the river\n$BODY"))
    }

    @Test
    fun `labelled titles and artists are read in either order`() {
        assertEquals("{artist: The Invented Band}\n{title: Riverlight}\n\n$BODY", ChordSheetConverter.withPlainHeader("Artist: The Invented Band\nTitle: Riverlight\n\n$BODY"))
    }

    @Test
    fun `first lines that may be a lyric a remark a heading or names in either order stay where they are`() {
        listOf(
            "Riverlight\n\n$BODY",
            "Down by the river\n$BODY",
            "Riverlight - The Invented Band\n\n$BODY",
            "The Invented Band\nRiverlight\n\nPlay with open chords\n\n$BODY",
            "Capo 5\n\n$BODY",
            "Verse 1:\nKey: G\n$BODY",
            "[Intro]\nKey: G\n$BODY",
            "G D Em C\nKey: G\n$BODY",
            "# Written down by ear\nKey: G\n\n$BODY",
            "# My songbook\nRiverlight\nKey: G\n\n$BODY",
            "(softly)\nKey: G\n$BODY",
            "Riverlight\nCapo 2nd fret, Key: G, Tempo: 90\n\n$BODY",
            "One line\nand another\nand a third\nKey: G\n\n$BODY",
        ).forEach { text -> assertEquals(text, ChordSheetConverter.withPlainHeader(text)) }
    }

    @Test
    fun `a text naming its song in a directive or holding several songs is left as it is`() {
        listOf(
            "Riverlight\nKey: G\n\n{title: Another Name}\n$BODY",
            "Riverlight\nKey: G\n\n$BODY\n\nHill Song\nKey: D\n\n$BODY",
        ).forEach { text -> assertEquals(text, ChordSheetConverter.withPlainHeader(text)) }
    }

    @Test
    fun `soft line breaks and invisible characters among the labels are read as the converter reads them`() {
        val body = BODY.substringAfter('\n')
        mapOf(
            "Riverlight\nKey: G\u000BCapo: 2" to "{title: Riverlight}\n{key: G}\n{capo: 2}",
            "Riverlight\nKey: G\u2028Capo: 2" to "{title: Riverlight}\n{key: G}\n{capo: 2}",
            "Riverlight\nKey: G\u2028" to "{title: Riverlight}\n{key: G}",
            "Riverlight\nArtist: Foo\u000BKey: G" to "{title: Riverlight}\n{artist: Foo}\n{key: G}",
            "Riverlight\nKey: \u200B" to "{title: Riverlight}",
        ).forEach { (header, expected) -> assertEquals("$expected\n\n$body", ChordSheetConverter.withPlainHeader("$header\n\n$body")) }
    }

    @Test
    fun `a row of labels far down the header is read like the first`() {
        val credits = List(16) { "Composer: Someone $it" }
        assertEquals(
            "{title: Riverlight}\n${credits.joinToString("\n") { "{${it.replaceFirstChar(Char::lowercase)}}" }}\n{key: G}\n{capo: 2}\n\n$BODY",
            ChordSheetConverter.withPlainHeader("Riverlight\n${credits.joinToString("\n")}\nKey: G  Capo: 2\n\n$BODY"),
        )
    }

    @Test
    fun `a line under a label the header has no field for is neither the artist nor the title`() {
        mapOf(
            "Riverlight\nStyle: Folk\nKey: G" to "{title: Riverlight}\n{key: G}\n\nStyle: Folk",
            "Riverlight\nTranspose: 2\nKey: G" to "{title: Riverlight}\n{key: G}\n\nTranspose: 2",
            "Riverlight\nNota: suonare piano\nKey: G" to "{title: Riverlight}\n{key: G}\n\nNota: suonare piano",
            "Riverlight\nThe Invented Band\nStyle: Folk\nKey: G" to "{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n\nStyle: Folk",
            "Style: Folk\nTitle: Riverlight\nKey: G" to "{title: Riverlight}\n{key: G}\n\nStyle: Folk",
            "Strumming: D DU\nKey: G" to "Strumming: D DU\nKey: G",
            "Strumming pattern: D DU\nRiverlight\nKey: G" to "Strumming pattern: D DU\nRiverlight\nKey: G",
            "Pengetés: le le fel\nKey: G" to "Pengetés: le le fel\nKey: G",
            "Riverlight\nStyle: Folk" to "Riverlight\nStyle: Folk",
        ).forEach { (header, expected) -> assertEquals("$expected\n\n$BODY", ChordSheetConverter.withPlainHeader("$header\n\n$BODY")) }
    }

    @Test
    fun `a title with a colon in it is a title still`() {
        mapOf(
            "Psalm 23: The Lord\nKey: G" to "{title: Psalm 23: The Lord}\n{key: G}",
            "Love: A Song\nKey: G" to "{title: Love: A Song}\n{key: G}",
            "Riverlight: Reprise\nThe Invented Band\nKey: G" to "{title: Riverlight: Reprise}\n{artist: The Invented Band}\n{key: G}",
            "Riverlight\nWords: Some One\nKey: G" to "{title: Riverlight}\n{artist: Some One}\n{key: G}",
        ).forEach { (header, expected) -> assertEquals("$expected\n\n$BODY", ChordSheetConverter.withPlainHeader("$header\n\n$BODY")) }
    }

    @Test
    fun `a label saying more than its field holds is read and stays as written too`() {
        mapOf(
            "Capo: 2 (or 4 with D shapes)\nKey: G" to "{capo: 2}\n{key: G}\n\nCapo: 2 (or 4 with D shapes)",
            "Capo: 5th fret, standard tuning" to "{capo: 5}\n\nCapo: 5th fret, standard tuning",
            "Capo: 2 (G shapes), low voice" to "{key: G}\n{capo: 2}\n\nCapo: 2 (G shapes), low voice",
            "Key: G\nTempo: 96 (slower at the end)" to "{key: G}\n{tempo: 96}\n\nTempo: 96 (slower at the end)",
            "Key: G\nTempo: 120 BPM, 4/4" to "{key: G}\n{tempo: 120}\n\nTempo: 120 BPM, 4/4",
            "Difficulty: beginner\nTranscribed by: Me\nKey: G" to "{key: G}\n\nDifficulty: beginner\nTranscribed by: Me",
            "Key: G  Transposition: +2  Capo: 3" to "{key: G}\n{capo: 3}\n\nKey: G  Transposition: +2  Capo: 3",
        ).forEach { (labels, expected) -> assertEquals("{title: Riverlight}\n$expected\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\n$labels\n\n$BODY")) }
    }

    @Test
    fun `a label naming several values of one field is only kept as written`() {
        listOf("Capo: 0 or 2", "Capo: 2 or 4", "Capo: 2/4", "Capo: no (or 2)", "Capo: guitar 1 on 2", "Capo: 2 (G shapes) or 4 (D shapes)", "Tempo: 96-104", "Tempo: 96, then 120").forEach { label ->
            assertEquals("{title: Riverlight}\n{key: G}\n\n$label\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\n$label\nKey: G\n\n$BODY"))
        }
        assertEquals("Riverlight\nKey: G  Capo:\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\nKey: G  Capo:\n\n$BODY"))
    }

    @Test
    fun `a value its field holds whole is read however it is worded`() {
        mapOf(
            "Capo: 2nd fret" to "\n{capo: 2}",
            "Capo on 2nd fret" to "\n{capo: 2}",
            "Kapo: 3. Bund" to "\n{capo: 3}",
            "Capo: fret 2" to "\n{capo: 2}",
            "Capo: 2 fret." to "\n{capo: 2}",
            "Tempo: 120 b.p.m." to "\n{tempo: 120}",
            "Tempo: 120/min" to "\n{tempo: 120}",
            "Capo: III" to "\n{capo: 3}",
            "Capo: 2 (G shapes)" to "\n{key: G}\n{capo: 2}",
            "Capo: No capo" to "",
            "Capo: 0" to "",
            "Tuning: E A D G B E" to "",
            "Tempo: 96 BPM" to "\n{tempo: 96}",
            "Tempo: Slow" to "\n{tempo: Slow}",
            "96 BPM" to "\n{tempo: 96}",
        ).forEach { (label, expected) -> assertEquals("{title: Riverlight}$expected\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\n$label\n\n$BODY")) }
    }

    private companion object {
        const val BODY = "Verse 1:\n[G]Down by the [D]river\n[Em]Light on the [C]water"
    }
}
