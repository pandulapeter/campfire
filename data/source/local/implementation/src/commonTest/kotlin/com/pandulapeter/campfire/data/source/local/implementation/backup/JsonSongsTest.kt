/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JsonSongsTest {

    private suspend fun read(json: String) = JsonSongs.read(json, fileName = "songs.json")

    private suspend fun texts(json: String) = read(json).map { it.bytes.decodeToString() }

    private fun song(title: String, extra: String = "") = """{"title": "$title", "content": "$SHEET"$extra}"""

    @Test
    fun `reads a root array of songs`() = runTest {
        val files = read("[${song("One")}, ${song("Two")}]")

        assertEquals(listOf("One.cho", "Two.cho"), files.map { it.name })
    }

    @Test
    fun `a title too long for one is cut at the end of a letter`() = runTest {
        val titles = listOf("a".repeat(199) + "🔥" + "b".repeat(300), "a".repeat(199) + "e\u0301" + "b".repeat(300), "Long ".repeat(60))
            .map { ChordProParser.parseMetadata(texts(song(it)).single()).title }

        assertEquals(listOf("a".repeat(199), "a".repeat(199), "Long ".repeat(40).trim()), titles)
    }

    @Test
    fun `a song without a title is read from a list of songs and from JustChords’ own`() = runTest {
        val untitled = listOf("""{"content": "$SHEET"}""", song(""), song("One\\nTwo"))
        val files = read("[${song("One")}, ${untitled.joinToString()}]")
        val ownOnly = JsonSongs.read("""{"songs": [{"rawData": "$SHEET"}]}""", fileName = "backup.justchords")

        assertEquals(4, files.map { it.name }.distinct().size)
        (files + ownOnly.single()).forEach { assertTrue("river" in it.bytes.decodeToString()) }
    }

    @Test
    fun `an untitled object anywhere else is looked into for songs rather than taken for one`() = runTest {
        val songs = """[${song("One")}, ${song("Two")}]"""
        val asText = songs.replace("\\", "\\\\").replace("\"", "\\\"").replace("}, {", "},\\n{")

        assertEquals(listOf("One.cho", "Two.cho"), read("""{"draft": "$SHEET", "songs": $songs}""").map { it.name })
        assertEquals(listOf("One.cho", "Two.cho"), read("""{"songs": "$asText"}""").map { it.name })
        assertEquals(listOf("One.cho", "Two.cho"), JsonSongs.read("""{"songs": "$asText"}""", fileName = "backup.justchords").map { it.name })
        assertEquals(emptyList(), read("""{"title": "One", "verses": [{"content": "$SHEET"}, {"content": "$SHEET"}]}"""))
    }

    @Test
    fun `other work goes on between the songs of a backup`() = runTest {
        var turns = 0
        val other = launch {
            while (true) {
                turns++
                yield()
            }
        }
        read((1..50).joinToString(prefix = "[", postfix = "]") { song("Song $it") })
        other.cancel()

        assertTrue(turns >= 50, "$turns turns")
    }

    @Test
    fun `reads the songs inside a wrapper`() = runTest {
        assertEquals(listOf("One.cho"), read("""{"data": {"items": [${song("One")}]}}""").map { it.name })
    }

    @Test
    fun `reads a song whose fields are JSON inside a string`() = runTest {
        val inner = song("One").replace("\\", "\\\\").replace("\"", "\\\"")

        assertEquals(listOf("One.cho"), read("""{"songs": "[$inner]"}""").map { it.name })
    }

    @Test
    fun `the artist an entry names wins over the line under the title its text repeats - which stays in the song`() = runTest {
        suspend fun textOf(second: String, artist: String?) = texts(
            """[{"title": "Lantern Road by Night"${artist?.let { ", \"artist\": \"$it\"" }.orEmpty()}, "content": "Lantern Road by Night\n$second\n\nG       D\nDown by the river\nC       G\nWe sang until morning"}]""",
        ).single()

        val other = textOf(second = "Carry me over", artist = "Kitchen Table Band")
        assertEquals("Kitchen Table Band", ChordProParser.parseMetadata(other).artist)
        assertTrue("\nCarry me over\n" in other, other)
        assertEquals(1, other.split("Lantern Road by Night").size - 1, other)

        val same = textOf(second = "kitchen table band", artist = "Kitchen Table Band")
        assertEquals("Kitchen Table Band", ChordProParser.parseMetadata(same).artist)
        assertTrue("kitchen table band" !in same, same)
        assertEquals("The Kettles", ChordProParser.parseMetadata(textOf(second = "The Kettles", artist = null)).artist)
    }

    @Test
    fun `reads numbers written as text`() = runTest {
        val text = texts(song("One", extra = """, "capo": "2", "bpm": "96.0"""")).single()

        val metadata = ChordProParser.parseMetadata(text)
        assertEquals(2, metadata.capo)
        assertEquals("96", metadata.tempo)
    }

    @Test
    fun `bracketed headings over inline chords open sections`() = runTest {
        val text = texts(
            """[{"title": "Riverlight", "lyrics_with_chords": "[VERSE]\n[G]Down by the [D]river\n[C]We [A]sang\n\n[CHORUS]\n[C]Carry me [G]over"}]""",
        ).single()

        assertTrue("{start_of_verse: VERSE}\n[G]Down by the [D]river\n[C]We [A]sang\n{end_of_verse}" in text, text)
        assertTrue("{start_of_chorus: CHORUS}\n[C]Carry me [G]over\n{end_of_chorus}" in text, text)
    }

    @Test
    fun `a text with bracketed headings keeps its other lines as they are`() = runTest {
        val lines = "# A remark\\n[Coro]\\n[Do]Down by the [Fa]river\\n\\n[Sol]Carry me [La]over\\n\\n[*softly]Water [N.C.]"
        val text = texts("""[{"title": "Riverlight", "content": "$lines"}]""").single()
        assertEquals(
            "{title: Riverlight}\n# A remark\n{start_of_chorus: Coro}\n[Do]Down by the [Fa]river\n\n[Sol]Carry me [La]over\n\n[*softly]Water [N.C.]\n{end_of_chorus}",
            text.trim(),
        )

        val sectioned = "{start_of_chorus}\\n[Chorus]\\n[G]Down by the [D]river\\n{end_of_chorus}"
        assertEquals(1, Regex("end_of_chorus").findAll(texts("""[{"title": "Riverlight", "content": "$sectioned"}]""").single()).count())
    }

    @Test
    fun `a content of prose with a title yields nothing`() = runTest {
        assertEquals(emptyList(), read("""{"title": "Notes", "content": "Buy milk.\nCall the plumber about the sink."}"""))
    }

    @Test
    fun `a song too long to convert is left unread beside the others`() = runTest {
        val long = """{"title": "Long", "content": "${"G C\\nwe gather here\\n".repeat(100_000)}"}"""

        val files = read("[$long, ${song("One")}]")

        assertEquals(listOf("Long.cho" to ImportedFile.UnreadReason.TOO_LARGE, "One.cho" to null), files.map { it.name to it.unreadReason })
    }

    @Test
    fun `a document of more values than are read says so beside the songs it was read for`() = runTest {
        val files = read("[${song("One")}, ${"[1],".repeat(150_000)} ${song("Two")}]")

        assertEquals(listOf(ImportedFile.unread("songs.json", ImportedFile.UnreadReason.TOO_LARGE)), files.drop(1))
        assertEquals("One.cho", files.first().name)
    }

    @Test
    fun `a notes export yields nothing while four lines of lyrics do`() = runTest {
        val prose = "First line of a note\\nSecond line of it\\nThird line of it\\nFourth line of it"

        assertEquals(emptyList(), read("""[{"title": "Note", "content": "$prose"}]"""))
        val lyrics = texts("""[{"title": "Song", "lyrics": "$prose"}]""").single()
        assertEquals("Song", ChordProParser.parseMetadata(lyrics).title)
        assertTrue("Fourth line of it" in lyrics, lyrics)
    }

    @Test
    fun `a Campfire setlist and a preferences document yield nothing`() = runTest {
        assertEquals(emptyList(), read("""{"title": "Gig", "date": "2026-01-01", "songs": [{"file": "a.cho"}, {"file": "b.cho"}]}"""))
        assertEquals(emptyList(), read("""{"themeColor": "purple", "language": "en", "instrument": {"name": "guitar"}}"""))
    }

    @Test
    fun `the depth and node caps stop cleanly`() = runTest {
        val deep = "[".repeat(40) + song("Deep") + "]".repeat(40)
        val wide = "[" + List(250_000) { "0" }.joinToString(",") + ", ${song("Late")}]"

        assertEquals(emptyList(), read(deep))
        assertEquals(listOf(ImportedFile.unread("songs.json", ImportedFile.UnreadReason.TOO_LARGE)), read(wide))
        assertEquals(emptyList(), read("{not json"))
    }

    @Test
    fun `brackets nested past the parser’s stack read as nothing and brackets inside a text do not count`() = runTest {
        val bracketsInText = song("One", extra = """, "notes": "${"[".repeat(5_000)}"""")

        assertEquals(emptyList(), read("[".repeat(200_000)))
        assertEquals(emptyList(), read("""{"songs": "${"[".repeat(5_000)}"}"""))
        assertEquals(listOf("One.cho"), read(bracketsInText).map { it.name })
    }

    @Test
    fun `chords over lyrics come out as ChordPro with the title and artist in the header`() = runTest {
        val text = texts(song("Riverlight", extra = """, "author": "The Invented Band"""")).single()

        val metadata = ChordProParser.parseMetadata(text)
        assertEquals("Riverlight", metadata.title)
        assertEquals("The Invented Band", metadata.artist)
        assertTrue("[G]Down" in text, text)
    }

    @Test
    fun `two songs of one title are numbered`() = runTest {
        assertEquals(listOf("One.cho", "One 2.cho"), read("[${song("One")}, ${song("One")}]").map { it.name })
    }

    @Test
    fun `a lyric over the first chord row stays a lyric under the object’s own title`() = runTest {
        val content = "Hum along softly now\\nG        D\\nWalking down the road\\nC        G\\nSinging all the way"
        val text = texts("""{"title": "Riverlight", "content": "$content"}""").single()

        assertEquals("Riverlight", ChordProParser.parseMetadata(text).title)
        assertTrue("Hum along softly now\n[G]Walking [D]down the road" in text, text)
    }

    @Test
    fun `content repeating the object’s title is not written twice`() = runTest {
        val content = "Riverlight\\n\\nG        D\\nWalking down the road\\nC        G\\nSinging all the way"
        val text = texts("""{"title": "Riverlight", "content": "$content"}""").single()

        assertEquals(listOf("{title: Riverlight}"), text.lines().filter { "Riverlight" in it })
    }

    @Test
    fun `the object’s spelling of its title wins over the content’s`() = runTest {
        val content = "RIVERLIGHT\\nby The Invented Band\\n\\nG        D\\nWalking down the road\\nC        G\\nSinging all the way"
        val text = texts("""{"title": "Riverlight", "content": "$content"}""").single()

        val metadata = ChordProParser.parseMetadata(text)
        assertEquals("Riverlight", metadata.title)
        assertEquals("The Invented Band", metadata.artist)
        assertTrue(text.lines().none { it.trim() == "RIVERLIGHT" }, text)
    }

    @Test
    fun `content naming the song differently keeps that line`() = runTest {
        val content = "Riverlight - The Invented Band\\n\\nG        D\\nWalking down the road\\nC        G\\nSinging all the way"
        val text = texts("""{"title": "Riverlight", "content": "$content"}""").single()

        assertEquals("Riverlight", ChordProParser.parseMetadata(text).title)
        assertTrue(text.lines().any { it.trim() == "Riverlight - The Invented Band" }, text)
    }

    private companion object {
        const val SHEET = "G         D\\nDown by the river light\\nC         G\\nWe sang until morning"
    }
}
