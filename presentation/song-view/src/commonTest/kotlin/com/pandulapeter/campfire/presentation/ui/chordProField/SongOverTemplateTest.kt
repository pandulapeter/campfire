/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongOverTemplateTest {

    private val template = "{title: Typed title}\n{artist: Typed artist}\n{album: Typed album}\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n" +
        "{start_of_verse}\n\n{end_of_verse}\n"

    @Test
    fun `a whole song takes the template’s place and is given only the header lines it lacks`() {
        assertEquals(
            "{title: Riverlight}\n{artist: The Invented Band}\n{album: Typed album}\n{key: }\n{capo: 0}\n{tempo: 90}\n{time: 4/4}\n\n[G]Paper boat\n",
            songOverTemplate(template, "{title: Riverlight}\n{artist: The Invented Band}\n{tempo: 90}\n\n[G]Paper boat\n"),
        )
    }

    @Test
    fun `the typed artist is kept where the song names none or leaves it empty`() {
        val expected = "{title: Riverlight}\n{artist: Typed artist}\n{album: Typed album}\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n[G]Paper boat\n"
        assertEquals(expected, songOverTemplate(template, "{t: Riverlight}\n\n[G]Paper boat\n")?.replace("{t:", "{title:"))
        assertEquals(expected, songOverTemplate(template, "{title: Riverlight}\n{artist: }\n\n[G]Paper boat\n"))
    }

    @Test
    fun `a header pasted on its own keeps the empty verse`() {
        assertEquals(
            template.replace("Typed title", "Riverlight").replace("Typed artist", "The Invented Band"),
            songOverTemplate(template, "{title: Riverlight}\n{artist: The Invented Band}\n"),
        )
    }

    @Test
    fun `typing goes on in the verse kept and after a whole song`() {
        val headerAlone = songOverTemplate(template, "{title: Riverlight}\n")!!
        assertEquals("\n{end_of_verse}\n", headerAlone.substring(caretIn(headerAlone)))
        val song = songOverTemplate(template, "{title: Riverlight}\n[G]Paper boat\n")!!
        assertEquals(song.length, caretIn(song))
    }

    @Test
    fun `an empty section pasted with its header is the only one`() {
        val song = songOverTemplate(template, "{title: Riverlight}\n{start_of_chorus}\n\n{end_of_chorus}\n")!!
        assertEquals(listOf("{start_of_chorus}"), song.lines().filter { it.startsWith("{start_of") })
        val copied = songOverTemplate(template, template)!!
        assertEquals(1, copied.lines().count { it == "{start_of_verse}" })
    }

    @Test
    fun `lyrics and chords without a title leave the template`() {
        assertNull(songOverTemplate(template, "[G]Paper boat\n[C]On the river\n"))
        assertNull(songOverTemplate(template, "{tempo: 90}\n{title: }\n[G]Paper boat\n"))
    }

    @Test
    fun `a song with anything written in it is no template`() {
        val song = "{title: Riverlight}\n[G]Paper boat\n"
        assertNull(songOverTemplate(template.replace("verse}\n\n", "verse}\nWords\n"), song))
        assertNull(songOverTemplate(template + "Words\n", song))
        assertNull(songOverTemplate(template.replace("{key: }", "{key: }\n{tag: Folk}"), song))
        assertNull(songOverTemplate(template.replace("{key: }", "# A note\n{key: }"), song))
    }

    @Test
    fun `what was put in is read from the caret`() {
        assertEquals("{title: B}\n", insertedAtCaret(before = "{title: A}\n", after = "{title: B}\n{title: A}\n", selection = TextRange.Zero))
        assertEquals("cd", insertedAtCaret(before = "abef", after = "abcdef", selection = TextRange(2)))
        assertNull(insertedAtCaret(before = "abef", after = "abcdf", selection = TextRange(2, 3)))
        assertNull(insertedAtCaret(before = "abef", after = "abXf", selection = TextRange(2)))
    }
}
