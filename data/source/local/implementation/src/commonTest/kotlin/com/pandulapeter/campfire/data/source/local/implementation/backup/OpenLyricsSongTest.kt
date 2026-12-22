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
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.data.formats.document.XmlElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenLyricsSongTest {

    private fun song(lyrics: String, properties: String = "<titles><title>Riverlight</title></titles>", attributes: String = "") =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?xml-stylesheet href=\"ol.css\" type=\"text/css\"?>\n" +
            "<song xmlns=\"http://openlyrics.info/namespace/2009/song\" version=\"0.9\"$attributes>\n" +
            "<properties>$properties</properties>\n<lyrics>$lyrics</lyrics></song>"

    private fun verse(lines: String, name: String = "v1", attributes: String = "") = "<verse name=\"$name\"$attributes><lines>$lines</lines></verse>"

    /** The song under its header, which is one title line here. */
    private fun body(lyrics: String, order: String? = null) = OpenLyricsSong.read(
        text = song(lyrics, "<titles><title>Riverlight</title></titles>" + order?.let { "<verseOrder>$it</verseOrder>" }.orEmpty()),
        fallbackTitle = "x",
    )!!.removePrefix("{title: Riverlight}\n").trimEnd()

    private fun verseOf(lines: String) = body(verse(lines)).removeSurrounding("{start_of_verse: Verse 1}\n", "\n{end_of_verse}")

    @Test
    fun `the lines of an older document stay apart with or without space between them`() {
        val expected = "[G]One line\nTwo [D]lines"
        assertEquals(expected, verseOf("<line><chord name=\"G\"/>One line</line><line>Two <chord name=\"D\"/>lines</line>"))
        assertEquals(expected, verseOf("\n  <line><chord name=\"G\"/>One line</line>\n  <line>Two <chord name=\"D\"/>lines</line>\n"))
    }

    @Test
    fun `the properties become the header`() {
        val properties = """
            <copyright>2026 Nobody</copyright><key>D</key><tempo type="bpm">96</tempo><timeSignature>3/4</timeSignature>
            <authors><author type="words">Ann Example</author><author type="music">Ben Example</author></authors>
            <titles><title lang="de">Flusslicht</title><title lang="en">Riverlight</title></titles><variant>Evening</variant>
            <themes><theme>Folk</theme><theme lang="de">Volk</theme><theme>Water</theme></themes>
        """

        val metadata = ChordProParser.parseMetadata(OpenLyricsSong.read(song(verse("La"), properties), "x")!!)

        assertEquals("Riverlight", metadata.title)
        assertEquals("Evening", metadata.subtitle)
        assertEquals(listOf("Ann Example", "Ben Example"), metadata.artists)
        assertEquals("Ann Example", metadata.lyricist)
        assertEquals("Ben Example", metadata.composer)
        assertEquals("D", metadata.key)
        assertEquals("96", metadata.tempo)
        assertEquals("3/4", metadata.time)
        assertEquals("2026 Nobody", metadata.copyright)
        assertEquals(listOf("Folk", "Water"), metadata.tags)
    }

    @Test
    fun `a tempo in words is left out and a song without a title is named by its file`() {
        val metadata = ChordProParser.parseMetadata(OpenLyricsSong.read(song(verse("La"), "<tempo type=\"text\">Slow</tempo>"), "Meadow")!!)

        assertNull(metadata.tempo)
        assertEquals("Meadow", metadata.title)
    }

    @Test
    fun `chords of either version stand where they are in the words`() {
        assertEquals("Down by the [D7]river\n[G]we sang", verseOf("\n  Down by the <chord name=\"D7\"/>river<br/>\n  <chord name=\"G\"/>we sang\n"))
        assertEquals("Down [Am7/G]by the [D]river", verseOf("Down <chord root=\"A\" structure=\"min7\" bass=\"G\"/>by the <chord root=\"D\"/>river"))
    }

    @Test
    fun `chords wrapping their words keep them and nested ones are played from the inside out`() {
        assertEquals("[G]Down by\nthe [D]river", verseOf("<chord root=\"G\">Down by<br/>the </chord><chord root=\"D\">river</chord>"))
        assertEquals("[D][G][A]Down", verseOf("<chord root=\"A\"><chord root=\"G\"><chord root=\"D\">Down</chord></chord></chord>"))
        assertEquals("[G]Down [D]river", verseOf("<chord root=\"G\">Down <chord root=\"D\">river</chord></chord>"))
        assertEquals("Down [G]", verseOf("Down <chord root=\"G\"/>"))
    }

    @Test
    fun `an instrumental part is its chords in a row`() {
        val part = "<instrument name=\"i\"><lines><beat><chord root=\"G\"/><chord root=\"D\"/></beat><beat><chord root=\"C\"/></beat></lines></instrument>"

        assertEquals("{comment: Intro}\n[G] [D] [C]", body(part))
    }

    @Test
    fun `formatting tags are dropped and their words and line breaks kept`() {
        assertEquals("Down by the river\nwe sang", verseOf("Down <tag name=\"r\"><tag name=\"it\">by</tag> the</tag> river<tag name=\"br\"/>we <b>sang</b>"))
    }

    @Test
    fun `comments and parts and repeats stand above their lines`() {
        val lines = "<verse name=\"v1\"><lines><comment>Softly</comment><br/>Down by the river</lines>" +
            "<lines part=\"men\" repeat=\"2\">We <comment>all}</comment>sang</lines></verse>"

        assertEquals("{start_of_verse: Verse 1}\n{comment: Softly}\nDown by the river\n{comment: men, 2x}\n{comment: all)}\nWe sang\n{end_of_verse}", body(lines))
    }

    @Test
    fun `lyrics that read as ChordPro are escaped around the chords`() {
        assertEquals("[G](the) river\n(chorus)\n(so[D]ng)", verseOf("<chord root=\"G\"/>[the] river<br/>{chorus}<br/>{so<chord root=\"D\"/>ng}"))
        assertFalse(verseOf("La<br/>#hush").lines().any { it.startsWith("#") })
        assertEquals("[G(x)]La", verseOf("<chord name=\"G[x]\"/>La"))
    }

    @Test
    fun `sections are named by their letters`() {
        val names = listOf("v1a", "c", "p", "b2", "e", "i", "o", "Coda}")

        assertEquals(
            listOf(
                "{start_of_verse: Verse 1a}", "{start_of_chorus: Chorus}", "{comment: Pre-chorus}", "{start_of_bridge: Bridge 2}",
                "{comment: Ending}", "{comment: Intro}", "{comment: Other}", "{comment: coda)}",
            ),
            body(names.joinToString("") { verse("La", it) }).lines().filter { it.startsWith("{") && !it.startsWith("{end") },
        )
    }

    @Test
    fun `the verse order recalls the chorus and names any other section sung again`() {
        val lyrics = verse("One", "v1a") + verse("Two", "v1b") + verse("Left out", "b") + verse("Sing", "c")

        assertEquals(
            "{start_of_verse: Verse 1a}\nOne\n{end_of_verse}\n\n{start_of_verse: Verse 1b}\nTwo\n{end_of_verse}\n\n" +
                "{start_of_chorus: Chorus}\nSing\n{end_of_chorus}\n\n{comment: Verse 1a}\n\n{comment: Verse 1b}\n\n{chorus}\n\n" +
                "{start_of_bridge: Bridge}\nLeft out\n{end_of_bridge}",
            body(lyrics, order = "v1 c v1 e C"),
        )
    }

    @Test
    fun `an earlier chorus sung again is named and not recalled`() {
        val lyrics = verse("One", "c1") + verse("Two", "c2")

        assertEquals(listOf("{comment: Chorus 1}", "{chorus}"), body(lyrics, order = "c1 c2 c1 c2").split("\n\n").drop(2))
    }

    @Test
    fun `every language is kept and follows the first one whole`() {
        val lyrics = verse("Eins", "v1", " lang=\"de\"") + verse("Ains", "v1", " lang=\"de\" translit=\"en\"") + verse("One", "v1", " lang=\"en-US\"") +
            verse("Zwei", "v2", " lang=\"de\"") + verse("Two", "v2")
        val text = OpenLyricsSong.read(song(lyrics, "<titles><title lang=\"en\">River</title><title lang=\"de\">Fluss</title></titles>"), "x")!!

        assertEquals("Fluss", ChordProParser.parseMetadata(text).title)
        assertEquals(
            listOf(
                "{start_of_verse: Verse 1}", "Eins", "{start_of_verse: Verse 2}", "Zwei", "{start_of_verse: Verse 1 (de, en)}", "Ains",
                "{start_of_verse: Verse 1 (en)}", "One", "{start_of_verse: Verse 2 (en)}", "Two",
            ),
            text.lines().filter { it.isNotBlank() && !it.startsWith("{title") && !it.startsWith("{end") },
        )
    }

    @Test
    fun `a transposition moves the chords and the key`() {
        val text = OpenLyricsSong.read(song(verse("<chord root=\"G\" bass=\"B\"/>Down"), "<key>G</key><transposition>2</transposition>"), "x")!!

        assertTrue("{key: A}" in text, text)
        assertTrue("[A/C#]Down" in text, text)
    }

    @Test
    fun `every structure of the format is a chord of the same notes`() {
        val semitones = mapOf(
            "2" to 2, "m3" to 3, "3" to 4, "4" to 5, "d5" to 6, "5" to 7, "a5" to 8, "m6" to 8, "6" to 9, "d7" to 9, "m7" to 10, "7" to 11,
            "m9" to 1, "9" to 2, "m10" to 3, "11" to 5, "a11" to 6, "13" to 9,
        )
        val different = STRUCTURES.filter { structure ->
            val chord = ChordProChords.parse(OpenLyricsChords.nameOf(XmlElement("chord", mapOf("root" to "C", "structure" to structure)))!!)
            // An eleventh and a thirteenth are read as charts play them, without some of the notes under them.
            val isWhole = structure.split('-').none { it == "11" || it == "a11" || it == "13" }
            val expected = (structure.split('-').map(semitones::getValue) + 0).toSet()
            chord == null || chord.root != 0 || if (isWhole) chord.intervals.toSet() != expected else !expected.containsAll(chord.intervals)
        }

        assertEquals(emptyList(), different.map { it to OpenLyricsChords.nameOf(XmlElement("chord", mapOf("root" to "C", "structure" to it))) })
    }

    @Test
    fun `short codes and suffixes and theoretical roots are names a chart has`() {
        fun name(root: String, structure: String) = OpenLyricsChords.nameOf(XmlElement("chord", mapOf("root" to root, "structure" to structure)))

        assertEquals("Cm7b5", name("C", "halfdim7"))
        assertEquals("Csus4", name("C", "sus4"))
        assertEquals("C(b6)", name("C", "maj6b"))
        assertEquals("Cm7", name("C", "m7"))
        assertEquals("Gm", name("Fx", "min"))
        assertNull(OpenLyricsChords.nameOf(XmlElement("chord", emptyMap())))
    }

    @Test
    fun `only an OpenLyrics document is one and a damaged one cannot be read`() {
        assertTrue(OpenLyricsSong.isSong(song(verse("La"))))
        assertFalse(OpenLyricsSong.isSong("<song><title>Riverlight</title><lyrics>[V1]\n La</lyrics></song>"))
        assertNotNull(OpenLyricsSong.read(song(verse("La")), "x"))
        assertNull(OpenLyricsSong.read(song(verse("La")).dropLast(9), "x"))
        assertNull(OpenLyricsSong.read(song(verse("&undeclared;")), "x"))
        assertNull(OpenLyricsSong.read("<song xmlns=\"http://openlyrics.info/namespace/2009/song\"/>", "x"))
    }

    private companion object {
        /** The formulas the format's schema lists, but for the diminished eleventh, whose eleventh is a major third. */
        val STRUCTURES = listOf(
            "5", "3-5", "m3-5", "3-a5", "m3-d5", "3-5-m7", "3-5-7", "m3-5-m7", "m3-d5-d7", "m3-d5-m7", "m3-5-7", "3-a5-7",
            "3-d5-m7", "3-a5-m7", "m3-d5-7", "3-d5-7", "3-5-6", "3-5-m6", "m3-5-6", "m3-5-m6", "3-5-m7-9", "3-5-m7-m9",
            "3-5-7-9", "m3-5-m7-9", "m3-5-7-9", "3-a5-7-9", "3-a5-m7-9", "m3-d5-m7-9", "m3-d5-m7-m9", "m3-d5-d7-9",
            "m3-d5-d7-m9", "3-5-m7-m10", "3-5-m7-9-11", "3-5-7-9-11", "m3-5-m7-9-11", "m3-5-7-9-11", "3-5-m7-9-a11",
            "3-5-7-9-a11", "m3-5-m7-9-a11", "m3-5-7-9-a11", "3-a5-7-9-11", "3-a5-m7-9-11", "m3-d5-m7-m9-11",
            "3-5-m7-9-11-13", "3-5-7-9-11-13", "m3-5-m7-9-11-13", "m3-5-7-9-11-13", "3-5-m7-9-a11-13", "3-5-7-9-a11-13",
            "m3-5-m7-9-a11-13", "m3-5-7-9-a11-13", "3-a5-7-9-11-13", "3-a5-m7-9-11-13", "m3-d5-m7-m9-11-13", "4-5", "2-5",
            "3-5-m7-13", "3-5-6-9", "3-5-9", "m3-5-9", "3-a5-9", "4-5-6", "2-5-6", "4-5-m6", "2-5-m6", "4-5-m7", "2-5-m7",
            "4-5-7", "2-5-7", "4-a5-7", "2-a5-7", "4-d5-m7", "2-d5-m7", "4-d5-d7", "2-d5-d7", "4-d5-7", "2-d5-7",
            "4-5-m7-13", "2-5-m7-13", "4-5-m7-9", "4-5-m7-m9", "4-5-7-9", "4-a5-7-9", "4-a5-m7-9",
        )
    }
}
