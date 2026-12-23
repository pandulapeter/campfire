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
    fun `labels left empty say nothing but stand under a title all the same`() {
        assertEquals("{title: Riverlight}\n{artist: The Invented Band}\n\n$BODY", ChordSheetConverter.withPlainHeader("Riverlight\nThe Invented Band\nKey: \nTempo: \n\n$BODY"))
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

    private companion object {
        const val BODY = "Verse 1:\n[G]Down by the [D]river\n[Em]Light on the [C]water"
    }
}
