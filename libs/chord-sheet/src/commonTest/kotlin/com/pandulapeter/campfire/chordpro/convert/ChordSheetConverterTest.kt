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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProLiteralText
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.testing.assertTakesLessThan
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.TimeSource

class ChordSheetConverterTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    @Test
    fun `preserves ChordPro including collections and line endings`() {
        for (text in listOf("\ufeff{title: Song}\r\n[A]Hello\r\n{new_song}\r\n{title: Other}\r\n", "[G]Hello\r\n[C]world", "{t: Title}\n")) {
            assertEquals(text, convert(text))
        }
    }

    @Test
    fun `chords against their syllables or a directive make ChordPro and a chord sheet or prose does not`() {
        assertTrue(ChordSheetConverter.isChordPro("[Am]There is a [C]house"))
        assertTrue(ChordSheetConverter.isChordPro("Words\n{comment: Slowly}\nMore words"))
        assertTrue(ChordSheetConverter.isChordPro("{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0\"}\nJust some words"))
        assertFalse(ChordSheetConverter.isChordPro("G        C\nPaper boat on the river"))
        assertFalse(ChordSheetConverter.isChordPro("[Verse 1]\nPaper boat on the river"))
        assertFalse(ChordSheetConverter.isChordPro("Just some words\nand more words"))
    }

    @Test
    fun `a heading the parser does not know still ends the lyrics before it`() {
        val result = convert("Hello\nworld\nInterlude\nC   G")

        assertTrue("world\n\n{comment: Interlude}" in result, result)
        val comment = ChordProParser.parse(ChordProPrettifier.prettify(result)).blocks
            .filterIsInstance<ChordProBlock.Comment>()
            .single { it.text == "Interlude" }
        assertEquals(CommentPlacement.BETWEEN_SECTIONS, comment.placement)
    }

    @Test
    fun `merges and snaps chords without changing their order`() {
        assertEquals("[Am]Hello [C]world\n", convert("Am     C\nHello world"))
        assertEquals("[Am]Hello [C]world\n", convert(" Am  C\nHello world"))
        assertEquals("[Am]Hel[C]lo world\n", convert("Am C\nHello world"))
        assertEquals("[Am]Hello [C]\n", convert("Am            C\nHello"))
    }

    @Test
    fun `no chord over a lyric is kept where it stands - unlike a bar line`() {
        assertEquals("[N.C.]Stop right [G]there and [D]go\n", convert("N.C.       G         D\nStop right there and go"))
        assertEquals("[Am]Hello [NC]world [G]again\n", convert("Am  |  NC    G\nHello world again"))
    }

    @Test
    fun `a row of jazz spellings is a row of chords`() {
        assertEquals("[Cma7]Hello [Am7]big [Dh7]wide [G7]world\n", convert("Cma7  Am7 Dh7  G7\nHello big wide world"))
        assertEquals("Ch1 A\nHello world\n", convert("Ch1 A\nHello world"))
    }

    @Test
    fun `one chord is ambiguous until another line makes the context clear`() {
        assertEquals("A\nlong time ago\n", convert("A\nlong time ago"))
        assertEquals("A long time ago\nAm I\n", convert("A long time ago\nAm I"))
        assertEquals("[Am] [F]\n\n[A]long time ago\n", convert("Am F\n\nA\nlong time ago"))
        // Latin chords, which the import brings into the standard notation afterwards.
        assertEquals("[Lam]1 4 [Re]5 [Mi]\n", convert("Lam Re Mi\n1 4 5"))
    }

    @Test
    fun `a row of bare Latin notes is a lyric unless the sheet is Latin`() {
        assertEquals("La La La\nque bonita\n", convert("La La La\nque bonita"))
        assertEquals("[Am]Hel[C]lo world\nLa La La\nque bonita\n", convert("Am C\nHello world\nLa La La\nque bonita"))
        assertEquals("[Do]can[Sol]ta [Lam]\n[La]que [La]bo[La]nita\n", convert("Do Sol Lam\ncanta\nLa La La\nque bonita"))
        // Chords set over the syllables they fall on stand apart, which a sung line never does.
        assertEquals("[Do]Cielito li[Fa]ndo, de la [Sol]sierra\n", convert("Do        Fa        Sol\nCielito lindo, de la sierra"))
    }

    @Test
    fun `recognizes German and lowercase chords and keeps furniture`() {
        assertEquals("[am] [H7] | % x2 N.C.\n", convert("am H7 | % x2 N.C."))
        assertEquals("{start_of_grid}\n| Am F | C G |\n{end_of_grid}\n", convert("|Am F|C G|"))
        assertFalse(ChordSheetConverter.isChordLine("Am I"))
        assertTrue(ChordSheetConverter.isChordLine("F\u266fm B\u266d"))
        assertEquals("[F#m] [Bb]\n", convert("F\u266fm B\u266d"))
        assertEquals("Tak [a]bardzo bardzo [C]kocham ci\u0119\n", convert("    a             C\nTak bardzo bardzo kocham ci\u0119"))
    }

    @Test
    fun `the ChordPro program’s text export is read as the chord sheet it is`() {
        val text = "-- Title: Oh! Susanna\n\n-- Start of verse\n  G          D\nI come from Alabama\n-- End of verse\n\n" +
            "-- Start of chorus\nC          G\nOh, Susanna\n-- End of chorus\n\n{chorus}"
        val result = convert(text)
        assertTrue(result.startsWith("{title: Oh! Susanna}\n"), result)
        assertTrue(result.contains("{start_of_verse"), result)
        assertTrue(result.contains("I [G]come from [D]Alabama"), result)
        assertTrue(result.contains("{start_of_chorus"), result)
        assertTrue(result.trimEnd().endsWith("{chorus}"), result)
        assertFalse(result.contains("--"), result)
    }

    @Test
    fun `sections metadata and recalls become directives`() {
        val text = "Capo: 3rd fret\nHangnem: G\n120 BPM\nTime: 4/4\nEl\u0151ad\u00f3: Someone\n\u00a9 1900\nVerse 2:\nAm C\nHello world\n[Refr\u00e9n]\nAm F\nSing along\n\nRef."
        val result = convert(text)
        assertTrue(result.contains("{capo: 3}\n{key: G}\n{tempo: 120}\n{time: 4/4}\n{artist: Someone}\n{copyright: 1900}"))
        assertTrue(result.contains("{start_of_verse: Verse 2}"))
        assertTrue(result.contains("{end_of_verse}\n{start_of_chorus: Refr\u00e9n}"))
        assertTrue(result.endsWith("{end_of_chorus}\n{chorus}\n"))
        assertEquals("{comment: Intro}\n[Am] [F] [C] [G]\n", convert("Intro: Am F C G"))
    }

    @Test
    fun `a later tempo or time is a change written in place`() {
        val text = "Tempo: 120\nTime: 4/4\nVerse 1\nAm C\nHello world\n" + "Am C\nla la\n".repeat(8) + "Tempo: 90   Time: 3/4\nChorus\nAm F\nSing along"
        val result = convert(text)
        assertTrue(result.startsWith("{tempo: 120}\n{time: 4/4}\n"), result)
        assertTrue(result.contains("{end_of_verse}\n{tempo: 90}\n{time: 3/4}\n{start_of_chorus: Chorus}"), result)
        val song = ChordProParser.parse(result)
        assertEquals(listOf(ChordProBlock.Timing("90", "3/4")), song.blocks.filterIsInstance<ChordProBlock.Timing>())
        assertFalse(convert("Verse 1\nAm C\nHello world\n" + "Am C\nla la\n".repeat(8) + "Time: after time\nAm C\nla la").contains("{time"))
    }

    @Test
    fun `the row campfires PDF heads a song with is read as its values`() {
        val text = "Shapes\nSomeone\nKey: B   Transposition: +2   Capo: 2   Tempo: 96 BPM   Time: 3/4\nVerse 1\nB E\nHello world"
        val result = convert(text)
        assertTrue(result.contains("{key: B}\n{capo: 2}\n{tempo: 96}\n{time: 3/4}\n"), result)
        assertFalse(result.contains("Transposition"), result)
        assertTrue(convert("Hangnem: B   Transzpon\u00e1l\u00e1s: -3   Temp\u00f3: 96 BPM   \u00dctemmutat\u00f3: 3/4\nVerse 1\nB E\nHello world")
            .startsWith("{key: B}\n{tempo: 96}\n{time: 3/4}\n"))
        // Further down only a change of tempo or time is a row of values; a key there is not the song's.
        assertFalse(convert("Verse 1\nAm C\nHello world\n" + "Am C\nla la\n".repeat(8) + "Key: A   Capo: 2\nAm C\nla la").contains("{key"))
    }

    @Test
    fun `a header row is read whole where some of its labels have no colon`() {
        val body = "Verse 1\nG D\nHello world"
        for (row in listOf("Capo 2      Key: G   tempo 92", "Capo 2   Key G   Tempo 92 BPM", "Key: G\tCapo 2\tTempo: 92")) {
            val result = convert("The Crooked Ferry\n\n$row\n\n$body")
            for (value in listOf("{key: G}", "{capo: 2}", "{tempo: 92}")) assertTrue(value in result, "$row gave $result")
        }
        // A line with no gap between its values is read as a summary of them, not as the first one alone.
        val summary = convert("The Crooked Ferry\n\nCapo 3, 120 bpm, 3/4\n\n$body")
        for (value in listOf("{capo: 3}", "{tempo: 120}", "{time: 3/4}")) assertTrue(value in summary, summary)
        // Sung words that open as a label does are no value of its field.
        assertTrue("Time after time   Key of my heart" in convert("The Crooked Ferry\n\nTime after time   Key of my heart\n\n$body"))
    }

    @Test
    fun `the row campfires PDF heads a song with is read in every language the app prints it in`() {
        // The labels as each language's strings.xml has them: key, transposition, capo, tempo, and time.
        val languages = listOf(
            listOf("Key", "Transposition", "Capo", "Tempo", "Time"),
            listOf("Hangnem", "Transzpon\u00e1l\u00e1s", "Capo", "Temp\u00f3", "\u00dctemmutat\u00f3"),
            listOf("Tonalitate", "Transpunere", "Capodastru", "Tempo", "M\u0103sur\u0103"),
            listOf("Tonart", "Transposition", "Kapodaster", "Tempo", "Taktart"),
            listOf("Tonalidad", "Transposici\u00f3n", "Capo", "Tempo", "Comp\u00e1s"),
            listOf("Tonalit\u00e9", "Transposition", "Capo", "Tempo", "Mesure"),
            listOf("Tonalit\u00e0", "Trasposizione", "Capotasto", "Tempo", "Metro"),
            listOf(
                "\u05d8\u05d5\u05e0\u05dc\u05d9\u05d5\u05ea",
                "\u05d8\u05e8\u05e0\u05e1\u05e4\u05d5\u05d6\u05d9\u05e6\u05d9\u05d4",
                "\u05e7\u05d0\u05e4\u05d5",
                "\u05d8\u05de\u05e4\u05d5",
                "\u05de\u05e9\u05e7\u05dc",
            ),
        )
        for (labels in languages) {
            val separator = if (labels[0] == "Tonalit\u00e9") " : " else ": "
            val values = listOf("F#m", "+2", "2", "96 BPM", "3/4")
            val row = labels.zip(values) { label, value -> "$label$separator$value" }.joinToString("   ")
            val result = convert("Song\nSomeone\n$row\nVerse 1\nEm C\nHello world")
            assertTrue(result.contains("{key: F#m}\n{capo: 2}\n{tempo: 96}\n{time: 3/4}\n"), result)
            assertTrue(labels.none { result.contains(it) }, result)
        }
    }

    @Test
    fun `a capo marked as sounding is read as the capo chart it was printed from`() {
        val sounding = convert("Song\nSomeone\nKey: F#m   Capo: 2 (chords as they sound)\nVerse 1\nF#m   D\nHello world\n\ne|-0-----3-|\nB|-------1-|")
        assertTrue(sounding.contains("{key: Em}\n{capo: 2}\n"), sounding)
        assertTrue(sounding.contains("[Em]Hello [C]world"), sounding)
        assertTrue(sounding.contains("e|-0-----3-|\nB|-------1-|"), sounding)
        val shapes = convert("Song\nSomeone\nKey: F#m   Capo: 2 (Em shapes)\nVerse 1\nEm    C\nHello world")
        assertTrue(shapes.contains("{key: Em}\n{capo: 2}\n") && shapes.contains("[Em]Hello [C]world"), shapes)
        val other = convert("Song\nSomeone\nCapo: 2 (optional)\nVerse 1\nF#m   D\nHello world")
        assertTrue(other.contains("{capo: 2}\n") && other.contains("[F#m]Hello [D]world"), other)
        val overflowing = convert("Song\nSomeone\nCapo: 99999999999 (chords as they sound)\nVerse 1\nF#m   D\nHello world")
        assertTrue(overflowing.contains("[F#m]Hello [D]world"), overflowing)
    }

    @Test
    fun `a sounding capo is told in every language the app prints it in`() {
        // The capo labels and markers as each language's strings.xml has them.
        val languages = listOf(
            "Capo" to "chords as they sound",
            "Capo" to "hangz\u00f3 akkordok",
            "Capodastru" to "acorduri cum sun\u0103",
            "Kapodaster" to "klingende Akkorde",
            "Capo" to "acordes como suenan",
            "Capo" to "accords en son r\u00e9el",
            "Capotasto" to "accordi come suonano",
            "\u05e7\u05d0\u05e4\u05d5" to "\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd \u05e9\u05e0\u05e9\u05de\u05e2\u05d9\u05dd",
        )
        for ((label, marker) in languages) {
            val result = convert("Song\nSomeone\n$label: 2 ($marker)\nVerse 1\nF#m   D\nHello world")
            assertTrue(result.contains("{capo: 2}\n") && result.contains("[Em]Hello [C]world"), result)
        }
        val latin = convert("Song\nSomeone\nTonalidad: Fa#m   Capo: 2 (acordes como suenan)\nVerse 1\nFa#m  Re\nHello world")
        assertTrue(latin.contains("{key: Em}\n{capo: 2}\n") && latin.contains("[Em]Hello [C]world"), latin)
        val german = convert("Song\nSomeone\nKapodaster: 2 (klingende Akkorde)\nVerse 1\nH     E\nHello world")
        assertTrue(german.contains("{capo: 2}\n") && german.contains("[A]Hello [D]world"), german)
    }

    @Test
    fun `a capo marked with its shapes’ key makes that key the song’s in every language the app prints it in`() {
        // The capo labels and the shapes markers as each language's strings.xml has them.
        val languages = listOf(
            "Capo" to "Em shapes",
            "Capo" to "Em fog\u00e1sok",
            "Capodastru" to "pozi\u021bii de Em",
            "Kapodaster" to "Em-Griffe",
            "Capo" to "formas de Em",
            "Capo" to "doigt\u00e9s de Em",
            "Capotasto" to "diteggiature di Em",
            "\u05e7\u05d0\u05e4\u05d5" to "\u05e6\u05d5\u05e8\u05d5\u05ea Em",
        )
        for ((label, marker) in languages) {
            val result = convert("Song\nSomeone\nKey: F#m   $label: 2 ($marker)\nVerse 1\nEm    C\nHello world")
            assertTrue(result.contains("{key: Em}\n") && result.contains("{capo: 2}\n") && !result.contains("F#m"), result)
            assertTrue(result.contains("[Em]Hello [C]world"), result)
        }
        val latin = convert("Song\nSomeone\nTonalidad: Fa#m   Capo: 2 (formas de Mim)\nVerse 1\nMim   Do\nHello world")
        // The key comes back in the notation it is printed in, as a `Key:` value would.
        assertTrue(latin.contains("{key: Mim}\n{capo: 2}\n"), latin)
        val optional = convert("Song\nSomeone\nCapo: 2 (optional)\nVerse 1\nEm    C\nHello world")
        assertTrue(optional.contains("{capo: 2}\n") && !optional.contains("{key"), optional)
        val other = convert("Song\nSomeone\nKey: A\nCapo: 2 (G shapes)\nVerse 1\nG     C\nHello world")
        assertTrue(other.contains("{key: G}\n") && other.contains("{capo: 2}\n") && !other.contains("{key: A}"), other)
        val roman = convert("Song\nSomeone\nCapo: II (G shapes)\nVerse 1\nG     C\nHello world")
        assertTrue(!roman.contains("{capo") && !roman.contains("{key") && roman.contains("Capo: II (G shapes)"), roman)
        val german = convert("Song\nSomeone\nKapodaster: 2 (Em-Griffe)\nVerse 1\nEm    C\nHello world")
        assertTrue(german.contains("{key: Em}\n{capo: 2}\n"), german)
    }

    @Test
    fun `a time label that is an ordinary word is read only with a time signature`() {
        for (lyric in listOf("Metro dopo metro", "Mesure par mesure", "Metro: dopo metro", "Mesure : par mesure")) {
            val result = convert("Song\nSomeone\n$lyric\nVerse 1\nEm C\nHello world")
            assertFalse(result.contains("{time"), result)
            assertTrue(result.contains(lyric), result)
        }
        assertTrue(convert("Song\nSomeone\nM\u0103sur\u0103: 3/4\nVerse 1\nEm C\nHello world").contains("{time: 3/4}"))
    }

    @Test
    fun `heading decoration is left out of section names`() {
        val result = convert("[Verse 1]\nC   G\nHello world\n\n[Intro]\nC G\n\n[Chorus]\nAm F\nLa la")
        assertTrue(result.contains("{start_of_verse: Verse 1}"))
        assertTrue(result.contains("{comment: Intro}"))
        assertTrue(result.contains("{start_of_chorus: Chorus}"))
        assertEquals(convert("Verse 1\nC G\nHello world"), convert("Verse 1:\nC G\nHello world"))
        assertEquals(convert("Chorus\nAm F\nLa la"), convert("(Chorus)\nAm F\nLa la"))
        assertEquals("{start_of_verse: Verse 1}\nHello world\n{end_of_verse}\n", convert("Verse 1\nHello world"))
    }

    @Test
    fun `lyrics that start like a label stay lyrics`() {
        assertEquals("[Am]By the [C]rivers of Babylon\n", convert("Am     C\nBy the rivers of Babylon"))
        assertEquals("[Am]Time after [C]time\n", convert("Am         C\nTime after time"))
        assertEquals("[Am]Key to my [C]heart\n", convert("Am         C\nKey to my heart"))
        assertTrue(convert("Capo 2\nKey G\nTime 4/4\nAm C\nHello world").startsWith("{capo: 2}\n{key: G}\n{time: 4/4}\n"))
        assertTrue(convert("By: Someone\nAm C\nHello world").startsWith("{artist: Someone}\n"))
    }

    @Test
    fun `a band label names the artist`() {
        assertEquals(
            "{title: Landslide}\n{artist: Fleetwood Mac}\n\n[Am]Hello [C]world\n",
            convert("Song: Landslide\nBand: Fleetwood Mac\n\nAm     C\nHello world"),
        )
    }

    @Test
    fun `a first line ending in a colon labels the page rather than titling the song`() {
        val result = convert(
            "Various Positions:\nHallelujah\n\nwritten by Leonard Cohen\n\nIntro: C.. ...|G.. ...|\n\n" +
                "          C                 Am\nNow I've heard there was a secret chord",
        )
        assertFalse(result.contains("{title: Various Positions:}"), result)
        assertFalse(result.contains("{artist: Hallelujah}"), result)
    }

    @Test
    fun `a header labelled with semicolons names the song and its album and the year its credit ends in and each once`() {
        assertEquals(
            "{artist: Someone}\n{title: Hello}\n{album: Best of}\n{year: 1972}\n\n[Am]Hello [C]world\n",
            convert("Artist; Someone\nSong; Hello\nAlbum; Best of\nWords & music by Someone 1972\n\nAm     C\nHello world"),
        )
        assertTrue(convert("Title: Hello\nBy: Someone\nAm     C\nHello world").startsWith("{title: Hello}\n{artist: Someone}\n\n"))
    }

    @Test
    fun `an artist label keeps a name ending in a number whole and takes a year off only after a comma`() {
        val band = convert("Artist: The 1975\nTitle: Somebody Else\n\nAm     C\nHello world")
        assertTrue(band.startsWith("{artist: The 1975}"), band)
        assertFalse("{year:" in band, band)
        val hungarian = convert("El\u0151ad\u00f3: Valaki 1972\nTitle: Hello\n\nAm     C\nHello world")
        assertTrue("{artist: Valaki 1972}" in hungarian, hungarian)
        assertFalse("{year:" in hungarian, hungarian)
        val comma = convert("Artist: David Bowie, 1972\nTitle: Hello\n\nAm     C\nHello world")
        assertTrue("{artist: David Bowie}" in comma && "{year: 1972}" in comma, comma)
        val credit = convert("Title: Hello\nBy: Someone 1972\n\nAm     C\nHello world")
        assertTrue("{artist: Someone}" in credit && "{year: 1972}" in credit, credit)
    }

    @Test
    fun `a repeat sign glued to a chord is a mark of its own and a double bar line stays one`() {
        val intro = convert("Intro\n\n||:Am |    | C    :||\n\nVerse 1\nAm   C\nHello world")
        assertTrue("\n{start_of_grid}\n|: Am | | C :|\n{end_of_grid}\n" in intro, intro)
        val outro = convert("Verse 1\nAm   C\nHello world\n\nOutro\n\nAm | F ||")
        assertTrue("\n[Am] | [F] ||\n" in outro, outro)
    }

    @Test
    fun `a lyric indented under its first chord starts at that chord`() {
        assertEquals("[Am]Hello [C]world\n", convert("Am     C\n  Hello world"))
        assertEquals("[Am]\"Let the [C]children\n", convert("Am         C\n   \"Let the children"))
        // Laid out in glyphs, the indent has positions of its own, and two chords played before the words keep it.
        fun glyphs(text: String) = ChordSheet.Line(text.mapIndexed { index, character -> span(character.toString(), index * 6.0, index * 6.0 + 6.0) })
        val sheet = ChordSheet(listOf(ChordSheet.Page(listOf(glyphs("Am    C"), glyphs("          Hello world")))))
        assertEquals("[Am]      [C]    Hello world\n", ChordSheetConverter.convert(sheet).single())
    }

    @Test
    fun `chord shapes listed one a line become definitions - a chord listed with and without a star its plain shape`() {
        val result = convert(
            "Am C\nHello world\n\nBb(#11)/A = x03330\nC: x32010\nD7 (x-x-0-2-1-2)\nF 2 0 1 0\nBb  = 688766\nBb* = 013331\nDm 2010\nLove 202000",
        )
        assertTrue(
            result.startsWith(
                "{define: Bb(#11)/A base-fret 1 frets x 0 3 3 3 0}\n{define: C base-fret 1 frets x 3 2 0 1 0}\n" +
                    "{define: D7 base-fret 1 frets x x 0 2 1 2}\n{define: F base-fret 1 frets 2 0 1 0}\n" +
                    "{define: Bb base-fret 6 frets 1 3 3 2 1 1}\n\n",
            ),
            result,
        )
        // Every other line of the list became a definition, so the starred shape, which no name can define, goes with it.
        assertTrue(result.endsWith("lo world\n\nDm 2010\nLove 202000\n"), result)
        assertTrue(convert("Am C\nHello world\n\nEm* = 022000").startsWith("{define: Em base-fret 1 frets 0 2 2 0 0 0}\n"))
        assertTrue(convert("Am C\nHello world\n\nBb  = 688766\nBb = 013331").endsWith("lo world\n\nBb  = 688766\nBb = 013331\n"))
    }

    @Test
    fun `a list of shapes that all became definitions loses its label - one with a line left over keeps its starred shape`() {
        val listed = convert("Am C\nHello world\n\nChords used:\nC:     x32010\nG/B:   x20033\nG/B*:  x20030\nAm7:   x02010")
        assertEquals(
            "{define: C base-fret 1 frets x 3 2 0 1 0}\n{define: G/B base-fret 1 frets x 2 0 0 3 3}\n" +
                "{define: Am7 base-fret 1 frets x 0 2 0 1 0}\n\n[Am]Hel[C]lo world\n",
            listed,
        )
        val leftOver = convert("Am C\nHello world\n\nChords used:\nG/B:   x20033\nG/B*:  x20030\nG/B:   x20003")
        assertTrue(leftOver.endsWith("Chords used:\nG/B:   x20033\nG/B*:  x20030\nG/B:   x20003\n"), leftOver)
    }

    @Test
    fun `ChordPro with few chords or only recalls is still ChordPro`() {
        val sparse = "Verse one\nno chords here\n[G]Only this line\nhas a chord\nand that is all\n"
        assertEquals(sparse, convert(sparse))
        val recall = "First [G] line\nsecond line\nthird line\n{chorus}\n"
        assertEquals(recall, convert(recall))
        assertEquals("A footnote (C) here\nand more\nand more\n", convert("A footnote [C] here\nand more\nand more"))
    }

    @Test
    fun `a long line opening a parenthesis it never closes is read in linear time`() {
        assertTakesTimeInProportion(wholeSize = 300_000, inputOf = { "(" + "a".repeat(it) + "\ne|---0---|\nB|---1---|" }) { convert(it) }
    }

    @Test
    fun `a long run of single chords is read in linear time`() {
        assertTakesTimeInProportion(wholeSize = 32_768, inputOf = { "Am C\n" + "Am\n".repeat(it) }) { convert(it) }
    }

    @Test
    fun `single chords each a blank line apart are read in linear time`() {
        assertTakesTimeInProportion(wholeSize = 8_192, inputOf = { "Am C\n" + "Am\n\n".repeat(it) }) { convert(it) }
    }

    @Test
    fun `unclosed brackets are escaped in linear time`() {
        assertTakesTimeInProportion(wholeSize = 100_000, inputOf = { "[".repeat(it) + "\nhello world" }) { convert(it) }
        assertEquals("(".repeat(100_000) + "\nhello world\n", convert("[".repeat(100_000) + "\nhello world"))
        assertEquals("(a b (C)x\nplain words\nmore words\n", convert("[a b [C]x\nplain words\nmore words"))
    }

    @Test
    fun `seeded sheets keep their chord placement`() {
        val expected = listOf(
            "[D7]today [C]He[Am]llo si[D7]ng [F]sin[G]g wor[C]ld [C]to[Am]day Hello sing Hello\n",
            "[C]Hel[G]lo [D7]today [Am]He[G]llo [Am]sing today sing\n",
            "[G]Hell[G]o [C]worl[G]d [F]sing [D7]today world today\n",
            "[C]sing [C]world\n", "[F]world [C]Hello\n", "[F]sing [C]sin[F]g tod[F]ay sing\n",
            "[Am]sin[C]g [D7]sing [D7]world [Am]Hello [G][D7]Hello [C]si[F]ng sing sing Hello\n",
            "[C]He[Am]llo [F]sing [Am]worl[F]d [Am]sing world Hello\n",
            "[G]toda[C]y [C]worl[C]d [C]today [F]sing [C]wor[G]ld [C]today today world Hello\n",
            "[G]to[D7]day si[Am]ng [G]sin[G]g Hello sing\n",
            "[C]to[D7]day [G]Hell[D7]o [F]wor[D7]ld [C]sing sing Hello today\n",
            "[C]Hel[Am]lo [G]to[D7]day [Am]worl[F]d sin[D7]g sing Hello today\n",
        )
        val random = Random(7)
        repeat(12) { index ->
            val count = random.nextInt(2, 10)
            val chords = List(count) { listOf("Am", "C", "G", "F", "D7")[random.nextInt(5)] + " ".repeat(random.nextInt(1, 5)) }.joinToString("")
            val lyrics = List(count) { listOf("Hello", "world", "sing", "today")[random.nextInt(4)] }.joinToString(" ")
            assertEquals(expected[index], convert("$chords\n$lyrics"))
        }
        val chords = ChordSheet.Line(listOf(span("Am", 0.0, 10.0), span("C", 20.0, 25.0)))
        val lyrics = ChordSheet.Line(listOf(span("Hello", 0.0, 25.0), span("world", 10.0, 35.0), span("today", 5.0, 30.0)))
        assertEquals("[Am]Helloworldtod[C]ay\n", ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(chords, lyrics))))).single())
    }

    @Test
    fun `long chord rows and inline runs convert in time in proportion to their length`() {
        // A chord that looks back over the line before it for a word it is glued to reads the line again at every chord.
        fun rows(chords: Int) = "C  ".repeat(chords) + "\n" + "la ".repeat(chords).trimEnd()
        fun inline(chords: Int) = "(C)la ".repeat(chords).trimEnd()
        assertTakesTimeInProportion(wholeSize = 30_000, inputOf = ::rows) { convert(it) }
        assertTakesTimeInProportion(wholeSize = 60_000, inputOf = ::inline) { convert(it) }
        assertEquals("[C]la ".repeat(30_000).trimEnd() + "\n", convert(rows(30_000)))
        assertEquals("[C]la ".repeat(60_000).trimEnd() + "\n", convert(inline(60_000)))
    }

    @Test
    fun `a text of tens of thousands of lines takes time in proportion to its length`() {
        // Compared with a quarter of itself rather than a sixty-fourth: a step that goes quadratic only outgrows the
        // converter's own per-line work at this length.
        val verse = "[Verse]\nC     G\nhello world\n\n"
        assertTakesLessThan(times = 7, baseline = verse.repeat(QUARTER_LENGTH), input = verse.repeat(QUARTER_LENGTH * 4)) { text ->
            assertEquals(text.length / verse.length, convert(text).lines().count { it == "[C]hello [G]world" })
        }
    }

    @Test
    fun `chords never split supplementary characters`() {
        // An emoji takes two columns, and a chord over either is the emoji's.
        assertEquals("[C]Hel[G]😀lo wor\n", convert("C   G\nHel😀lo wor"))
        assertEquals("[C]Hel😀[G]lo wor\n", convert("C    G\nHel😀lo wor"))
        assertEquals("[Am]x😀[G]hello\n", convert("Am G\nx😀hello"))
        assertEquals("[C]😀hello[G]😀\n", convert("C       G\n😀hello😀"))
        assertEquals("[C]😀hello😀 [G]\n", convert("C        G\n😀hello😀"))
        for (text in listOf("C   G\nHel😀lo wor", "C G\n😀hello😀", "C      G\n😀hello😀")) {
            val result = convert(text)
            for (index in result.indices) {
                if (result[index].isHighSurrogate()) assertTrue(result.getOrNull(index + 1)?.isLowSurrogate() == true)
                if (result[index].isLowSurrogate()) assertTrue(result.getOrNull(index - 1)?.isHighSurrogate() == true)
            }
        }
    }

    @Test
    fun `soft line breaks part lines`() {
        for (lineBreak in listOf("\u000B", "\u0085", "\u2028", "\u2029")) {
            assertEquals("[C]Hello [G]world\n", convert("C     G${lineBreak}Hello world"))
            assertEquals("[Am]Hello [C]world", ChordSheetConverter.convertFragment("Am     C${lineBreak}Hello world"))
        }
    }

    @Test
    fun `an ideographic space in a chord row is two columns`() {
        // G stands at column 1 + 5 × 2 = 11, over か, the sixth kana (columns 10 and 11).
        assertEquals("[C]あいうえお[G]かきく\n", convert("C\u3000\u3000\u3000\u3000\u3000G\nあいうえおかきく"))
    }

    @Test
    fun `extracted controls cannot hide chords but direction marks survive`() {
        // The override takes no column of a display, so G stands over the space before "world".
        assertEquals("[C]Hello [G]world x\n", convert("\u202eC    G\nHello world\u0007 x"))
        assertEquals("Hello   world next\n", convert("Hello\tworld\u00a0next"))
        assertEquals("שלום\u200f!\u200e\u061c\n", convert("שלום\u200f!\u200e\u061c"))
        assertEquals("Hello world\n", convert("\u0000Hello\u007f \u202aworld\u202c\u2066\u2069"))
    }

    @Test
    fun `a capitalized lone chord can end a headed section`() {
        assertEquals("{comment: Outro}\n[C]\n", convert("[Outro]\nC"))
        assertTrue(convert("[Verse 1]\nC   G\nHello\n\n[Outro]\nC").endsWith("{comment: Outro}\n[C]\n"))
        assertEquals("{comment: Intro}\n[C]\n", convert("Intro: C"))
        assertEquals("{start_of_verse: Verse 1}\nA\nday\n{end_of_verse}\n", convert("Verse 1\nA\nday"))
        assertEquals("{start_of_verse: Verse 1}\na\n{end_of_verse}\n", convert("Verse 1\na"))
    }

    @Test
    fun `a word as likely sung as a heading heads a section only where a chord row or a blank line or the end follows it`() {
        assertEquals("[Am]Hello [C]world\n\n{comment: Break}\n[Am]Other [C]words\n", convert("Am    C\nHello world\nBreak\nAm    C\nOther words"))
        assertEquals("[Am]Hello [C]world\n\n{comment: Break}\n\n[Am]Other [C]words\n", convert("Am    C\nHello world\nBreak\n\nAm    C\nOther words"))
        assertEquals("[Am]Hello [C]world\n\n{comment: Break}\n", convert("Am    C\nHello world\nBreak"))
        assertEquals("[Am]Hello [C]world\nBreak\nmy heart\n", convert("Am    C\nHello world\nBreak\nmy heart"))
        // A lone letter no chord row in the song shows to be a chord is a lyric, so the word over it is sung too.
        assertEquals("Hello\nBreak\nG\nthe end\n", convert("Hello\nBreak\nG\nthe end"))
    }

    @Test
    fun `a single chord under a heading is a row of its own only where a blank line or a heading or the end follows it`() {
        assertEquals("{start_of_verse: Verse 1}\n[C]\n\nHello\n{end_of_verse}\n", convert("[Verse 1]\nC\n\nHello"))
        assertEquals(
            "{start_of_verse: Verse 1}\n[C]\n{end_of_verse}\n{start_of_chorus: Chorus}\n[Am]Hello [C]world\n{end_of_chorus}\n",
            convert("[Verse 1]\nC\n[Chorus]\nAm    C\nHello world"),
        )
        assertEquals("{start_of_verse: Verse 1}\nC\nHello\n{end_of_verse}\n", convert("[Verse 1]\nC\nHello"))
    }

    @Test
    fun `single chords on lines of their own under a chord row or a heading are its last bars not a lyric`() {
        assertEquals("[Am] [Dm]\n[Dm]\n\n[C]Hello\n", convert("Am  Dm\nDm\n\nC\nHello"))
        assertEquals("{start_of_verse: Verse 1}\n[Dm] [Dm]\n\n[Dm] [Dm]\n{end_of_verse}\n", convert("[Verse 1]\nDm\nDm\n\nDm\nDm"))
    }

    @Test
    fun `a chord row is set over the lyric under it never over a chord row taken for a lyric`() {
        assertEquals("[Am]Hello [C]world\n[G]more words\n", convert("Am    C\nHello world\nG\nmore words"))
        assertEquals("[Am]Hello [C]world\nG\n\nmore\n", convert("Am    C\nHello world\nG\n\nmore"))
        assertEquals("[Am]Hello [C]world\nG\n", convert("Am    C\nHello world\nG"))
        // A sung word that is no heading here is a lyric to set a chord over.
        assertEquals("[Am]Hello [C]\n[G]Break\nmy heart\n", convert("Am    C\nHello\nG\nBreak\nmy heart"))
        // The names under a page's chord diagrams, one a line, are no chord row over a lyric.
        assertEquals("[Am]Hello [C]world\n\nF#\nF#m\n", convert("Am    C\nHello world\n\nF#\nF#m"))
    }

    @Test
    fun `a title is told by its type against the whole document’s body not against the page it opens`() {
        fun line(text: String, size: Double) = ChordSheet.Line(listOf(span(text, 0.0, text.length * size, size = size)))
        fun page(title: String, words: String) = ChordSheet.Page(listOf(line(title, 2.0)) + ChordSheet.ofPlainText("Am    C\n$words").pages.single().lines)
        fun contents(heading: String, entries: List<String>) = ChordSheet.Page(listOf(line(heading, 1.0)) + entries.map { line(it, 0.8) })
        val sheet = ChordSheet(
            listOf(
                contents("Contents", listOf("Alpha 2", "Beta 3", "Gamma 4")),
                contents("Contents by Number", listOf("1 Alpha", "3 Beta", "5 Gamma")),
                page("Alpha", "Hello world"),
                page("Beta", "Other words"),
                page("Gamma", "Last words"),
            ),
        )
        val result = ChordSheetConverter.convert(sheet)
        // The contents page splits the book and is no song of it.
        assertEquals(3, result.size, result.joinToString("{new_song}\n"))
        assertEquals(listOf("{title: Alpha}", "{title: Beta}", "{title: Gamma}"), result.map { it.lineSequence().first() })
    }

    @Test
    fun `a lyrics-only song singing two other songs’ titles in one line of its stanza is a song not the contents`() {
        val sheet = ChordSheet(
            listOf(
                titledPage("Amen", "Amen, amen\nSo let it be"),
                titledPage("Alleluia", "Alleluia, sing\nPraise to the Lord"),
                titledPage("Gloria", "Glory to God on high\nAnd peace to all on earth\nAlleluia, alleluia, amen\nWe sing forever more"),
            ),
        )
        val result = ChordSheetConverter.convert(sheet)
        assertEquals(listOf("Amen", "Alleluia", "Gloria"), result.map { it.lineSequence().first() }, result.joinToString("{new_song}\n"))
    }

    @Test
    fun `an index setting each song’s artist before its title is the contents`() {
        val index = ChordSheet.Page(ChordSheet.ofPlainText("Newton – Amazing Grace 2\nTraditional – Be Thou My Vision 3\nAnonymous – Gloria 4").pages.single().lines)
        val sheet = ChordSheet(
            listOf(
                index,
                titledPage("Amazing Grace", "How sweet the sound\nThat saved a wretch like me"),
                titledPage("Be Thou My Vision", "O Lord of my heart\nNaught be all else to me"),
                titledPage("Gloria", "Glory to God on high\nAnd peace to all on earth"),
            ),
        )
        val result = ChordSheetConverter.convert(sheet)
        assertEquals(listOf("Amazing Grace", "Be Thou My Vision", "Gloria"), result.map { it.lineSequence().first() }, result.joinToString("{new_song}\n"))
    }

    @Test
    fun `a lyrics-only book of thousands of songs takes time in proportion to its length`() {
        // Compared with a quarter of itself converted four times over, fastest of three, as the text of tens of thousands of
        // lines is: whether a part is the contents looks across every part's title, and a step that went quadratic in the
        // number of songs only outgrows the rest of the conversion at hundreds of them. Four times the songs take about 12
        // times as long as one quarter with that step, 4 to 6 times without it. The quarter is timed four times in a row so
        // both sides span as long a stretch: a busy CI runner gave the fastest of three single quarters a quiet moment the
        // whole book never had, and the ratio over 10.
        fun name(index: Int) = generateSequence(index) { (it / 26).takeIf { rest -> rest > 0 } }.map { 'a' + it % 26 }.joinToString("")
        fun timeOf(songs: Int) = ChordSheet(List(songs) { titledPage("Song ${name(it)}", "Sing along tonight\nUnder the evening light") }).let { sheet ->
            val started = TimeSource.Monotonic.markNow()
            val result = ChordSheetConverter.convert(sheet)
            started.elapsedNow().also { assertEquals(songs, result.size) }
        }
        timeOf(SONGBOOK_QUARTER)
        val runs = List(3) { List(4) { timeOf(SONGBOOK_QUARTER) }.reduce(Duration::plus) to timeOf(SONGBOOK_QUARTER * 4) }
        val quarters = runs.minOf { it.first }
        val whole = runs.minOf { it.second }
        assertTrue(whole < quarters * 2.5, "$whole for the whole book, $quarters for a quarter of it four times")
    }

    /** A page opening with [title] in a type twice the body's, so the split cuts a song there, over the lyrics [words]. */
    private fun titledPage(title: String, words: String) = ChordSheet.Page(
        listOf(ChordSheet.Line(listOf(span(title, 0.0, title.length * 2.0, size = 2.0)))) + ChordSheet.ofPlainText(words).pages.single().lines,
    )

    @Test
    fun `letter spacing does not split words`() {
        val spaced = ChordSheet.Line(listOf(span("T", 0.0, 6.7, 12.0), span("h", 7.7, 14.4, 12.0), span("i", 15.4, 18.4, 12.0), span("s", 19.4, 25.4, 12.0), span("i", 30.0, 33.0, 12.0), span("s", 34.0, 40.0, 12.0)))
        assertEquals("This is\n", ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(spaced))))).single())
    }

    @Test
    fun `a row of chords over a staff stays in the tab - its columns kept`() {
        assertEquals(
            "{start_of_tab}\nAm        C\ne|---0---|---3---|\nB|---1---|---1---|\n{end_of_tab}\n",
            convert("Am        C\ne|---0---|---3---|\nB|---1---|---1---|"),
        )
    }

    @Test
    fun `a staff naming its B string H is a tab - the chord row over it one of its lines`() {
        assertEquals(
            "{start_of_tab}\n   Am        C\ne |---0---|---3---|\nH |---1---|---1---|\nG |---0---|---0---|\n{end_of_tab}\n",
            convert("     Am        C\n  e |---0---|---3---|\n  H |---1---|---1---|\n  G |---0---|---0---|"),
        )
    }

    @Test
    fun `a staff whose string names are followed by dashes alone is a tab - its repeat count kept`() {
        val text = "Star Wars Main Theme\nJohn Williams\n\nINTRO\n" +
            "e---------------3---|\nB-----------3---1-0-|\nG-------0----------|   x2\nD-0-0-0------------|\n" +
            "A------------------|\nE------------------|"
        assertEquals(
            "{title: Star Wars Main Theme}\n{artist: John Williams}\n\n{start_of_intro: INTRO}\n{start_of_tab}\n" +
                "e---------------3---|\nB-----------3---1-0-|\nG-------0----------|   x2\nD-0-0-0------------|\n" +
                "A------------------|\nE------------------|\n{end_of_tab}\n{end_of_intro}\n",
            convert(text),
        )
    }

    @Test
    fun `a staff naming no string is a tab from three lines on`() {
        val staff = "|-----0---|\n|---1---1-|\n|---------|\n|-3-------|"
        assertEquals("{start_of_tab}\n$staff\n{end_of_tab}\n", convert(staff))
        assertTrue("{start_of_tab}" !in convert("|---------|---------|\n| Verse   | Am C    |\n|---------|---------|"))
    }

    @Test
    fun `a string tuned to C and the marks sites write on a staff keep it whole`() {
        val staff = "D|o--X--0==-|\nA|---X--[12]|\nF|---------o|\nC|-0-------o|"
        assertEquals("{start_of_tab}\n$staff\n{end_of_tab}\n", convert(staff))
    }

    @Test
    fun `a heading naming no section of its own opens one around the tab under it`() {
        val result = convert(
            "[Intro]\n\ne|---0---|---3---|\nB|---1---|---1---|\n\n" +
                "[Main Riff]\n\ne|---3---|---0---|\nB|---1---|---1---|\n\n[Verse]\nAm      C\nHello there friend",
        )
        assertTrue(
            "{start_of_intro: Intro}\n\n{start_of_tab}\ne|---0---|---3---|\nB|---1---|---1---|\n{end_of_tab}\n\n{end_of_intro}" in result &&
                "{start_of_riff: Main Riff}" in result && "{comment" !in result,
            result,
        )
    }

    @Test
    fun `a section a heading opened over a tab ends where the lyrics start`() {
        val result = convert("[Solo]\ne|---0---|\nB|---1---|\n\nAm      C\nHello there friend\n")
        assertTrue("{end_of_tab}\n{end_of_solo}\n\n[Am]Hello th[C]ere friend" in result, result)
    }

    @Test
    fun `a rule drawn under the last section ends it - the notes under it stay outside`() {
        val result = convert("[Chorus]\ne|---0---|\nB|---1---|\n\n*********\n\n|  h   Hammer-on\n|  p   Pull-off\n\n*********")
        assertTrue("{end_of_tab}\n{end_of_chorus}\n\n*********\n" in result && result.trimEnd().endsWith("*********"), result)
    }

    @Test
    fun `a staff’s harmonics and the playing marks under it stay in the tab`() {
        val result = convert("e|---0---|\nB|---3*--|\nG|--<12>-|\nPM-|   PM")
        assertEquals("{start_of_tab}\ne|---0---|\nB|---3*--|\nG|--<12>-|\nPM-|   PM\n{end_of_tab}\n", result)
    }

    @Test
    fun `a string with a note in its margin or in parentheses inside it stays in the staff`() {
        val text = "e|---0---|---3---|\nB|---1---|---1---|(repeat\nG|---0---|---0---|  5x)\nD|---2---|-0(let ring)|\n" +
            "A|-3-----|---------| repeat once\nE|-------|---------|"
        assertEquals("{start_of_tab}\n$text\n{end_of_tab}\n", convert(text))
        assertEquals("{start_of_tab}\ne|---3-2-0(let ring)|\nB|-0-------------|\n{end_of_tab}\n", convert("e|---3-2-0(let ring)|\nB|-0-------------|"))
    }

    @Test
    fun `a string with many notes in parentheses is read in linear time`() {
        val staff = "e|" + "-(x)".repeat(40) + "|\nB|" + "-(hp)".repeat(40) + "|"
        assertEquals("{start_of_tab}\n$staff\n{end_of_tab}\n", convert(staff))
        // Forty notes are a sixty-fourth of the whole: an engine trying both readings of every note on a line that fails
        // (JavaScript's has no atomic groups) never finishes even them.
        val margin = "| and a margin note far too long to be one"
        assertTakesTimeInProportion(wholeSize = 40 * 64, inputOf = { notes -> "e|" + "(x)".repeat(notes) + margin + "\nB|" + "(b)".repeat(notes) + margin }) {
            convert(it)
        }
    }

    @Test
    fun `a note in parentheses over a staff is a comment in the section the tab is played in`() {
        val staff = "e|---0---|---3---|\nB|---1---|---1---|"
        val result = convert("[Intro]\n$staff\n\n(let the last note ring)\n   C       G\n$staff\n\n[Verse]\nAm     C\nHello world")
        assertTrue(
            result.contains("{comment: (let the last note ring)}\n{start_of_tab}\n   C       G\n$staff\n{end_of_tab}\n\n{end_of_intro}"),
            result,
        )
        // Over a lyric, a line in parentheses is a backing vocal.
        assertTrue(convert("Am     C\nHello world\n(oh yeah)\nAm     C\nHello again").contains("(oh yeah)\n[Am]"))
    }

    @Test
    fun `chords written with dashes for their beats are not a tab`() {
        for (text in listOf("Intro\nA - - -\nE - - -", "Chorus\nE - x2\nA - x2", "A - 1 2 3 4\nB - 1 2 3 4", "A-\nE- x2")) {
            assertFalse(convert(text).contains("{start_of_tab}"), text)
        }
        // A string's name and its bar line start a staff: a lyric with a word in parentheses or after a bar is none.
        for (text in listOf("A love (so true)\nB|ut I know | the way home", "E-mail me (any time) - - -\nA-ha | take on me |")) {
            assertFalse(convert(text).contains("{start_of_tab}"), text)
        }
    }

    @Test
    fun `a staff writing its techniques in capitals between frets is one tab`() {
        val staff = "e|---------------|\nB|--3H5P3--5B7R5-|\nG|--------4S6----|\nD|---------------|"
        val result = convert("B           E\nHello there friend\n\n$staff")

        assertTrue("{start_of_tab}\n$staff\n{end_of_tab}" in result, result)
        assertTrue("[B]Hello there [E]friend" in result, result)
    }

    @Test
    fun `a row of chords between bars is never read as a staff by its capitals`() {
        val rows = listOf(
            "B | H | E\nE | A | H",
            "B|H|E|A\nH|E|B|H",
            "H7 | E | A |\nB | H | B | H",
            "Hm | G | D | A\nB|H7|Hm|E",
            "H  H7  Hm  E\nB  H  B  H",
            "B|3 Hold me |\nE|5 Pull me |",
        )
        for (text in rows) {
            assertFalse(convert(text).contains("{start_of_tab}"), text)
        }
    }

    @Test
    fun `tablature needs at least two staff lines`() {
        assertEquals("{start_of_tab}\ne|---0---|\nB|---1---|\n{end_of_tab}\n", convert("e|---0---|\nB|---1---|"))
        assertEquals("e|---0---|\n", convert("e|---0---|"))
    }

    @Test
    fun `a backslash marking a strum leaves a row of chords one - its chords over their columns`() {
        assertEquals(
            "[Am]Itt lakom, lá[C]tod: ez az a [F]ház\n[Am] [C] [F] [*x2]\n",
            convert("Am           C             F  \\\nItt lakom, látod: ez az a ház\nAm  C  F  \\  (x2)"),
        )
    }

    @Test
    fun `a repeat count whose parenthesis is never closed is a note of the row`() {
        assertEquals("[Am] [Em] [F] [C] [*x2]\n[Am] [C] [*x2]\n", convert("Am Em F C (x2\nAm  C  (x2)"))
        assertEquals("[Am7] [D7] [G7] [C] [*2x]\n", convert("Am7 D7 G7 C [2x]"))
    }

    @Test
    fun `a line before the song restating its title and artist is left out - a lyric naming them stays`() {
        val song = "\nAm      C\nItt lakom, látod: ez az a ház\nTankcsapda: Ez az a ház"
        val known = PageTitle("Ez az a ház", "Tankcsapda")
        assertEquals(
            "[Am]Itt lako[C]m, látod: ez az a ház\nTankcsapda: Ez az a ház\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText("Tankcsapda – ez az a HÁZ$song"), guessesTitle = false, knownTitle = known).single(),
        )
        assertEquals(
            "Another song - Tankcsapda\n[Am]Itt lako[C]m, látod: ez az a ház\nTankcsapda: Ez az a ház\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText("Another song - Tankcsapda$song"), guessesTitle = false, knownTitle = known).single(),
        )
        // A header naming both with nothing to tell which is which is restated by them in either order.
        assertEquals(
            "[Am]Itt lako[C]m, látod: ez az a ház\nTankcsapda: Ez az a ház\n",
            ChordSheetConverter.convert(ChordSheet.ofPlainText("Tankcsapda - Ez az a ház$song"), guessesTitle = false, knownTitle = PageTitle("Tankcsapda: Ez az a ház", null)).single(),
        )
    }

    @Test
    fun `two chords joined by one dash are two chords each over its column - other dashed words stay whole`() {
        assertEquals("[Em] [G] [D] [C] [Em] [G] [D] [C]\n", convert("Em-G  D-C  Em-G  D-C"))
        assertEquals(
            listOf(Token("Em", 0), Token("G", 3), Token("D", 6), Token("C", 8), Token("Am", 11), Token("C", 17)),
            ChordSheetChordWords.rowTokens("Em-G  D-C  Am----C"),
        )
        for (row in listOf("Em-Day D-Day", "Cm7-5 F", "A- E-")) assertEquals(row.split(' ').first(), ChordSheetChordWords.rowTokens(row).first().text)
    }

    @Test
    fun `parenthesized chords need a majority`() {
        assertEquals("[Am] Today [C] the day (repeat)\n", convert("(Am) Today (C) the day (repeat)"))
        assertEquals("(Am) Today (repeat)\n", convert("(Am) Today (repeat)"))
        assertEquals("(softly) hello\n", convert("(softly) hello"))
    }

    @Test
    fun `ordinary prose cannot accidentally become markup`() {
        assertEquals("\uff03 heading\n(unknown: value)\n(something) else\n", convert("# heading\n{unknown: value}\n[something] else"))
        assertEquals("office flower\nnext line\n", convert("o\ufb03ce \ufb02ower\u00ad\u200b\nnext\u00a0line"))
        assertEquals("hello\n\nworld\n", convert("hello\n\n\n\nworld\n"))
        assertEquals("\uff03 hello (yes)\n", ChordProLiteralText.escape("# hello [yes]\n"))
    }

    @Test
    fun `maps proportional spans and coincident chords to characters`() {
        val chords = ChordSheet.Line(listOf(span("Am", 100.0, 112.0), span("C", 115.0, 120.0), span("G", 115.0, 120.0)))
        val lyric = ChordSheet.Line(listOf(span("W", 100.0, 110.0), span("i", 110.0, 112.0), span("d", 112.0, 117.0), span("e", 117.0, 122.0)))
        assertEquals("[Am]Wi[C][G]de\n", ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(chords, lyric))))).single())
    }

    @Test
    fun `reads styled inline chords`() {
        val lyric = ChordSheet.Line(listOf(span("Today ", 0.0, 30.0), span("Am", 30.0, 40.0, bold = true), span(" we sing", 40.0, 80.0)))
        assertEquals("Today [Am] we sing\n", ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(lyric))))).single())
        val glyphs = ChordSheet.Line(listOf(span("Today ", 0.0, 30.0), span("A", 30.0, 35.0, bold = true), span("m", 35.0, 40.0, bold = true), span(" we sing", 40.0, 80.0)))
        assertEquals("Today [Am] we sing\n", ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(glyphs))))).single())
    }

    @Test
    fun `styled page titles split songbooks but continuation pages stay together`() {
        fun page(title: String?, words: String) = ChordSheet.Page(
            listOfNotNull(title?.let { ChordSheet.Line(listOf(span(it, 0.0, 100.0, size = 20.0)), isHeading = true) }) +
                ChordSheet.ofPlainText("Am C\n$words").pages.single().lines,
        )
        val sheet = ChordSheet(listOf(page("First", "First words"), page(null, "More words"), page("Second", "Other words")))
        val result = ChordSheetConverter.convert(sheet)
        assertEquals(2, result.size)
        assertTrue(result[0].startsWith("{title: First}"))
        assertTrue(result[0].contains("e words"))
        assertTrue(result[1].startsWith("{title: Second}"))
        assertEquals(result, ChordSheetConverter.convert(sheet))
    }

    @Test
    fun `a page opening with a bold chorus continues a song whose title is set larger`() {
        val title = ChordSheet.Line(listOf(span("Song", 0.0, 8.0, size = 2.0)))
        val sheet = ChordSheet(
            listOf(
                ChordSheet.Page(listOf(title) + ChordSheet.ofPlainText("Am    C\nHello world").pages.single().lines),
                ChordSheet.Page(bold(ChordSheet.ofPlainText("Sing the chorus\nAm    C\nSing it again").pages.single().lines)),
            ),
        )
        val result = ChordSheetConverter.convert(sheet).single()
        assertTrue(result.startsWith("{title: Song}"))
        assertTrue(result.contains("Sing the chorus"))
    }

    @Test
    fun `bold titles of the body’s size split a songbook but a page opening with a bold chorus does not`() {
        fun page(lead: String, words: String, isChorus: Boolean) = ChordSheet.Page(
            bold(ChordSheet.ofPlainText(lead).pages.single().lines) +
                ChordSheet.ofPlainText("Am    C\n$words").pages.single().lines.let { if (isChorus) bold(it) else it },
        )
        val sheet = ChordSheet(
            listOf(
                page("First", "First words", isChorus = false),
                page("Sing along", "Sing it again", isChorus = true),
                page("Second", "Other words", isChorus = false),
            ),
        )
        val result = ChordSheetConverter.convert(sheet)
        assertEquals(2, result.size)
        assertTrue(result[0].startsWith("{title: First}"))
        assertTrue(result[0].contains("Sing along"))
        assertTrue(result[1].startsWith("{title: Second}"))
    }

    @Test
    fun `a page repeating the song’s title continues the song and leaves the repetition out`() {
        fun sheet(header: ChordSheet.Line) = ChordSheet(
            listOf(
                ChordSheet.Page(
                    listOf(ChordSheet.Line(listOf(span("Let It Be", 0.0, 18.0, size = 2.0)))) +
                        ChordSheet.ofPlainText("Am    C\nHello world").pages.single().lines,
                ),
                ChordSheet.Page(listOf(header) + ChordSheet.ofPlainText("G     F\nMore words").pages.single().lines),
            ),
        )
        val marked = ChordSheetConverter.convert(sheet(ChordSheet.Line(listOf(span("Let It Be (cont.)", 0.0, 17.0, size = 1.0))))).single()
        assertFalse(marked.contains("cont"))
        assertTrue(marked.contains("[G]More [F]words"), marked)
        val repeated = ChordSheetConverter.convert(sheet(ChordSheet.Line(listOf(span("Let It Be", 0.0, 18.0, size = 2.0))))).single()
        assertEquals(1, Regex("Let It Be").findAll(repeated).count())
        val sung = ChordSheetConverter.convert(sheet(ChordSheet.Line(listOf(span("Let it be", 0.0, 9.0, size = 1.0))))).single()
        assertTrue(sung.contains("\nLet it be\n"), sung)
    }

    @Test
    fun `a title wrapped over several lines of its type is one title and the smaller line under it its artist`() {
        val lines = listOf("A song with", "a long title").map { ChordSheet.Line(listOf(span(it, 0.0, 24.0, size = 2.0, bold = true))) } +
            ChordSheet.Line(listOf(span("Someone", 0.0, 7.0, size = 1.0))) +
            ChordSheet.ofPlainText("Am    C\nHello world").pages.single().lines
        assertEquals(
            "{title: A song with a long title}\n{artist: Someone}\n\n[Am]Hello [C]world\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a cover set in a type of its own leaves the split to the type the song titles share`() {
        fun title(text: String, size: Double) = ChordSheet.Line(listOf(span(text, 0.0, text.length * size, size = size)))
        fun page(title: String, words: String) = ChordSheet.Page(listOf(title(title, 2.0)) + ChordSheet.ofPlainText("Am    C\n$words").pages.single().lines)
        val cover = ChordSheet.Page(listOf(title("Songbook", 3.0), title("Compiled by friends", 1.0)))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(cover, page("First", "Hello world"), page("Second", "Other words"))))
        assertEquals(3, result.size)
        assertTrue(result[1].startsWith("{title: First}"), result[1])
        assertTrue(result[2].startsWith("{title: Second}"), result[2])
    }

    @Test
    fun `a title set larger than the body opens a song anywhere on a page - a title wrapped in its type staying one`() {
        fun title(text: String) = ChordSheet.Line(listOf(span(text, 0.0, text.length * 2.0, size = 2.0, bold = true)))
        val lines = listOf(title("First")) + ChordSheet.ofPlainText("Am    C\nHello world").pages.single().lines +
            listOf(title("A song with"), title("a long title")) + ChordSheet.ofPlainText("G     F\nOther words").pages.single().lines
        val third = ChordSheet.Page(listOf(title("Third")) + ChordSheet.ofPlainText("Am    C\nLast words").pages.single().lines)
        val result = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines), third)))
        assertEquals(
            listOf("{title: First}\n\n[Am]Hello [C]world\n", "{title: A song with a long title}\n\n[G]Other [F]words\n", "{title: Third}\n\n[Am]Last [C]words\n"),
            result,
        )
    }

    @Test
    fun `a songbook in one type is split where its contents list a title not where a lyric sings one`() {
        val pages = listOf(
            "Songs to sing",
            "Contents\nAlpha\nBeta\nGamma",
            "Alpha\nAm    C\nHello world\nG     F\nBeta",
            "Beta\nAm    C\nOther words",
            "Gamma\nAm    C\nLast words",
        ).map { ChordSheet.Page(ChordSheet.ofPlainText(it).pages.single().lines) }
        val result = ChordSheetConverter.convert(ChordSheet(pages))
        assertEquals(4, result.size, result.joinToString("{new_song}\n"))
        assertEquals("{title: Alpha}\n\n[Am]Hello [C]world\n[G]Beta [F]\n", result[1])
        assertTrue(result[2].startsWith("{title: Beta}"), result[2])
        assertTrue(result[3].startsWith("{title: Gamma}"), result[3])
    }

    @Test
    fun `a chorus set apart in bold ends where the lyrics return to the verses’ type and a chorus heading over a verse recalls it`() {
        fun line(text: String, bold: Boolean = false) = ChordSheet.Line(text.mapIndexed { index, c -> span(c.toString(), index * 6.0, (index + 1) * 6.0, bold = bold) })
        val lines = listOf(
            line("Song", bold = true),
            line("G       C", bold = true),
            line("Somebody told me"),
            line("CHORUS:", bold = true),
            line("G       C", bold = true),
            line("Hey now you're a star", bold = true),
            line("It's a cool place"),
            line("CHORUS"),
            line("Somebody once asked"),
            line("CHORUS"),
        )
        assertEquals(
            "{title: Song}\n\n[G]Somebody [C]told me\n{start_of_chorus: CHORUS}\n[G]Hey now [C]you're a star\n{end_of_chorus}\nIt's a cool place\n" +
                "{chorus}\nSomebody once asked\n{chorus}\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a chorus set apart by an inset ends where the lyrics return to the verses’ edge`() {
        val result = convert("Somebody told me\nWe were born to sing\n\nChorus:\n    Hey now you're a star\n    Get your game on\nIt's a cool place\nAnd it gets colder\n\nChorus")
        assertEquals(
            "Somebody told me\nWe were born to sing\n\n{start_of_chorus: Chorus}\nHey now you're a star\nGet your game on\n" +
                "{end_of_chorus}\nIt's a cool place\nAnd it gets colder\n\n{chorus}\n",
            result,
        )
    }

    @Test
    fun `a headed chorus set in by less than a character ends where an unheaded verse returns to the verses’ edge`() {
        fun line(text: String, left: Double = 40.0, size: Double = 12.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> span(c.toString(), left + index * 6.0, left + (index + 1) * 6.0, size) })
        fun chorus() = listOf(line("Chorus", left = 48.0), line("Oh my darling, oh my darling", left = 48.0), line("You are lost and gone forever", left = 48.0))
        val lines = listOf(line("Song", size = 20.0), line("In a cavern, in a canyon"), line("Dwelt a miner, forty-niner")) +
            chorus() + listOf(line("Light she was and like a fairy"), line("Herring boxes without topses")) + chorus()
        val chorusText = "{start_of_chorus: Chorus}\nOh my darling, oh my darling\nYou are lost and gone forever\n{end_of_chorus}\n"
        assertEquals(
            "{title: Song}\n\nIn a cavern, in a canyon\nDwelt a miner, forty-niner\n$chorusText" +
                "Light she was and like a fairy\nHerring boxes without topses\n$chorusText",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a chorus set in at the top of the next column ends where a verse returns to that column’s edge`() {
        fun line(text: String, column: Int, inset: Double = 0.0, size: Double = 12.0) = ChordSheet.Line(
            text.mapIndexed { index, c -> span(c.toString(), 40.0 + column * 260.0 + inset + index * 6.0, 46.0 + column * 260.0 + inset + index * 6.0, size) },
            column = column,
        )
        fun chorus(column: Int) = listOf("Chorus", "Oh my darling, oh my", "You are lost and gone").map { line(it, column, inset = 8.0) }
        val lines = listOf(line("Song", column = 0, size = 20.0), line("In a cavern, a canyon", 0), line("Dwelt a miner, forty", 0)) +
            chorus(0) + chorus(1) + listOf(line("Drove she ducklings", 1), line("Hit her foot against", 1))
        val chorusText = "{start_of_chorus: Chorus}\nOh my darling, oh my\nYou are lost and gone\n{end_of_chorus}\n"
        assertEquals(
            "{title: Song}\n\nIn a cavern, a canyon\nDwelt a miner, forty\n$chorusText$chorusText" + "Drove she ducklings\nHit her foot against\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a chorus whose first lyric alone starts further in is not set apart by an inset and keeps its lines`() {
        assertEquals(
            "Somebody told me\nWe were born to sing\n\n{start_of_chorus: Chorus}\n[G]Hey now [C]you're a star\nGet your game on, go play\n" +
                "Hey now you're a rock star\n\n{end_of_chorus}\n{start_of_verse: Verse 2}\nIt's a cool place\n{end_of_verse}\n",
            convert(
                "Somebody told me\nWe were born to sing\n\nChorus:\n   G       C\n   Hey now you're a star\nGet your game on, go play\n" +
                    "Hey now you're a rock star\n\nVerse 2:\nIt's a cool place",
            ),
        )
    }

    @Test
    fun `a centred sheet’s chorus is not cut where a line happens to start where the last verse line did`() {
        fun centred(text: String, size: Double = 10.0) = ChordSheet.Line(
            text.mapIndexed { index, c ->
                ChordSheet.Span(c.toString(), 300.0 - text.length * 3.0 + index * 6.0, 300.0 - text.length * 3.0 + (index + 1) * 6.0, size)
            },
        )
        val lines = listOf(
            centred("Song", size = 16.0),
            centred("Somebody once told me the world is gonna roll me"),
            centred("I ain't the sharpest tool in the shed"),
            centred("She was looking kind of dumb"),
            ChordSheet.Line(emptyList()),
            centred("Chorus:"),
            centred("Hey now, you're an all star, get your game on"),
            centred("Go play, hey now you're a star"),
            centred("Hey now, you're a rock star, get the show on"),
            centred("Get paid, and all that glitters is gold"),
            centred("Only shooting stars break the mold"),
        )
        assertEquals(
            "{title: Song}\n\nSomebody once told me the world is gonna roll me\nI ain't the sharpest tool in the shed\nShe was looking kind of dumb\n\n" +
                "{start_of_chorus: Chorus}\nHey now, you're an all star, get your game on\nGo play, hey now you're a star\n" +
                "Hey now, you're a rock star, get the show on\nGet paid, and all that glitters is gold\nOnly shooting stars break the mold\n{end_of_chorus}\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `an inset chorus with a wrapped line hanging further in or typed a space unevenly or still ends where the verses’ edge returns`() {
        val expected = "{end_of_chorus}\nIt's a cool place\nAnd it gets colder\n\n{chorus}\n"
        val wrapped = convert(
            "Somebody told me\nWe were born to sing\n\nChorus:\n    Hey now you're a star, get your game on\n        go play\n" +
                "    Hey now you're a rock star\nIt's a cool place\nAnd it gets colder\n\nChorus",
        )
        assertTrue(wrapped.endsWith("Hey now you're a rock star\n$expected"), wrapped)
        val uneven = convert(
            "Somebody told me\nWe were born to sing\n\nChorus:\n    Hey now you're a star\n     Get your game on\n" +
                "    Hey now you're a rock star\nIt's a cool place\nAnd it gets colder\n\nChorus",
        )
        assertTrue(uneven.endsWith("Hey now you're a rock star\n$expected"), uneven)
    }

    @Test
    fun `a backing vocal in italic inside a chorus of a song that heads every section stays in the chorus`() {
        fun line(text: String, italic: Boolean = false, size: Double = 10.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, size, isItalic = italic) })
        val lines = listOf(
            line("Song", size = 16.0),
            line("Verse 1:"),
            line("Somebody told me"),
            line("We were born to sing"),
            ChordSheet.Line(emptyList()),
            line("Chorus:"),
            line("Hey now you're a star"),
            line("(hey now, hey now)", italic = true),
            line("Get your game on, go play"),
            line("Hey now you're a rock star"),
            ChordSheet.Line(emptyList()),
            line("Verse 2:"),
            line("It's a cool place"),
        )
        assertEquals(
            "{title: Song}\n\n{start_of_verse: Verse 1}\nSomebody told me\nWe were born to sing\n\n{end_of_verse}\n{start_of_chorus: Chorus}\n" +
                "Hey now you're a star\n(hey now, hey now)\nGet your game on, go play\nHey now you're a rock star\n\n{end_of_chorus}\n" +
                "{start_of_verse: Verse 2}\nIt's a cool place\n{end_of_verse}\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `in a song that heads every section - a chorus heading over new words in another look is that chorus written out`() {
        val result = convert(
            "Verse 1:\nSomebody told me\nWe were born to sing\n\nChorus:\n    Hey now you're a star\n    Get your game on\n\n" +
                "Verse 2:\nIt's a cool place\nAnd it gets colder\n\nChorus:\nHey now you're a rock star\nGet the show on, get paid",
        )
        assertEquals(
            "{start_of_verse: Verse 1}\nSomebody told me\nWe were born to sing\n\n{end_of_verse}\n{start_of_chorus: Chorus}\nHey now you're a star\n" +
                "Get your game on\n\n{end_of_chorus}\n{start_of_verse: Verse 2}\nIt's a cool place\nAnd it gets colder\n\n{end_of_verse}\n" +
                "{start_of_chorus: Chorus}\nHey now you're a rock star\nGet the show on, get paid\n{end_of_chorus}\n",
            result,
        )
    }

    @Test
    fun `a chorus heading over the plain verse after a bold chorus that the verse ended recalls it - in a song that heads its first verse`() {
        fun line(text: String, bold: Boolean = false, size: Double = 10.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, size, isBold = bold) })
        val blank = ChordSheet.Line(emptyList())
        val lines = listOf(
            line("Song", size = 16.0),
            line("Verse 1:"),
            line("Somebody told me"),
            line("We were born to sing"),
            blank,
            line("Chorus:"),
            line("Hey now you're a star", bold = true),
            line("Get your game on", bold = true),
            blank,
            line("It's a cool place"),
            line("And it gets colder"),
            blank,
            line("Chorus:"),
            line("The ice we skate"),
            line("Is getting pretty thin"),
        )
        assertEquals(
            "{title: Song}\n\n{start_of_verse: Verse 1}\nSomebody told me\nWe were born to sing\n\n{end_of_verse}\n{start_of_chorus: Chorus}\n" +
                "Hey now you're a star\nGet your game on\n{end_of_chorus}\n\nIt's a cool place\nAnd it gets colder\n\n{chorus}\n" +
                "The ice we skate\nIs getting pretty thin\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `bold lines under the title before anything sung are its credits not a chorus`() {
        fun line(text: String, bold: Boolean = false) = ChordSheet.Line(text.mapIndexed { index, c -> span(c.toString(), index * 6.0, (index + 1) * 6.0, bold = bold) })
        val chords = line("G       C", bold = true)
        val lines = listOf(
            line("Song Title", bold = true),
            line("Bob Dylan and The Band", bold = true),
            line("From the album Blonde on Blonde", bold = true),
            chords,
            line("Somebody told me"),
            chords,
            line("We were born to sing"),
        )
        assertEquals(
            "{title: Song Title}\n\nBob Dylan and The Band\nFrom the album Blonde on Blonde\n[G]Somebody [C]told me\n[G]We were [C]born to sing\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a lyric sheet opening with its chorus in bold after a gap under the title keeps the chorus`() {
        fun line(text: String, bold: Boolean = false, size: Double = 10.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, size, isBold = bold) })
        val blank = ChordSheet.Line(emptyList())
        val lines = listOf(
            line("Song", size = 16.0),
            blank,
            line("Hey now you're a star", bold = true),
            line("Get your game on", bold = true),
            blank,
            line("Somebody told me"),
            line("We were born to sing"),
            blank,
            line("It's a cool place"),
            line("And it gets colder"),
        )
        assertEquals(
            "{title: Song}\n\n{start_of_chorus}\nHey now you're a star\nGet your game on\n{end_of_chorus}\n\nSomebody told me\n" +
                "We were born to sing\n\nIt's a cool place\nAnd it gets colder\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a song set wholly in italic with one plain footer line has no chorus`() {
        fun line(text: String, italic: Boolean = true, size: Double = 10.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, size, isItalic = italic) })
        val lines = listOf(
            line("Song", size = 16.0),
            line("G       C"),
            line("Somebody told me"),
            line("We were born to sing"),
            ChordSheet.Line(emptyList()),
            line("Hey now you're a star"),
            line("Get your game on"),
            ChordSheet.Line(emptyList()),
            line("www.example.com/songs", italic = false),
        )
        assertEquals(
            "{title: Song}\n\n[G]Somebody [C]told me\nWe were born to sing\n\nHey now you're a star\nGet your game on\n\nwww.example.com/songs\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a song whose later pages open with bold part names of the body’s size stays one song`() {
        fun line(text: String, bold: Boolean = false, size: Double = 10.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, size, isBold = bold) })
        val chords = line("G       C", bold = true)
        fun page(vararg lines: ChordSheet.Line) = ChordSheet.Page(lines.toList())
        val result = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    page(line("My Song", bold = true, size = 14.0), chords, line("Somebody told me"), chords, line("We were born to sing")),
                    page(line("Repeat Chorus", bold = true), chords, line("Hey now you're a star"), chords, line("Get your game on")),
                    page(line("Middle eight", bold = true), chords, line("It's a cool place"), chords, line("And it gets colder")),
                ),
            ),
        )
        assertEquals(1, result.size, result.joinToString("{new_song}\n"))
        assertTrue(result.single().startsWith("{title: My Song}"), result.single())
        assertTrue("[G]It's a [C]cool place" in result.single(), result.single())
    }

    @Test
    fun `a lyrics-only song whose chorus is printed on every page is not taken for a songbook with contents`() {
        fun line(text: String, size: Double = 10.0) = ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, size) })
        val chorus = listOf("Hey now you're an all star", "Get your game on, go play", "Hey now you're a rock star", "Get the show on, get paid").map { line(it) }
        fun page(vararg verse: String) = ChordSheet.Page(verse.map { line(it) } + chorus)
        val result = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    ChordSheet.Page(
                        listOf(line("Star Song", size = 16.0)) + page("Somebody once told me", "The world is gonna roll me", "I ain't the sharpest tool").lines,
                    ),
                    page("So much to do so much to see", "So what's wrong with taking the back streets", "You'll never know if you don't go"),
                    page("It's a cool place and they say it gets colder", "You're bundled up now wait till you get older", "But the meteor men beg to differ"),
                    page(
                        "The ice we skate is getting pretty thin",
                        "Somebody told me so",
                        "We were born to sing",
                        "The water's getting warm so you might as well swim",
                        "My world's on fire how about yours",
                    ),
                ),
            ),
        )
        assertEquals(1, result.size, result.joinToString("{new_song}\n"))
        assertEquals(4, Regex("Get the show on, get paid").findAll(result.single()).count(), result.single())
    }

    @Test
    fun `a stanza set in italic among plain verses is a chorus with no heading and a stray wordless line does not cut it`() {
        fun line(text: String, italic: Boolean = false) = ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, 10.0, isItalic = italic) })
        val lines = listOf(
            ChordSheet.Line(listOf(span("Song", 0.0, 40.0, size = 20.0))),
            line("G       C"),
            line("We were born to sing"),
            line("Under a sky so wide"),
            line("Hey now you're a star", italic = true),
            line("•"),
            line("Get your game on, go play", italic = true),
            line("It's a cool place"),
            line("And it gets colder"),
            line("A single italic line", italic = true),
        )
        assertEquals(
            "{title: Song}\n\n[G]We were [C]born to sing\nUnder a sky so wide\n\n{start_of_chorus}\nHey now you're a star\n•\nGet your game on, go play\n" +
                "{end_of_chorus}\nIt's a cool place\nAnd it gets colder\nA single italic line\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `an inset stanza with no heading stays a verse as a second column or a bridge starts further in too`() {
        val result = convert("Somebody told me\nWe were born to sing\n\n    Hey now you're a star\n    Get your game on\n\nIt's a cool place")
        assertFalse(result.contains("chorus"), result)
    }

    @Test
    fun `a chorus heading over the chorus’s own words is that chorus written out - however it is set`() {
        val result = convert("Somebody told me\n\nChorus:\n    Hey now you're a star\n    Get your game on\nIt's a cool place\n\nChorus:\nHey now you're a star\nGet the show on")
        assertTrue(result.endsWith("{start_of_chorus: Chorus}\nHey now you're a star\nGet the show on\n{end_of_chorus}\n"), result)
    }

    @Test
    fun `the numbers a songbook counts its songs by are left out of their titles - a title that only starts with one keeping it`() {
        fun book(vararg titles: String) = ChordSheet(
            listOf(ChordSheet.Page(ChordSheet.ofPlainText("100 songs\nContents\n" + titles.joinToString("\n")).pages.single().lines)) +
                titles.map { ChordSheet.Page(ChordSheet.ofPlainText("$it\nAm    C\nHello world").pages.single().lines) },
        )
        val counted = ChordSheetConverter.convert(book("1. Alpha", "2. Beta", "3. Gamma"))
        assertEquals(listOf("Alpha", "Beta", "Gamma"), counted.map { ChordProParser.parse(it).metadata.title })
        val named = ChordSheetConverter.convert(book("99 Red Balloons", "Alpha", "Beta"))
        assertEquals(listOf("99 Red Balloons", "Alpha", "Beta"), named.map { ChordProParser.parse(it).metadata.title })
        val blankFirstPage = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(emptyList())) + book("1. Alpha", "2. Beta", "3. Gamma").pages))
        assertEquals(listOf("Alpha", "Beta", "Gamma"), blankFirstPage.map { ChordProParser.parse(it).metadata.title })
    }

    @Test
    fun `a bold chord over plain lyrics of its size or larger is a chord where no line holds two`() {
        fun sheet(vararg lines: ChordSheet.Line) = ChordSheet(listOf(ChordSheet.Page(lines.toList())))
        val wrapped = sheet(
            ChordSheet.Line(listOf(span("Am", 0.0, 12.0, bold = true))),
            ChordSheet.Line(listOf(span("Hello there", 0.0, 50.0))),
            ChordSheet.Line(listOf(span("F", 15.0, 20.0, bold = true))),
            ChordSheet.Line(listOf(span("the world", 0.0, 45.0))),
        )
        assertEquals("[Am]Hello there\nthe [F]world\n", ChordSheetConverter.convert(wrapped).single())
        val larger = sheet(
            ChordSheet.Line(listOf(span("Am", 0.0, 12.0, bold = true))),
            ChordSheet.Line(listOf(span("Hello there", 0.0, 60.0, size = 12.0))),
            ChordSheet.Line(listOf(span("F", 18.0, 24.0, bold = true))),
            ChordSheet.Line(listOf(span("the world", 0.0, 54.0, size = 12.0))),
        )
        assertEquals("[Am]Hello there\nthe [F]world\n", ChordSheetConverter.convert(larger).single())
        val index = sheet(
            ChordSheet.Line(listOf(span("A", 0.0, 8.0, size = 14.0, bold = true))),
            ChordSheet.Line(listOf(span("Amazing Grace", 0.0, 60.0))),
            ChordSheet.Line(listOf(span("Auld Lang Syne", 0.0, 60.0))),
        )
        assertEquals("A\nAmazing Grace\nAuld Lang Syne\n", ChordSheetConverter.convert(index).single())
        val word = sheet(ChordSheet.Line(listOf(span("a", 0.0, 5.0, bold = true))), ChordSheet.Line(listOf(span("little song", 0.0, 50.0))))
        assertEquals("a\nlittle song\n", ChordSheetConverter.convert(word).single())
    }

    @Test
    fun `a lyric of Campfire’s own export reads back unchanged - a word its markup set in bold included`() {
        fun glyphs(text: String, size: Double, bold: Boolean = false) = ChordSheet.Line(
            text.mapIndexed { index, character -> span(character.toString(), index * size * 0.6, (index + 1) * size * 0.6, size, bold) },
        )
        val page = ChordSheet.Page(
            listOf(
                glyphs("House of the Rising Sun", 19.0, bold = true),
                glyphs("Animals", 11.0),
                glyphs("Verse", 11.0, bold = true),
                glyphs("There is a house in New Orleans", 12.0),
            ),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue(result.startsWith("{title: House of the Rising Sun}\n{artist: Animals}\n"), result)
        assertTrue("\nThere is a house in New Orleans\n" in result, result)
        assertFalse('[' in result, result)
    }

    @Test
    fun `an artist under the title longer than the title is still its artist`() {
        fun glyphs(text: String, size: Double, bold: Boolean = false) = ChordSheet.Line(
            text.mapIndexed { index, character -> span(character.toString(), index * size * 0.6, (index + 1) * size * 0.6, size, bold) },
        )
        val page = ChordSheet.Page(
            listOf(
                glyphs("Wagon Wheel", 19.0, bold = true),
                glyphs("Old Crow Medicine Show", 12.0),
                glyphs("Key: A   Tempo: 145 BPM", 11.0),
                glyphs("Verse", 11.0, bold = true),
                glyphs("Headed down south to the land of the pines", 12.0),
            ),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue(result.startsWith("{title: Wagon Wheel}\n{key: A}\n{tempo: 145}\n{artist: Old Crow Medicine Show}\n"), result)
        assertFalse("\nOld Crow" in result, result)
    }

    @Test
    fun `a word joiner in a pasted text is left out of the song`() {
        val result = convert("Song\nSomeone\nVerse 1\nHello\u2060\u2060 world")
        assertFalse('\u2060' in result, result)
        assertTrue("Hello world" in result, result)
    }

    @Test
    fun `a key printed with an accidental sign is written with the file’s ASCII accidental`() {
        fun glyphs(text: String, size: Double, bold: Boolean = false) = ChordSheet.Line(
            text.mapIndexed { index, character -> span(character.toString(), index * size * 0.6, (index + 1) * size * 0.6, size, bold) },
        )
        val page = ChordSheet.Page(
            listOf(glyphs("A song", 19.0, bold = true), glyphs("Key: B\u266d   Capo: 3", 11.0), glyphs("Verse", 11.0, bold = true), glyphs("Words go here", 12.0)),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue(result.startsWith("{title: A song}\n{key: Bb}\n{capo: 3}\n"), result)
    }

    @Test
    fun `a right-to-left row of a PDF takes each chord at the character it hangs from`() {
        // "שלום world" laid out from the right: the Hebrew word at the right edge, the Latin one left of it, each glyph
        // where the PDF drew it, the row's text in its reading order over them.
        val glyphs = listOf(
            span("\u05e9", 92.0, 100.0), span("\u05dc", 86.0, 92.0), span("\u05d5", 83.0, 86.0), span("\u05dd", 77.0, 83.0),
            span(" ", 74.0, 77.0), span("w", 44.0, 52.0), span("o", 52.0, 58.0), span("r", 58.0, 62.0), span("l", 62.0, 65.0),
            span("d", 65.0, 74.0),
        )
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 44.0, 100.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("G", 44.0, 52.0, bold = true), span("C", 75.5, 83.0, bold = true), span("Am", 88.5, 100.0, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[Am]\u05e9\u05dc\u05d5[C]\u05dd [G]world" in result, result)
    }

    @Test
    fun `a joiner in the Latin word of a right-to-left PDF row is left out without losing the row’s anchors`() {
        val glyphs = listOf(
            span("\u05e9", 92.0, 100.0), span("\u05dc", 86.0, 92.0), span("\u05d5", 83.0, 86.0), span("\u05dd", 77.0, 83.0),
            span(" ", 74.0, 77.0), span("w", 44.0, 52.0), span("o", 52.0, 58.0), span("\u200c", 58.0, 58.0), span("r", 58.0, 62.0),
            span("l", 62.0, 65.0), span("d", 65.0, 74.0),
        )
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 44.0, 100.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("G", 44.0, 52.0, bold = true), span("C", 75.5, 83.0, bold = true), span("Am", 88.5, 100.0, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[Am]\u05e9\u05dc\u05d5[C]\u05dd [G]world" in result, result)
    }

    @Test
    fun `a right-to-left row with a chord and a no-break space at every letter takes time in proportion to them`() {
        assertTakesTimeInProportion(
            wholeSize = 40_000,
            inputOf = { size ->
                val right = size * 20.0
                val glyphs = (0 until size).flatMap {
                    listOf(span("ש", right - it * 20.0 - 8.0, right - it * 20.0), span("\u00a0", right - it * 20.0 - 20.0, right - it * 20.0 - 8.0))
                }
                rightToLeftRow(ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 0.0, right).copy(pieces = glyphs))), size)
            },
        ) { sheet ->
            ChordSheetConverter.convert(sheet)
        }
    }

    @Test
    fun `a right-to-left row of letters all drawn at one place takes time in proportion to its chords`() {
        assertTakesTimeInProportion(
            wholeSize = 40_000,
            inputOf = { size ->
                val right = size * 20.0
                val glyphs = (0 until size).map { span("ש", right - 8.0, right) }
                rightToLeftRow(ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, right - 8.0, right).copy(pieces = glyphs))), size)
            },
        ) { sheet ->
            ChordSheetConverter.convert(sheet)
        }
    }

    /** A titled sheet of [row] under [size] chords, twenty points apart up to the row's right end. */
    private fun rightToLeftRow(row: ChordSheet.Line, size: Int): ChordSheet {
        val right = size * 20.0
        val chords = ChordSheet.Line((size - 1 downTo 0).map { span("A", right - it * 20.0 - 8.0, right - it * 20.0, bold = true) })
        return ChordSheet(listOf(ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("שיר", right - 30.0, right, size = 19.0, bold = true))), chords, row))))
    }

    @Test
    fun `no-break spaces padding a right-to-left word for the wide chord before the next one in it are left out`() {
        // "שלום" with room made inside it for "Cmaj7", hanging from its first letter, before "G" on its third.
        val glyphs = listOf(
            span("\u05e9", 92.0, 100.0), span("\u05dc", 86.0, 92.0), span("\u00a0", 80.0, 86.0), span("\u00a0", 74.0, 80.0),
            span("\u05d5", 71.0, 74.0), span("\u05dd", 65.0, 71.0),
        )
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 65.0, 100.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("G", 64.0, 74.0, bold = true), span("Cmaj7", 76.0, 100.0, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[Cmaj7]\u05e9\u05dc[G]\u05d5\u05dd" in result, result)
    }

    @Test
    fun `no-break spaces padding a word of a right-to-left row spaced with plain spaces are left out however little the chord overhangs`() {
        // "של עולם", its words a plain space apart, "עולם" padded inside for "C", which overhangs "עו" by a sliver.
        val glyphs = listOf(
            span("ש", 92.0, 100.0), span("ל", 86.0, 92.0), span(" ", 83.0, 86.0), span("ע", 77.0, 83.0),
            span("ו", 71.0, 77.0), span(" ", 68.0, 71.0), span(" ", 65.0, 68.0), span("ל", 59.0, 65.0), span("ם", 53.0, 59.0),
        )
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 53.0, 100.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("G", 59.0, 65.0, bold = true), span("C", 70.95, 83.0, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("שיר", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[C]עו[G]לם" in result, result)
    }

    @Test
    fun `a no-break space between two right-to-left words that no chord reaches into stays their space`() {
        // "\u05e9\u05dc\u05d5\u05dd \u05e2\u05d5\u05dc\u05dd" spaced with a no-break space, a chord on each word's first letter, the first no wider than it.
        val glyphs = listOf(
            span("\u05e9", 92.0, 100.0), span("\u05dc", 86.0, 92.0), span("\u05d5", 83.0, 86.0), span("\u05dd", 77.0, 83.0),
            span("\u00a0", 74.0, 77.0), span("\u05e2", 66.0, 74.0), span("\u05d5", 63.0, 66.0), span("\u05dc", 57.0, 63.0), span("\u05dd", 51.0, 57.0),
        )
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 51.0, 100.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("A", 66.0, 74.0, bold = true), span("D", 92.0, 100.0, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[D]\u05e9\u05dc\u05d5\u05dd [A]\u05e2\u05d5\u05dc\u05dd" in result, result)
        // A chord exactly as wide as the word before the space reaches no further than its last letter either.
        val flush = ChordSheet.Line(listOf(span("A", 66.0, 74.0, bold = true), span("Dmaj7", 77.0, 100.0, bold = true)))
        val flushPage = ChordSheet.Page(listOf(page.lines.first(), flush, row))
        val flushResult = ChordSheetConverter.convert(ChordSheet(listOf(flushPage))).single()
        assertTrue("[Dmaj7]\u05e9\u05dc\u05d5\u05dd [A]\u05e2\u05d5\u05dc\u05dd" in flushResult, flushResult)
    }

    @Test
    fun `a right-to-left lyric under another in a column filled to its gutter stays a line of its own`() {
        fun line(span: ChordSheet.Span, column: Int) = ChordSheet.Line(listOf(span), column = column)
        val lines = listOf(
            line(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true), 0),
            line(span("Am", 90.0, 100.0, bold = true), 0),
            line(span("\u05e9\u05dc\u05d5\u05dd \u05e2\u05d5\u05dc\u05dd", 20.0, 100.0), 0),
            line(span("\u05d0\u05d7\u05ea \u05e9\u05ea\u05d9\u05d9\u05dd", 50.0, 100.0), 0),
            line(span("\u05e2\u05de\u05d5\u05d3\u05d4 \u05e9\u05e0\u05d9\u05d9\u05d4", 110.0, 200.0), 1),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single()
        assertTrue("\n\u05d0\u05d7\u05ea \u05e9\u05ea\u05d9\u05d9\u05dd\n" in result, result)
    }

    @Test
    fun `a chord ending short of a right-to-left word’s first letter where a space starts is the letter’s`() {
        val glyphs = listOf(
            span("\u05e9", 92.0, 100.0), span("\u05dc", 86.0, 92.0), span("\u05d5", 83.0, 86.0), span("\u05dd", 77.0, 83.0),
            span(" ", 74.0, 77.0), span("\u05e2", 66.0, 74.0), span("\u05d5", 63.0, 66.0), span("\u05dc", 57.0, 63.0), span("\u05dd", 51.0, 57.0),
        )
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 51.0, 100.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("F#m", 74.0, 99.4, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[F#m]\u05e9\u05dc\u05d5\u05dd \u05e2" in result, result)
    }

    @Test
    fun `a row of no right-to-left letter drawn out of its order takes its chord at the character it hangs from`() {
        // "2 2 tonight" as a right-to-left paragraph lays it out: the first number at the right edge, the word at the left,
        // and padding right of the number, which moves its chord off the column's edge.
        val glyphs = listOf(span("\u00a0", 100.0, 104.0), span("2", 92.0, 100.0), span(" ", 89.0, 92.0), span("2", 81.0, 89.0), span(" ", 78.0, 81.0)) +
            "tonight".mapIndexed { index, character -> span(character.toString(), 43.0 + index * 5.0, 48.0 + index * 5.0) }
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 43.0, 104.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("D", 92.0, 100.0, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[D]2 2 tonight" in result, result)
    }

    @Test
    fun `a chord of a pointed right-to-left row never splits a letter from its points which share the next letter’s glyph`() {
        // "הַמַּעֲלוֹת" as a PDF groups it: each letter's points drawn within the next letter's glyph, and so in its piece.
        val glyphs = listOf(
            span("\u05d4", 92.0, 100.0), span("\u05b7\u05de", 84.0, 92.0), span("\u05bc\u05b7\u05e2", 76.0, 84.0),
            span("\u05b2\u05dc", 70.0, 76.0), span("\u05d5", 66.0, 70.0), span("\u05b9\u05ea", 58.0, 66.0),
        )
        val row = ChordSheet.Line(listOf(span(glyphs.joinToString("") { it.text }, 58.0, 100.0).copy(pieces = glyphs)))
        val chords = ChordSheet.Line(listOf(span("A7", 66.0, 84.0, bold = true), span("Dm", 88.0, 100.0, bold = true)))
        val page = ChordSheet.Page(listOf(ChordSheet.Line(listOf(span("\u05e9\u05d9\u05e8", 70.0, 100.0, size = 19.0, bold = true))), chords, row))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("[Dm]\u05d4\u05b7\u05de\u05bc\u05b7[A7]\u05e2\u05b2\u05dc\u05d5\u05b9\u05ea" in result, result)
    }

    @Test
    fun `a right-to-left plain text sets each chord where a right-to-left display shows it not at its character’s index`() {
        // "הנה מה טוב ומה נעים" under "Dm         Am": shown from the right, the chords and the spaces between them are one
        // left-to-right run, so Am stands over the first word and Dm over the fourth, the other way round from their
        // indices in the row.
        val lyric = "\u05d4\u05e0\u05d4 \u05de\u05d4 \u05d8\u05d5\u05d1 \u05d5\u05de\u05d4 \u05e0\u05e2\u05d9\u05dd"
        val result = convert("Dm         Am\n$lyric")
        assertTrue("[Am]\u05d4\u05e0\u05d4 \u05de\u05d4 \u05d8\u05d5\u05d1 [Dm]\u05d5\u05de\u05d4" in result, result)
    }

    @Test
    fun `a Latin word’s chord in a right-to-left plain text stands at the word’s left edge`() {
        // "שבת אחים (Psalm 133)" shown from the right: "(Psalm 133)" left of the Hebrew words, E typed over its P.
        val result = convert("E                Am\n\u05e9\u05d1\u05ea \u05d0\u05d7\u05d9\u05dd (Psalm 133)")
        assertTrue("[Am]\u05e9\u05d1\u05ea \u05d0\u05d7\u05d9\u05dd ([E]Psalm 133)" in result, result)
    }

    @Test
    fun `in a text padding its rows to one width a chord row as long as its right-to-left lyric is a left-to-right box`() {
        // A page that sets its chord rows left to right and pads both rows of a pair to one width (the first lyric ends in
        // spaces): a row's leading spaces stand at its left, so E falls on the third word and F#m on the first.
        val result = convert("Aadd9  F#m       Bm7\n\u05d5\u05d0\u05d9\u05df \u05db\u05d0\u05df \u05d0\u05d4\u05d1\u05d4       \n       E      F#m\n\u05de\u05d0\u05d5\u05d7\u05e8 \u05db\u05dc \u05db\u05da \u05e2\u05db\u05e9\u05d9\u05d5")
        assertTrue("[Bm7]\u05d5\u05d0\u05d9\u05df \u05db\u05d0\u05df \u05d0[F#m]\u05d4\u05d1\u05d4 [Aadd9]" in result, result)
        assertTrue("[F#m]\u05de\u05d0\u05d5\u05d7\u05e8 \u05db\u05dc [E]\u05db\u05da \u05e2\u05db\u05e9\u05d9\u05d5" in result, result)
    }

    @Test
    fun `a letter alone on a line is a word’s end right under a chord alone`() {
        val song = convert("Am       C\nThe river runs\n\nTonig\nG\nh\nt beside the mill")

        assertTrue("[G]h" in song, song)
    }

    @Test
    fun `a letter alone further in than the chord over it is a chord`() {
        val song = convert("Am       C\nThe river runs\n\nG\n             a\nTonight beside the mill")

        assertTrue("Tonight besid[a]e the mill" in song || "Tonight besid[Am]e the mill" in song, song)
    }

    @Test
    fun `a key in brackets is written without them`() = assertTrue("{key: G}" in convert("The Mill\nKey: [G]\n\nG        C\nThe river runs"))

    @Test
    fun `a right-to-left page’s chord row padded with no-break spaces stands as one padded with spaces`() {
        val sheet = "Aadd9  F#m       Bm7\n\u05d5\u05d0\u05d9\u05df \u05db\u05d0\u05df \u05d0\u05d4\u05d1\u05d4       \n       E      F#m\n\u05de\u05d0\u05d5\u05d7\u05e8 \u05db\u05dc \u05db\u05da \u05e2\u05db\u05e9\u05d9\u05d5"
        val padded = sheet.lines().joinToString("\n") { line -> if (line.any { it in 'A'..'Z' }) line.replace(' ', '\u00a0') else line }

        assertEquals(convert(sheet), convert(padded))
    }

    @Test
    fun `a starred chord row over a right-to-left lyric stays one left-to-right run`() {
        val result = convert("Dadd9*  Cadd9  Em*\n\u05e7\u05d5\u05dc   \u05e9\u05d5\u05e4\u05e8   \u05e0\u05de\u05e9\u05da ")
        assertTrue("[Em]\u05e7\u05d5\u05dc  [Cadd9] \u05e9\u05d5\u05e4\u05e8  [Dadd9] \u05e0\u05de\u05e9\u05da" in result, result)
    }

    @Test
    fun `a chord over the spaces between two right-to-left words in character columns stays between them`() {
        // Bm7 covers only the spaces after the first word: it is sung after that word, not on its last letter.
        val result = convert("Dmaj7 F#m    Bm7  E   \n\u05d4\u05d0\u05d5\u05e8\u05d5\u05ea    \u05e2\u05de\u05d5\u05de\u05d9\u05dd      ")
        assertTrue("\u05d4\u05d0\u05d5[E]\u05e8\u05d5\u05ea[Bm7]    \u05e2\u05de\u05d5[F#m]\u05de\u05d9\u05dd [Dmaj7]" in result, result)
    }

    @Test
    fun `a capo on a fret in Hebrew is the capo`() {
        assertTrue(convert("\u05e7\u05d0\u05e4\u05d5 \u05e2\u05dc \u05e9\u05e8\u05d9\u05d2 2\n\nAm     C\nHello world").startsWith("{capo: 2}"))
    }

    @Test
    fun `a staff with slides is a tab and the chord row over it a line of it`() {
        val result = convert("   F#m      E\ne|-------5--4s5--|\nB|-7-7-7-------7-|\n\nAm     C\nHello world")
        assertTrue("e|-------5--4s5--|\nB|-7-7-7-------7-|\n{end_of_tab}" in result && "[F#m]" !in result, result)
    }

    @Test
    fun `derives plain title and expands tabs`() {
        assertTrue(convert("Someone - Song\n\nAm C\nHello world").startsWith("{title: Song}\n{artist: Someone}"))
        assertEquals("[Am]Hello   [C]world\n", convert("Am\tC\nHello   world"))
    }

    private fun span(text: String, start: Double, end: Double, size: Double = 10.0, bold: Boolean = false) =
        ChordSheet.Span(text, start, end, size, isBold = bold)

    /** The [lines] with every line that is not a chord row set in bold, the way many sheets set a chorus. */
    private fun bold(lines: List<ChordSheet.Line>) = lines.map { line ->
        if (ChordSheetConverter.isChordLine(line.spans.joinToString(" ") { it.text })) line else line.copy(spans = line.spans.map { it.copy(isBold = true) })
    }

    @Test
    fun `a bracketed heading with a singer after its colon is the section it names`() {
        val result = convert("[Verse 1: Some Artist]\nC     G\nHello world\n\n[Pre chorus]\nAm     F\nAlmost there\n\n[Chorus: A & B]\nC     G\nSing along\n\n[Chorus x2]")
        assertTrue("{start_of_verse: Verse 1: Some Artist}" in result, result)
        assertTrue("{end_of_verse}" in result, result)
        assertTrue("{start_of_bridge: Pre chorus}" in result, result)
        assertTrue("{end_of_bridge}\n{start_of_chorus: Chorus: A & B}" in result, result)
        assertTrue(result.endsWith("{end_of_chorus}\n{chorus: Chorus x2}\n"), result)
    }

    @Test
    fun `a chorus recalled by its bare name is a bare recall`() {
        assertTrue(convert("[Chorus]\nC     G\nSing along\n\n[Chorus]").endsWith("{end_of_chorus}\n\n{chorus}\n"))
        assertTrue(convert("[Chorus]\nC     G\nSing along\n\n[CHORUS]").endsWith("{end_of_chorus}\n\n{chorus}\n"))
    }

    @Test
    fun `an unknown bracketed heading is a heading not a lyric`() {
        for (heading in listOf("Instrumental break", "Vamp", "Riff")) {
            val result = convert("[Verse 1]\nC     G\nHello world\n\n[$heading]\nG   D")
            assertTrue(result.endsWith("{comment: $heading}\n[G] [D]\n"), result)
        }
        assertEquals("(Sunset)\nsome words here\n", convert("[Sunset]\nsome words here"))
    }

    @Test
    fun `common English heading words are sections and never take a chord row`() {
        for (heading in listOf("Hook", "Tag", "Coda", "Ending", "Break", "Chorus (x2)", "Instrumental break")) {
            val result = convert("Verse 1\nC     G\nHello world\n\n$heading\nG D Em C")
            assertTrue("[G] [D] [Em] [C]" in result, result)
            assertFalse("[G]$heading" in result || "{start_of_verse: Verse 1}\n[C]Hello [G]world\n\n$heading" in result, result)
        }
        assertTrue("{start_of_chorus: Hook}" in convert("Verse 1\nC     G\nHello world\n\nHook\nG D Em C\nSing it"))
        assertTrue("{start_of_chorus: Chorus (x2)}" in convert("Verse 1\nC     G\nHello world\n\nChorus (x2)\nG D Em C\nSing it"))
    }

    @Test
    fun `heading words of the European chord sites are sections`() {
        val sheets = mapOf(
            "Strophe 1" to "verse", "Strofa 1" to "verse", "Zwrotka 1" to "verse", "Couplet 1" to "verse", "Estrofa" to "verse",
            "1. versszak" to "verse", "Vsz." to "verse", "Ritornello" to "chorus", "Refren" to "chorus", "Refrein" to "chorus",
            "Refr\u00e3o:" to "chorus", "Coro:" to "chorus", "Estribillo" to "chorus", "R:" to "chorus", "Puente" to "bridge",
            "Pr\u00e9-Refr\u00e3o" to "bridge", "Brug" to "bridge", "\u00c1tk\u00f6t\u00e9s" to "bridge",
        )
        for ((heading, type) in sheets) {
            val result = convert("$heading\nC     G\nHello world")
            assertTrue(result.startsWith("{start_of_$type: ${heading.removeSuffix(":")}}\n[C]Hello [G]world\n{end_of_$type}"), result)
        }
        convert("Parte 1 de 3\nC G\n\nVerse 1\nC     G\nHello world").let { assertTrue(it.startsWith("{comment: Parte 1 de 3}\n[C] [G]"), it) }
        convert("Refr\u00e3o: C G Am F").let { assertTrue("{start_of_chorus: Refr\u00e3o}\n[C] [G] [Am] [F]" in it, it) }
        convert("1. versszak: G D").let { assertTrue("{start_of_verse: 1. versszak}\n[G] [D]" in it, it) }
    }

    @Test
    fun `Hungarian R and Vsz headings close the chorus before them`() {
        val result = convert("Vsz.\nC     G\nHello world\n\nRef.:\nAm     F\nSing along\n\nVsz.\nC     G\nSecond verse\n\nR:\nAm     F\nSing along")
        val sections = ChordProParser.parse(ChordProPrettifier.prettify(result)).blocks.filterIsInstance<ChordProBlock.Section>()
        assertEquals(listOf(SectionType.Verse, SectionType.Chorus, SectionType.Verse, SectionType.Chorus), sections.map { it.type }, result)
        assertEquals(1, sections[2].lines.size, result)
    }

    @Test
    fun `a heading closes the section before it`() {
        val result = convert("Verse 1\nC     G\nHello world\nInterlude\nC   G")
        assertTrue("{end_of_verse}\n\n{comment: Interlude}" in result, result)
    }

    @Test
    fun `a lyric that starts with a heading word stays a lyric`() {
        val result = convert("Verse 1\nC     G\nHello world\nChorus of angels sing\nTag along with me\nBreak my heart again")
        assertTrue("[C]Hello [G]world\nChorus of angels sing\nTag along with me\nBreak my heart again\n{end_of_verse}" in result, result)
    }

    @Test
    fun `a label’s chords are their own line never set into the lyric under it`() {
        assertEquals(
            "{start_of_verse: Verse 1}\n[G] [D] [Em] [C]\nThe river runs beside the road\n{end_of_verse}\n",
            convert("Verse 1: G D Em C\nThe river runs beside the road"),
        )
        assertEquals("{start_of_chorus: Chorus}\n[C] [G] [D]\nOh riverlight\n{end_of_chorus}\n", convert("Chorus: C G D\nOh riverlight"))
    }

    @Test
    fun `a bracketed label followed by chords is a heading and its chords`() {
        assertEquals("{comment: Intro}\n[G] [D] [Em] [C]\n", convert("[Intro] G D Em C"))
        assertEquals("{start_of_chorus: Chorus}\n[C] [G]\nSing along\n{end_of_chorus}\n", convert("[Chorus] C G\nSing along"))
    }

    @Test
    fun `a title ending in Chord keeps it`() {
        assertTrue(convert("The Lost Chord\n\nAm     C\nHello world").startsWith("{title: The Lost Chord}\n\n"))
        assertTrue(
            convert("The Lost Chord Chords by The Invented Band\n\nAm     C\nHello world")
                .startsWith("{title: The Lost Chord}\n{artist: The Invented Band}\n\n")
        )
    }

    @Test
    fun `a UG title line names the title and the artist`() {
        val chords = "\n\nAm     C\nHello world"
        assertTrue(convert("Riverlight Chords by The Invented Band$chords").startsWith("{title: Riverlight}\n{artist: The Invented Band}\n\n"))
        assertTrue(convert("Riverlight chords$chords").startsWith("{title: Riverlight}\n\n"))
        assertTrue(convert("Riverlight Chords (ver 2) by Someone$chords").startsWith("{title: Riverlight}\n{artist: Someone}\n\n"))
        assertTrue(convert("The Invented Band - Riverlight Chords$chords").startsWith("{title: Riverlight}\n{artist: The Invented Band}\n\n"))
        assertTrue(convert("Stand by Me$chords").startsWith("{title: Stand by Me}\n\n"))
        assertTrue(convert("Hallelujah (Live)$chords").startsWith("{title: Hallelujah (Live)}\n\n"))
    }

    @Test
    fun `a title above metadata lines is still the title`() {
        val result = convert("Riverlight Chords by Someone\nCapo: 2nd fret\nKey: G\n\n[Verse 1]\nAm     C\nHello world")
        val header = ChordProParser.parse(result).metadata
        assertEquals("Riverlight", header.title, result)
        assertEquals("Someone", header.artist, result)
        assertEquals(2, header.capo, result)
        assertEquals("G", header.key, result)
    }

    @Test
    fun `a title and its credit and a blank line before the chords`() {
        assertTrue(convert("Riverlight\nby The Invented Band\n\nAm     C\nHello world").startsWith("{title: Riverlight}\n{artist: The Invented Band}\n\n"))
        assertTrue(convert("Down by the Riverlight\nSomeone\n\nAm     C\nHello world").startsWith("{title: Down by the Riverlight}\n{artist: Someone}\n\n"))
        assertTrue(convert("Riverlight\nAm     C\nHello world").startsWith("{title: Riverlight}\n\n[Am]Hello [C]world"))
    }

    @Test
    fun `a plain text’s artist longer than its title is its artist where the key follows and stays a line elsewhere`() {
        val result = convert("Riverlight\nThe Invented Band\nKey: C\n\nAm     C\nHello world")
        assertTrue(result.startsWith("{title: Riverlight}\n{key: C}\n{artist: The Invented Band}\n\n"), result)
        assertFalse("{artist" in convert("Riverlight\nDown along the water\n\nAm     C\nHello world"))
    }

    @Test
    fun `an artist longer than the title is read as one where its capitals show a name`() {
        assertEquals("Lantern Road" to "Kitchen Table Band", headerOf("Lantern Road\nKitchen Table Band\n\n$VERSE"))
        assertEquals("Lantern Road" to "Kitchen Table Band", headerOf("Lantern Road\r\nKitchen Table Band\r\n\r\nCapo 2\r\n\r\n${VERSE.replace("\n", "\r\n")}"))
        assertEquals("Lantern Road" to "Kitchen Table Band", headerOf("Lantern Road\nKitchen Table Band\n[Verse 1]\n$VERSE"))
        assertEquals("Lantern" to "Leonard Kettle", headerOf("Lantern\nLeonard Kettle\n\n$VERSE"))
        assertEquals("Rain Riff" to "Florence and the Kettles", headerOf("Rain Riff\nFlorence and the Kettles\n\n$VERSE"))
        assertEquals("Eső" to "Kispál és a Borz", headerOf("Eső\nKispál és a Borz\n\n$VERSE"))
        assertEquals("ФОНАРЬ" to "Кухонный Оркестр", headerOf("ФОНАРЬ\nКухонный Оркестр\n\n$VERSE"))
    }

    @Test
    fun `a credit a blank line below the title is the song’s artist and no line of it`() {
        assertEquals("{title: Lantern Road}\n{artist: John Smith}\n\n[Am]Hello [C]world\n", convert("Lantern Road\n\nby John Smith\n\n$VERSE"))
        for (credit in listOf("by John Smith\n\nCapo 2\nKey: C\n\n[Verse 1]\n", "By John Smith\nKey: C\n\n", "\n\nby John Smith\n[Verse 1]\n")) {
            val result = convert("Lantern Road\n\n$credit$VERSE")

            assertEquals("Lantern Road" to "John Smith", ChordProParser.parseMetadata(result).let { it.title to it.artist }, result)
            assertFalse("y John Smith" in result, result)
        }
        assertEquals("Lantern Road" to "Adele", headerOf("Lantern Road\n\nby Adele\n\n$VERSE"))
        assertEquals("Lantern Road" to "the Kettles", headerOf("Lantern Road\n\nby the Kettles\n\n$VERSE"))
        val typed = listOf(ChordSheet.Line(listOf(span("Lantern Road", 0.0, 24.0, size = 2.0, bold = true)))) +
            ChordSheet.ofPlainText("\nby John Smith\n\n$VERSE").pages.single().lines
        assertEquals(
            "{title: Lantern Road}\n{artist: John Smith}\n\n[Am]Hello [C]world\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(typed)))).single(),
        )
    }

    @Test
    fun `an artist of one lowercase word is read right under the title`() {
        assertEquals("Lantern Road" to "deadmau5", headerOf("Lantern Road\nby deadmau5\n\n$VERSE"))
        val sung = convert("Lantern Road\nby myself\n\nAm     C\nwhere the lanterns burn")
        assertTrue("{artist" !in sung && "by myself\n" in sung, sung)
    }

    @Test
    fun `a lyric that begins with by is never the artist and stays in the song`() {
        val sung = listOf("By the rivers of Babylon", "by the rivers of Babylon", "By and by", "By myself", "By Galway Bay", "By The Rivers Of Babylon", "Music by the river")
        for (line in sung) for (under in listOf("\n\n", "\n[Verse 1]\n")) {
            val result = convert("Lantern Road\n\n$line$under$VERSE")

            assertFalse("{artist" in result, result)
            assertTrue("$line\n" in result, result)
        }
        for (line in listOf("By the rivers of Babylon", "by the rivers of Babylon", "By and by", "By myself", "Music by the river")) {
            val result = convert("Down by the Lantern Road\n$line\n\n$VERSE")

            assertFalse("{artist" in result, result)
            assertTrue("$line\n" in result, result)
        }
        val lowercase = convert("Lantern Road\n\nby Galway Bay\n\nAm     C\nwhere the lanterns burn")
        assertTrue("{artist" !in lowercase && "by Galway Bay\n" in lowercase, lowercase)
        val stanza = convert("Lantern Road\n\nby John Smith\nI was found\n\n$VERSE")
        assertTrue("{artist" !in stanza && "by John Smith\n" in stanza, stanza)
    }

    @Test
    fun `a rule or an address or a tuning or who tabbed the song is no artist and what is written stays under its title`() {
        for (line in listOf("----------------", "www.chordsite.com", "Drop D tuning", "Tabbed by John Smith", "~~~", "1. Down the road", "(6) kyt", "G D C 3 G")) {
            val result = convert("Lantern Road by Night\n$line\n\n$VERSE")

            assertTrue(result.startsWith("{title: Lantern Road by Night}\n"), result)
            assertFalse("{artist" in result, result)
            assertEquals(line.any(Char::isLetter), "$line\n" in result, result)
        }
        assertEquals("Lantern Road" to "The 1980", headerOf("Lantern Road\nThe 1980\n\n$VERSE"))
        assertEquals("Lantern Road" to null, headerOf("Lantern Road\nTabbed by John Smith\n\n$VERSE"))
    }

    @Test
    fun `a longer line under the first that may as well be sung stays in the song`() {
        val sung = listOf(
            "Lantern road" to "Leading all of us back home",
            "Lantern road" to "Mood: Slow Waltz Nights",
            "Oh Lord" to "I am on my way to you",
            "Oh Lord" to "Here am I",
            "OH LORD" to "I KNOW YOU ARE WITH ME TONIGHT",
            "Rain" to "Falling down again",
            "Rain" to "Forever",
            "lantern road" to "kitchen table band",
            "\u05d1\u05d5\u05e7\u05e8 \u05d8\u05d5\u05d1" to "\u05d0\u05e0\u05d9 \u05d4\u05d5\u05dc\u05da \u05dc\u05d1\u05d3 \u05d1\u05e8\u05d7\u05d5\u05d1 \u05d1\u05dc\u05d9\u05dc\u05d4 \u05d4\u05e7\u05e8",
            "ランタン" to "ひとりでよるのみちをあるく",
        )
        for ((first, second) in sung) for (under in listOf("\n\n", "\n[Chorus]\n")) {
            val result = convert("$first\n$second$under$VERSE")

            assertFalse("{title" in result || "{artist" in result, result)
            assertTrue("$first\n$second\n" in result, result)
        }
    }

    @Test
    fun `a title and its artist over a tab or a grid are its header`() {
        val staff = "e|--0--2--3--|\nB|--1--3--0--|\nG|--0--2--0--|\nD|--2--0--0--|\nA|--3-----2--|\nE|--------3--|"

        assertEquals("{title: Rain Riff}\n{artist: Kitchen Table Band}\n\n{start_of_tab}\n$staff\n{end_of_tab}\n", convert("Rain Riff\nKitchen Table Band\n\n$staff"))
        assertTrue(convert("Rain Riff\nKitchen Table Band\n\n| G . . . | C . . . |").startsWith("{title: Rain Riff}\n{artist: Kitchen Table Band}\n"))
    }

    @Test
    fun `chord shapes listed over the song are neither its title nor its artist`() {
        val result = convert("Cm5+: x36543\nCm6:  x375xx\n\nAm     C\nHello world")

        assertFalse("{title" in result || "{artist" in result, result)
        assertEquals(2, result.lines().count { it.startsWith("{define: Cm") }, result)
    }

    @Test
    fun `a caller that knows the title has the first lines read as lines`() {
        val text = "Hum along softly now\nG        D\nWalking down the road"

        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), guessesTitle = false).single()

        assertFalse("{title" in result, result)
        assertTrue(result.startsWith("Hum along softly now\n[G]Walking [D]down the road"), result)
        assertTrue(convert(text).startsWith("{title: Hum along softly now}"))
    }

    @Test
    fun `marked chord rows are set as marked`() {
        assertEquals(
            "[G]Walking down the road\n[Do]Sing[Re]ing\nG   D",
            ChordSheetConverter.setChordRows("G\nWalking down the road\nDo  Re\nSinging\nG   D", setOf(0, 2)),
        )
    }

    @Test
    fun `chord rows written in brackets over the lyrics are chord rows`() {
        val sheet = "Riverlight\n\n[Verse 1]\n[G]     [D]\nDown by the river\nWe sang until the morning came\nAnd nobody was tired\n[Am7]\nCarry me over"
        val result = convert(sheet)

        assertTrue("[G]Down by [D]the river" in result, result)
        assertTrue("[Am7]Carry me over" in result, result)
        assertEquals(
            "[G]Down by [D]the river\nWe sang until morning\nAnd nobody slept",
            ChordSheetConverter.convertFragment("[G]     [D]\nDown by the river\nWe sang until morning\nAnd nobody slept"),
        )
    }

    @Test
    fun `chord rows written in brackets are chord rows where every lyric has one and no heading stands among them`() {
        val result = convert(
            "Riverlight\n\n[G]  [D]  [Em]  [C]\n\n[G]     [D]\nDown by the river\n[Em]     [C]\nLight on the water\n\n" +
                "[G]     [D]\nWe sang until morning\n[Em]     [C]\nCarry me over",
        )

        assertTrue(result.startsWith("{title: Riverlight}\n"), result)
        assertTrue("[G] [D] [Em] [C]\n" in result, result)
        assertTrue("[G]Down by [D]the river\n[Em]Light on [C]the water" in result, result)
    }

    @Test
    fun `ChordPro whose chords stand apart from the words stays as written`() {
        listOf(
            "Riverlight\n[G] [D] [Em] [C]\n[G] [D]\n\n[C] [G]",
            "Verse 1\n[G] [D] [Em]\nChorus\n[C] [G]",
            "[G] [D] [Em]\nx2\n[C] [G]",
            "[C]\nDown by the river",
            "[G] Down by the [D] river\n[Em] Light on the [C] water",
            "{title: Riverlight}\n[G]     [D]\nDown by the river\n[Em]     [C]\nLight on the water",
        ).forEach { text -> assertEquals(listOf(text), ChordSheetConverter.convert(ChordSheet.ofPlainText(text))) }
    }

    @Test
    fun `bracketed chord rows over lyrics are set into them by an import and left as written by a paste into a song`() {
        val sheet = "[G]     [D]\nDown by the river\n[Em]     [C]\nLight on the water"

        assertEquals("[G]Down by [D]the river\n[Em]Light on [C]the water\n", convert(sheet))
        assertTrue(ChordSheetConverter.isChordPro(sheet))
        assertEquals(null, ChordSheetConverter.convertFragment(sheet))
    }

    @Test
    fun `a text with one line only ChordPro writes keeps its rows of bracketed chords as written`() {
        listOf(
            "[G]     [D]\nDown by the river\n[Em]     [C]\nLight on the water\n[G] We sang until [D] morning\n[Em] Carry me [C] over\n[G] All the [D] way",
            "[Am]  [G]  [*stop]\nDown by the river\n[C]   [D]\nLight on",
            "[Am]  [G]\nDown by the river\n[C]   [D]\nLight on\n[*stop]\n[G]  [D]\n[C]  [D]",
            "[Am]  [G]\nDown by the river\n[C]   [D]\nLight on\n[Am] [G]\nWe sang until morning",
        ).forEach { text -> assertEquals(listOf(text), ChordSheetConverter.convert(ChordSheet.ofPlainText(text))) }
    }

    @Test
    fun `bracketed chords played without words are no chord row over the line under them`() {
        listOf(
            "[Am]  [G]\n(repeat)\n[C]  [D]\nx2 times",
            "[Am]  [G]\nPlay 2x\n[C]  [D]\n# Quietly now",
            "[G] [D] [Em]\nSolo guitar",
            "[G]  [D]  [Em]\nSolo guitar",
            "[Am] [G]\nDown by the river\n[C] [D]\nLight on the water",
            "[Am]\nDown by the river\n[C]\nLight on the water",
        ).forEach { text ->
            assertEquals(listOf(text), ChordSheetConverter.convert(ChordSheet.ofPlainText(text)))
            assertEquals(null, ChordSheetConverter.convertFragment(text))
        }
    }

    @Test
    fun `headings pasted with no words under them stay words`() {
        listOf("Chorus", "Chorus:", "Verse 2", "Verse 2\n", "Chorus\n\nVerse 2\n\nChorus", "Paper boat on the river\n\nChorus").forEach { pasted ->
            assertEquals(null, ChordSheetConverter.convertFragment(pasted, readsHeadingsAlone = true), pasted)
        }
    }

    @Test
    fun `beside a heading in brackets one within a stanza is read as it is with no headings read alone`() {
        listOf(
            "[Verse 1]\nPaper boat on the river\nChorus\nSing it loud and clear",
            "[Verse 1]\nPaper boat on the river\nChorus:\nSing it loud and clear\nSolo\nGoing down",
        ).forEach { pasted ->
            val converted = ChordSheetConverter.convertFragment(pasted)!!
            assertTrue("{start_of_chorus: Chorus}\nSing it loud and clear" in converted, converted)
            assertEquals(converted, ChordSheetConverter.convertFragment(pasted, readsHeadingsAlone = true))
        }
    }

    @Test
    fun `a heading in any language names its section in lyrics as over chords`() {
        listOf(
            "Chorus", "Refrén", "Refren", "Refrain", "Estribillo", "Ritornello", "פזמון", "Refrão", "Refrén 1", "Приспів", "Refrein", "Ρεφρέν", "ترجیع‌بند",
        ).forEach { heading ->
            val chorded = ChordSheetConverter.convertFragment("$heading\nG       D\nPaper boat on the river")
            val bare = ChordSheetConverter.convertFragment("$heading\nPaper boat on the river", readsHeadingsAlone = true)
            val plain = chorded?.replace("[G]", "")?.replace("[D]", "")
            assertEquals(plain?.takeIf { heading.any(Char::isDigit) }, bare, heading)
            assertEquals(plain, ChordSheetConverter.convertFragment("$heading:\nPaper boat on the river", readsHeadingsAlone = true), heading)
            assertEquals(null, ChordSheetConverter.convertFragment("$heading\nPaper boat on the river"), heading)
        }
    }

    @Test
    fun `letters in brackets naming the parts of a sheet with plain chord rows are no chords`() {
        val result = convert("Riverlight\n\n[A]\nDown by the river side\nWe sang until the morning came\n\n[B]\nG       Em7\nCarry me over the water\n\n[A]\nDown by the river again\nWe sang")

        assertTrue("[G]Carry me [Em7]over the water" in result, result)
        assertFalse("[A]" in result, result)
    }

    @Test
    fun `a lone chord name in brackets on a line of its own is text`() {
        val result = convert("Riverlight\n\nThe letters below name the notes\nthat every part ends on\nand nothing else is said\n[C]\nabout them here")

        assertFalse("[C]" in result, result)
    }

    @Test
    fun `a marked chord row keeps its chords where a word among them is none`() {
        assertEquals(
            "[G]Walking [*D/F#m]down the [C]road",
            ChordSheetConverter.setChordRows("G       D/F#m    C\nWalking down the road", setOf(0)),
        )
        assertEquals("[*bridge:] [G] [D] [*then] [C]", ChordSheetConverter.setChordRows("bridge: G  D  then C", setOf(0)))
        assertEquals("Pace: G  Slowly\nWalking", ChordSheetConverter.setChordRows("Pace: G  Slowly\nWalking", setOf(0)))
    }

    @Test
    fun `a marked chord row of many notes is read in time in proportion to it`() {
        assertTakesTimeInProportion(wholeSize = 64_000, inputOf = { size -> "G then ".repeat(size) }) { ChordSheetConverter.setChordRows(it, setOf(0)) }
    }

    @Test
    fun `punctuation around the chords of a marked chord row is left out`() {
        assertEquals(
            "[G]Walking [D7]down the [C]ro[Am]ad",
            ChordSheetConverter.setChordRows("G.      D7.      C.Am.\nWalking down the road", setOf(0)),
        )
        assertEquals("[G] [A] [D] [E(add9)]", ChordSheetConverter.setChordRows("G,  (A  D  E(add9))", setOf(0)))
    }

    @Test
    fun `a lyrics-only paste with headings gets its title`() {
        val result = convert("Riverlight\n\n[Verse 1]\nThe river runs\nbeside the road\nall the way\nback home")
        assertTrue(result.startsWith("{title: Riverlight}\n\n{start_of_verse: Verse 1}\nThe river runs"), result)
    }

    @Test
    fun `a title and its credit straight over the first heading are read as the header`() {
        val result = convert("Blowin in the Wind\nBob Dylan\n[Verse 1]\nG    C\nHow many roads")
        assertTrue(result.startsWith("{title: Blowin in the Wind}\n{artist: Bob Dylan}"), result)
        assertEquals("Verse 1", (ChordProParser.parse(result).blocks.first { it is ChordProBlock.Section } as ChordProBlock.Section).label, result)
    }

    @Test
    fun `two lines straight over a chord row or a stanza straight over a heading are no header`() {
        assertFalse("{title" in convert("Hello there my friend\nfriend\nAm     C\nHello world"))
        val stanza = convert("Amazing grace, how sweet the sound\nThat saved a wretch like me\n[Chorus]\nG  C\nI once was lost")
        assertFalse("{title" in stanza, stanza)
        assertTrue("Amazing grace, how sweet the sound\nThat saved a wretch like me\n" in stanza, stanza)
    }

    @Test
    fun `a chord summary line is not a title`() {
        assertFalse(convert("Chords used: G D Em C\n\n[Verse]\nAm     C\nHello world").contains("{title"))
        assertFalse(convert("Chords\n\nAm     C\nHello world").contains("{title"))
    }

    @Test
    fun `a lyric line that looks like a title is left alone without structure`() {
        assertEquals("Riverlight\n\nThe river runs\nbeside the road\nall the way\nback home\n", convert("Riverlight\n\nThe river runs\nbeside the road\nall the way\nback home"))
    }

    @Test
    fun `capo in Roman numerals and spelled-out capo lines become the header`() {
        for (line in listOf("Capo: II", "Capo on 2nd fret", "Capo II", "Capo: IV fret", "Kapo 2")) {
            assertTrue(convert("$line\nAm     C\nHello world").startsWith("{capo: ${if ("IV" in line) 4 else 2}}\n"), line)
        }
        assertTrue(convert("Cejilla: 3\nAm     C\nHello world").startsWith("{capo: 3}\n"))
        assertTrue(convert("Tempo: 120bpm\nAm     C\nHello world").startsWith("{tempo: 120}\n"))
        assertTrue(convert("BPM: 96\nAm     C\nHello world").startsWith("{tempo: 96}\n"))
    }

    @Test
    fun `key lines of the European chord sites become the header`() {
        for ((line, key) in listOf("Tom: G" to "G", "Tono: Sol" to "Sol", "Tonart: H" to "H", "Key of G" to "G", "Tonalit\u00e9: Sol" to "Sol")) {
            val result = convert("$line\nAm     C\nHello world")
            assertTrue(result.startsWith("{key: $key}\n"), result)
        }
    }

    @Test
    fun `a metadata line whose value cannot be read stays a line of text`() {
        for (line in listOf("Capo: see below", "Capo: I don't use one")) {
            val result = convert("Verse 1\n$line\nAm     C\nHello world")
            assertTrue(result.startsWith("{start_of_verse: Verse 1}\n$line\n"), result)
            assertFalse("{capo" in result, result)
        }
        assertEquals("[Am]Hello [C]world\n", convert("No capo\nAm     C\nHello world"))
    }

    @Test
    fun `a lyric that starts with a key word is not metadata`() {
        for (line in listOf("Key of my heart", "Tono y fuerza")) {
            assertEquals("{start_of_verse: Verse 1}\n$line\n[Am]Hello [C]world\n{end_of_verse}\n", convert("Verse 1\n$line\nAm     C\nHello world"))
        }
    }

    @Test
    fun `a chord row may end in a parenthesized playing note`() {
        assertEquals("[G]I walked alone [D]until the dawn (let ring)\n", convert("G              D               (let ring)\nI walked alone until the dawn"))
        assertEquals("[G]Hello [D]world\n[Am]Hold on (hold)\n", convert("G     D\nHello world\nAm      (hold)\nHold on"))
        assertEquals("[G]One [D]two [Em]three [C]four (palm mute)\n", convert("G   D   Em    C     (palm mute)\nOne two three four"))
        assertEquals("{comment: Outro}\n[Am] [*hold]\n", convert("[Outro]\nAm (hold)"))
        assertTrue(convert("Verse 1\nC     G\nHello world\n\nOutro\nG (fade out)").endsWith("{comment: Outro}\n[G] [*fade out]\n"))
    }

    @Test
    fun `the playing note of a chord row over nothing is an annotation on that row`() {
        assertEquals("[G] [D] [*let ring]\n", convert("G   D   (let ring)"))
        assertEquals("[G] [D] [*let (ring)]\n", convert("G   D   (let [ring])"))
        val line = (ChordProParser.parse(convert("G   D   (let ring)")).blocks.single() as ChordProBlock.Section).lines.single() as ChordProLine.Lyrics
        assertTrue(line.text.isBlank())
    }

    @Test
    fun `a starred chord is the chord`() {
        val result = convert("Em             C*\nThe river runs beside the road\n\n*C played with open G")
        assertTrue(result.startsWith("[Em]The river runs [C]beside the road\n"), result)
        assertTrue(result.endsWith("*C played with open G\n"), result)
    }

    @Test
    fun `trailing dots are furniture`() {
        assertEquals("[G]Hello [D]world\n", convert("G     D   ...\nHello world"))
        assertEquals("[G] [D] ...\n", convert("G  D ..."))
    }

    @Test
    fun `isChordLine stays strict about stars and notes`() {
        assertFalse(ChordSheetConverter.isChordLine("Em C*"))
        assertFalse(ChordSheetConverter.isChordLine("G D (let ring)"))
    }

    @Test
    fun `a parenthesized note does not make the sheet one of parenthesized chords`() {
        val result = convert("G              D               (let ring)\nI walked alone until the dawn\nand then (Am) I sang\nwith (my) friends (all) night")
        assertTrue("and then (Am) I sang" in result, result)
    }

    @Test
    fun `an unaligned chord row is written above a much longer lyric`() {
        assertEquals("[G] [D] [Em] [C]\nThe river runs beside the old mill road\n", convert("G D Em C\nThe river runs beside the old mill road"))
        assertEquals("[Am]Hel[C]lo world\n", convert("Am C\nHello world"))
    }

    @Test
    fun `a measured chord row stays merged over a long lyric`() {
        val chords = ChordSheet.Line(listOf(span("G", 0.0, 6.0), span(" ", 6.0, 9.0), span("C", 60.0, 66.0), span(" ", 66.0, 69.0), span("G", 150.0, 156.0)))
        val lyric = ChordSheet.Line(listOf(span("Amazing grace how sweet the sound", 0.0, 198.0)))
        val result = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(listOf(chords, lyric))))).single()
        assertTrue(result.startsWith("[G]Amazing"), result)
        assertEquals(3, Regex("\\[[GC]]").findAll(result).count(), result)
        assertFalse("[G] [C] [G]" in result, result)
    }

    @Test
    fun `a paste with a blank line after every line is read as single-spaced`() {
        val result = convert("G     D\n\nHello world\n\nEm   C\n\nSing along\n\n\nG      D\n\nSecond verse")
        assertEquals("[G]Hello [D]world\n[Em]Sing [C]along\n\n[G]Second [D]verse\n", result)
    }

    @Test
    fun `a lettered list in prose is not a chord row`() {
        assertEquals("Options:\nA B C D\nPick one of them.\n", convert("Options:\nA B C D\nPick one of them."))
        assertTrue("[A] [B] [C] [D]\nPick one of them." in convert("Am     F\nHello world\nA B C D\nPick one of them."))
    }

    @Test
    fun `the lines a lyrics site injects into a copy are left out`() {
        val result = convert("[Verse 1]\nThe river runs\nbeside the road\n\nYou might also like\n\nall the way home\n\n[Chorus]\nSing it loud\nsing it long\n12Embed")
        assertFalse("You might also like" in result, result)
        assertFalse("Embed" in result, result)
        assertTrue(result.endsWith("{start_of_chorus: Chorus}\nSing it loud\nsing it long\n{end_of_chorus}\n"), result)
        assertFalse("\n\n\n" in result, result)
    }

    @Test
    fun `a poem that ends in Embed is left alone`() {
        assertEquals("The words we keep\nthe lines we write\nthe things we hold\nEmbed\n", convert("The words we keep\nthe lines we write\nthe things we hold\nEmbed"))
    }

    @Test
    fun `a share count glued to the last lyric is cut off`() {
        assertTrue(convert("[Chorus]\nSing it to the end12Embed").contains("Sing it to the end\n{end_of_chorus}"))
        assertTrue(convert("[Chorus]\nSing it to the end.Embed").contains("Sing it to the end.\n{end_of_chorus}"))
        assertTrue(convert("[Chorus]\nThis is what we Embed").contains("This is what we Embed\n{end_of_chorus}"))
    }

    @Test
    fun `a fragment’s chord rows are set into the lyrics under them`() {
        assertEquals("[Am]Hello [C]world\nsecond line", ChordSheetConverter.convertFragment("Am     C\nHello world\nsecond line"))
    }

    @Test
    fun `a fragment’s chord row with no lyrics under it is bracketed on its own line`() {
        assertEquals("[G] [D] [Em]\n\n[Am]Hello [C]world\n", ChordSheetConverter.convertFragment("G  D  Em\n\nAm     C\nHello world\n"))
    }

    @Test
    fun `a fragment’s headings become sections and its first line is no title`() {
        assertEquals(
            "My Song Title\n{start_of_verse: Verse 1}\n[Am]Hello [C]world\n{end_of_verse}",
            ChordSheetConverter.convertFragment("My Song Title\nVerse 1:\nAm     C\nHello world"),
        )
        assertEquals(
            "{start_of_chorus: Chorus}\n[C] [G] [D]\nSing it loud\n{end_of_chorus}",
            ChordSheetConverter.convertFragment("Chorus: C G D\nSing it loud"),
        )
    }

    @Test
    fun `a fragment’s closing line break comes after the section it opened`() {
        assertEquals(
            "{start_of_chorus: Chorus}\n[G]Sing it [D]loud\n{end_of_chorus}\n",
            ChordSheetConverter.convertFragment("Chorus:\nG       D\nSing it loud\n"),
        )
    }

    @Test
    fun `a fragment’s metadata lines stay lines of text`() {
        assertEquals("Capo 2\n[Am]Hello [C]world", ChordSheetConverter.convertFragment("Capo 2\nAm     C\nHello world"))
    }

    @Test
    fun `a fragment’s prose cannot become markup`() {
        assertEquals("[G]Sing [C]along\n(a note) {stays}", ChordSheetConverter.convertFragment("G    C\nSing along\n[a note] {stays}"))
    }

    @Test
    fun `a fragment that is ChordPro already or has no chord row is not converted`() {
        assertEquals(null, ChordSheetConverter.convertFragment("[Am]Hello [C]world\nsecond line"))
        assertEquals(null, ChordSheetConverter.convertFragment("{start_of_verse}\nHello\n{end_of_verse}"))
        assertEquals(null, ChordSheetConverter.convertFragment("A long time ago\nin a galaxy far away"))
    }

    @Test
    fun `a fragment of lyrics with bracketed headings is converted though it has no chords`() {
        assertEquals(
            "{start_of_verse: Verse}\nAragorn and Boromir\nWhy so afraid\n\n{end_of_verse}\n{start_of_chorus: Chorus}\nAragorn and Boromir\n" +
                "{end_of_chorus}\n{start_of_verse: Verse 2}\nYour friends will wait\n{end_of_verse}",
            ChordSheetConverter.convertFragment("[Verse]\nAragorn and Boromir\nWhy so afraid\n\n[Chorus]\nAragorn and Boromir\n[Verse 2]\nYour friends will wait"),
        )
        assertEquals(null, ChordSheetConverter.convertFragment("Verse:\nA long time ago\nin a galaxy far away"))
    }

    @Test
    fun `a fragment in Latin or German notation keeps its chords as written`() {
        assertEquals("[Lam]1 4 [Re]5 [Mi]", ChordSheetConverter.convertFragment("Lam Re Mi\n1 4 5"))
        assertEquals("[am]Hello [H7]world", ChordSheetConverter.convertFragment("am     H7\nHello world"))
    }

    @Test
    fun `a fragment’s tabs and wide chord rows are placed by their columns`() {
        assertEquals("[Am]Hello   world [C]", ChordSheetConverter.convertFragment("Am\t\t\tC\nHello\tworld"))
        assertEquals("[Am]Hello [C]", ChordSheetConverter.convertFragment("Am            C\nHello"))
    }

    @Test
    fun `section labels printed in a margin column open the sections they label`() {
        val sheet = listOf(
            "        G            C",
            "V1      Amazing grace how sweet",
            "        D              G",
            "        the sound that saved",
            "        C            G",
            "Ch1     Oh happy day when Jesus",
            "        D              G",
            "        washed my sins away",
            "A2      Swing low sweet chariot",
        ).joinToString("\n")
        assertEquals(
            "{start_of_verse: V1}\n[G]Amazing grace [C]how sweet\n[D]the sound that [G]saved\n{end_of_verse}\n" +
                "{start_of_chorus: Ch1}\n[C]Oh happy day [G]when Jesus\n[D]washed my sins [G]away\n{end_of_chorus}\n" +
                "{start_of_verse: A2}\nSwing low sweet chariot\n{end_of_verse}\n",
            convert(sheet),
        )
    }

    @Test
    fun `a margin label cut off its monospace line still opens its section and keeps the others`() {
        fun line(baseline: Double, vararg spans: ChordSheet.Span) = ChordSheet.Line(spans.toList(), baseline = baseline)
        val page = ChordSheet.Page(
            listOf(
                line(100.0, span("G", 60.0, 66.0), span("C", 120.0, 126.0)),
                line(112.0, span("V1", 0.0, 12.0), span("Amazing grace how sweet", 60.0, 180.0)),
                line(124.0, span("Solo", 0.0, 20.0)),
                line(124.0, span("e|---0---2---|", 60.0, 144.0).copy(isMonospace = true)),
                line(136.0, span("B|---1---3---|", 60.0, 144.0).copy(isMonospace = true)),
                line(148.0, span("Ch1", 0.0, 16.0), span("Oh happy day", 60.0, 130.0)),
            ),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("{start_of_verse: V1}" in result, result)
        assertTrue("{start_of_chorus: Ch1}" in result, result)
        assertTrue("Solo" in result.substringBefore("e|---0"), result)
    }

    @Test
    fun `a control printed left of a monospace chord row is no margin label`() {
        fun line(baseline: Double, text: String, start: Double, isMonospace: Boolean = true) =
            ChordSheet.Line(listOf(span(text, start, start + text.length * 6.0).copy(isMonospace = isMonospace)), baseline = baseline)
        val page = ChordSheet.Page(
            listOf(
                line(100.0, "Change key", 0.0, isMonospace = false),
                line(100.0, "Cm      G", 120.0),
                line(112.0, "Hello there world", 120.0),
                line(124.0, "Change key", 0.0, isMonospace = false),
                line(124.0, "Cm      G", 120.0),
                line(136.0, "Another line of it", 120.0),
            ),
        )
        val result = ChordSheetConverter.convert(ChordSheet(listOf(page))).single()
        assertTrue("{start_of_" !in result, result)
    }

    @Test
    fun `margin labels I and O beside labels of a letter each are an intro and an outro - written as headings of no type are`() {
        val sheet = listOf(
            "        C            G",
            "I       Hum hum hum hum",
            "        G          C",
            "A1      Santa baby slip a sable",
            "        D                G",
            "B1      Think of all the fun",
            "        C              G",
            "O       Hurry down the chimney",
        ).joinToString("\n")
        assertEquals(
            "{comment: I}\n[C]Hum hum hum [G]hum\n{start_of_verse: A1}\n[G]Santa baby [C]slip a sable\n{end_of_verse}\n" +
                "{start_of_bridge: B1}\n[D]Think of all the [G]fun\n{end_of_bridge}\n\n{comment: O}\n[C]Hurry down the [G]chimney\n",
            convert(sheet),
        )
    }

    @Test
    fun `a margin label I beside II and III is the first verse`() {
        val sheet = listOf(
            "        C            G",
            "I       Amazing grace how sweet",
            "        G            C",
            "II      Through many dangers",
            "        D              G",
            "III     When we've been there",
        ).joinToString("\n")
        assertEquals(
            "{start_of_verse: I}\n[C]Amazing grace [G]how sweet\n{end_of_verse}\n{start_of_verse: II}\n[G]Through many [C]dangers\n{end_of_verse}\n" +
                "{start_of_verse: III}\n[D]When we've been [G]there\n{end_of_verse}\n",
            convert(sheet),
        )
    }

    @Test
    fun `margin labels beside a second column open its sections - measured against that column’s own body`() {
        fun column(index: Int, offset: Double, text: String) = ChordSheet.ofPlainText(text).pages.single().lines.map { line ->
            line.copy(spans = line.spans.map { it.copy(start = it.start + offset, end = it.end + offset) }, column = index)
        }
        val left = column(0, 0.0, "        G            C\nV1      Amazing grace how sweet\n        D              G\nCh1     the sound that saved")
        val right = column(1, 40.0, "        C            G\nV2      Oh happy day when Jesus\n        D              G\nCh2     washed my sins away")
        val page = ChordSheet.Page(left + right)
        assertEquals(
            listOf(
                "{start_of_verse: V1}\n[G]Amazing grace [C]how sweet\n{end_of_verse}\n{start_of_chorus: Ch1}\n[D]the sound that [G]saved\n{end_of_chorus}\n" +
                    "{start_of_verse: V2}\n[C]Oh happy day [G]when Jesus\n{end_of_verse}\n{start_of_chorus: Ch2}\n[D]washed my sins [G]away\n{end_of_chorus}\n",
            ),
            ChordSheetConverter.convert(ChordSheet(listOf(page))),
        )
    }

    @Test
    fun `a chord row reaching into the margin and a lone word left of the body stay where they are`() {
        assertEquals("[G]Amazing [C]grace\n[D]how [G]sweet\n", convert("G         C\n   Amazing grace\nD      G\n   how sweet"))
        assertEquals("Oh     happy day\nwhen Jesus washed\n", convert("Oh     happy day\n       when Jesus washed"))
    }

    @Test
    fun `a note printed before or between a row’s chords is an annotation where it stands`() {
        assertEquals("[*x]Now my [C]heart [G]cries out\n", convert("(x)    C     G\nNow my heart cries out"))
        assertEquals("[G]Because [*to v:]of the Lord [D]Jesus\n", convert("G       (to v:)     D\nBecause of the Lord Jesus"))
        assertEquals("[*x] [C] [G]\n", convert("(x)  C   G"))
    }

    @Test
    fun `an italic word among a row’s upright chords is an annotation where it stands - an italic chord or bar line staying what it is`() {
        fun line(vararg parts: Pair<String, Boolean>): ChordSheet.Line {
            var x = 0.0
            return ChordSheet.Line(parts.flatMap { (text, italic) -> text.map { c -> ChordSheet.Span(c.toString(), x, x + 6.0, 10.0, isItalic = italic).also { x += 6.0 } } })
        }
        fun convert(chords: ChordSheet.Line) = ChordSheetConverter.convert(
            ChordSheet(listOf(ChordSheet.Page(listOf(line("Song" to false), line("Am      F" to false), line("Hello there world" to false), chords, line("Sing it again and again" to false))))),
        ).single().substringAfter("world\n")
        assertEquals("[C]Sing it [G]again and [*twice]again\n", convert(line("C       G         " to false, "twice" to true)))
        assertEquals("[C]Sing it [G]again [D]and again\n", convert(line("C       " to false, "G" to true, "   " to false, "|" to true, " D" to false)))
    }

    @Test
    fun `dashes filling a chord’s width at the end of a lyric are left out - sung ones kept`() {
        assertEquals("[Am]tonight [G]\n", convert("Am       G\ntonight-----"))
        assertEquals("[Am]Oh [C]tonight-----\n", convert("Am C\nOh tonight-----"))
        assertEquals("[Am]Ah - - [G]-\n", convert("Am     G\nAh - - -"))
    }

    @Test
    fun `a copyright line ends up in the header wherever the page prints it`() {
        val body = (1..10).joinToString("\n") { "Am      G\nLine $it of the song" }
        val result = convert("Song\n\n$body\n\u00a9 2024 Someone")
        assertTrue(result.startsWith("{title: Song}\n{copyright: 2024 Someone}\n"), result)
        assertFalse("\u00a9" in result, result)
    }

    @Test
    fun `the part printed beside the title and the line centred under it are the subtitle`() {
        fun line(size: Double, vararg parts: Pair<String, Double>, bold: Boolean = false) = ChordSheet.Line(
            parts.flatMap { (text, x) -> text.mapIndexed { index, c -> span(c.toString(), x + index * size * 0.6, x + (index + 1) * size * 0.6, size, bold) } },
        )
        fun convert(vararg lines: ChordSheet.Line) = ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines.toList())))).single()
        val beside = convert(
            line(18.0, "Because of Jesus" to 235.0, "B29" to 542.0, bold = true),
            line(12.0, "G" to 61.0, "D" to 140.0),
            line(12.0, "You made a covenant with me" to 61.0),
        )
        assertTrue(beside.startsWith("{title: Because of Jesus}\n{subtitle: B29}\n\n[G]You made a"), beside)
        val centred = convert(
            line(20.0, "Santa Baby" to 258.0, bold = true),
            line(12.0, "Philip Springer, lyrics by Joan Javits" to 181.0),
            line(12.0, "Db6" to 64.0, "Fm7" to 136.0),
            line(12.0, "Santa baby, just slip a sable" to 64.0),
        )
        assertTrue(centred.startsWith("{title: Santa Baby}\n{subtitle: Philip Springer, lyrics by Joan Javits}\n\n[Db6]Santa"), centred)
        val flush = convert(
            line(20.0, "Santa Baby" to 64.0, bold = true),
            line(12.0, "Philip Springer, lyrics by Joan Javits" to 64.0),
            line(12.0, "Db6" to 64.0, "Fm7" to 136.0),
            line(12.0, "Santa baby, just slip a sable" to 64.0),
        )
        assertFalse("{subtitle" in flush, flush)
    }

    @Test
    fun `a name dated in parentheses under a centred title is its credit - a phrase in parentheses its subtitle`() {
        fun line(size: Double, text: String, x: Double, bold: Boolean = false) = ChordSheet.Line(
            text.mapIndexed { index, c -> span(c.toString(), x + index * size * 0.6, x + (index + 1) * size * 0.6, size, bold) },
        )
        fun convert(credit: String) = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    ChordSheet.Page(
                        listOf(
                            line(20.0, "Auld Lang Syne", 216.0, bold = true),
                            line(12.0, credit, 300.0 - credit.length * 3.6),
                            line(12.0, "G       D", 64.0),
                            line(12.0, "Should auld acquaintance be forgot", 64.0),
                        ),
                    ),
                ),
            ),
        ).single()

        assertTrue(convert("Robert Burns (1788)").startsWith("{title: Auld Lang Syne}\n{artist: Robert Burns}\n"), convert("Robert Burns (1788)"))
        assertTrue(convert("John Newton (1725\u20131807)").startsWith("{title: Auld Lang Syne}\n{artist: John Newton}\n"), convert("John Newton (1725\u20131807)"))
        assertTrue(convert("(The Ballad of 1788)").startsWith("{title: Auld Lang Syne}\n{subtitle: (The Ballad of 1788)}\n"), convert("(The Ballad of 1788)"))
        assertTrue(convert("Live at the Fillmore (1971)").startsWith("{title: Auld Lang Syne}\n{subtitle: Live at the Fillmore (1971)}\n"), convert("Live at the Fillmore (1971)"))
        assertTrue(convert("Extended Mix (1984)").startsWith("{title: Auld Lang Syne}\n{subtitle: Extended Mix (1984)}\n"), convert("Extended Mix (1984)"))
    }

    @Test
    fun `a Latin chord sheet is converted`() {
        val sheet = ChordSheet.ofPlainText("Key: Lam\n\nLam         Fa\nLa noche es larga\nDo             Sol\nY el camino es mio")
        val converted = ChordSheetConverter.convert(sheet).single()

        assertTrue("[Lam]La noche es [Fa]larga" in converted, converted)
        assertTrue("[Do]Y el camino es [Sol]mio" in converted, converted)
        assertEquals("La la la la\n", ChordSheetConverter.convert(ChordSheet.ofPlainText("La la la la")).single())
    }

    @Test
    fun `a few bold words set smaller than the lyrics are a label - opening the section they name or a verse under their own name`() {
        fun line(text: String, bold: Boolean = false, size: Double = 12.0) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 7.0, (index + 1) * 7.0, size, isBold = bold) })
        val lines = listOf(
            line("Song", bold = true, size = 20.0),
            line("V1", bold = true, size = 11.0),
            line("G         C", bold = true),
            line("Hello my old friend"),
            line("Pre-chorus", bold = true, size = 11.0),
            line("Am        F", bold = true),
            line("Almost there now"),
            line("Main riff", bold = true, size = 11.0),
            line("e|---0---3---|"),
            line("B|---1---1---|"),
            line("Chorus (twice)", bold = true, size = 11.0),
            line("C         G", bold = true),
            line("Sing it out loud"),
        )
        assertEquals(
            "{title: Song}\n\n{start_of_verse: V1}\n[G]Hello my [C]old friend\n{end_of_verse}\n{start_of_pre-chorus: Pre-chorus}\n" +
                "[Am]Almost the[F]re now\n{end_of_pre-chorus}\n{start_of_tab: Main riff}\ne|---0---3---|\nB|---1---1---|\n{end_of_tab}\n" +
                "{start_of_chorus: Chorus (twice)}\n[C]Sing it ou[G]t loud\n{end_of_chorus}\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a row of bars holding chords and beats is a grid and the rest of one a column wrapped too`() {
        assertEquals(
            "{start_of_grid}\n| G . . . | C . . . |\n| D . / . | G . . . |\nD . . . | G . . . |\n{end_of_grid}\n",
            convert("| G . . . | C . . . |\n| D . / . | G . . . |\nD . . . | G . . . |"),
        )
    }

    @Test
    fun `a grid keeps a margin label and a repeat count after it and its final bar and its voltas`() {
        assertEquals(
            "{start_of_grid}\nIntro |: Am . . . | C . G . :| x2\n| F . . . |1 % :|2 E7 . . . |.\n{end_of_grid}\n",
            convert("Intro |: Am . . . | C . G . :| x2\n| F . . . |1 % :|2 E7 . . . |."),
        )
    }

    @Test
    fun `a chord row with a word before its bars is still set over its lyric`() {
        assertEquals("[G]Hello [C]world [*x2]\n", convert("G   | C | x2\nHello world"))
        assertEquals("[G]Hello [C]world\n", convert("G     C   x342\nHello world"))
        assertEquals("[G]Hello [C]world\n", convert("G 2x  C\nHello world"))
    }

    @Test
    fun `a chord row opening with a bar line is a grid over its lyric which loses its indent`() {
        assertEquals(
            "{start_of_grid}\n| C . . . | Dm . . . |\n{end_of_grid}\nI follow the Moskva\n{start_of_grid}\n| Am | F |\n{end_of_grid}\n" +
                "Down to Gorky Park\n",
            convert("| C . . . | Dm . . . |\nI follow the Moskva\n| Am | F |\n  Down to Gorky Park"),
        )
    }

    @Test
    fun `a chord row over a lyric that only marks its bars after its first chord is set over the syllables`() {
        assertEquals(
            "[G]Hello [C]world\n",
            convert("G   | C |\nHello world"),
        )
    }

    @Test
    fun `a line alone in italics among plain lyrics is a comment while a run of italic lines is lyrics`() {
        fun line(text: String, italic: Boolean = false) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, 10.0, isItalic = italic) })
        val lines = listOf(
            line("Song"),
            line("Someone"),
            line("G         C"),
            line("Hello my old friend"),
            line("Here we go again"),
            line("last time slower", italic = true),
            line("G         C"),
            line("Sing it out loud"),
            line("One more time", italic = true),
            line("And once again", italic = true),
        )
        assertEquals(
            "Song\nSomeone\n[G]Hello my [C]old friend\nHere we go again\n{comment: last time slower}\n[G]Sing it ou[C]t loud\n\n" +
                "{start_of_chorus}\nOne more time\nAnd once again\n{end_of_chorus}\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a row a narrow column wrapped onto a row of its own continues the lyric above it - a capitalized one starts a line`() {
        fun line(text: String, column: Int, start: Double) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * 6.0, start + (index + 1) * 6.0, 10.0) }, column = column)
        val lines = listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0, isBold = true))),
            line("G         C", 0, 0.0),
            line("Hello darkness my old friend I've", 0, 0.0),
            line("come to talk with you again", 0, 0.0),
            line("Because a vision softly creeping", 0, 0.0),
            line("Left its seeds while I was", 1, 200.0),
            line("sleeping", 1, 200.0),
            line("And the vision that was planted", 1, 200.0),
        )
        assertEquals(
            "{title: Song}\n\n[G]Hello dark[C]ness my old friend I've come to talk with you again\nBecause a vision softly creeping\n" +
                "Left its seeds while I was sleeping\nAnd the vision that was planted\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a title row that is one word cut where its column ends goes on with that word on the row under it`() {
        fun title(text: String) = ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 15.0, (index + 1) * 15.0, 20.0, isBold = true) })
        fun line(text: String) = ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, 10.0) })
        fun convert(vararg titleRows: String) = ChordSheetConverter.convert(
            ChordSheet(listOf(ChordSheet.Page(titleRows.map(::title) + listOf(line("G         C"), line("Hello darkness my"))))),
        ).single().lines().first()
        assertEquals("{title: RIVER-SHE WALKS}", convert("RIVER-SH", "E WALKS"))
        assertEquals("{title: RIVER WALKS}", convert("RIVER", "WALKS"))
    }

    @Test
    fun `a column wraps at three of its type’s ems from the next one and a row’s first word takes the width of its chord`() {
        fun line(text: String, column: Int, start: Double) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * 6.0, start + (index + 1) * 6.0, 10.0) }, column = column)
        val lines = listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0, isBold = true))),
            line("G         C", 0, 0.0),
            line("Hello darkness my old friend I've", 0, 0.0),
            line("come to talk with you again", 0, 0.0),
            line("A vision softly creeping in", 0, 0.0),
            line("Cmaj7/G", 0, 0.0),
            line("on me", 0, 0.0),
            line("Left its seeds while I was", 1, 226.0),
            line("sleeping", 1, 226.0),
        )
        assertEquals(
            "{title: Song}\n\n[G]Hello dark[C]ness my old friend I've come to talk with you again\nA vision softly creeping in [Cmaj7/G]on me\n" +
                "Left its seeds while I was sleeping\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a capitalized row goes on the lyric above it where a narrow column broke that lyric at a space it kept`() {
        fun line(text: String, column: Int, start: Double) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * 6.0, start + (index + 1) * 6.0, 10.0) }, column = column)
        val lines = listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0, isBold = true))),
            line("G         C", 0, 0.0),
            line("Hello darkness my old friend I've", 0, 0.0),
            line("come to talk with you again in ", 0, 0.0),
            line("London town", 0, 0.0),
            line("Because a vision softly creeping", 0, 0.0),
            line("Left its seeds while I was", 1, 220.0),
            line("Sleeping with the vision", 1, 220.0),
        )
        assertEquals(
            "{title: Song}\n\n[G]Hello dark[C]ness my old friend I've come to talk with you again in London town\n" +
                "Because a vision softly creeping\nLeft its seeds while I was\nSleeping with the vision\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a capitalized row starts a line where the sheet ends its every line in a space`() {
        fun line(text: String, column: Int, start: Double) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * 6.0, start + (index + 1) * 6.0, 10.0) }, column = column)
        val lines = listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0, isBold = true))),
            line("G         C", 0, 0.0),
            line("Paper boat upon the river going ", 0, 0.0),
            line("Lantern in the window ", 0, 0.0),
            line("Down to the sea ", 0, 0.0),
            line("Home again by morning ", 1, 214.0),
        )
        assertEquals(
            "{title: Song}\n\n[G]Paper boat [C]upon the river going\nLantern in the window\nDown to the sea\nHome again by morning\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single().replace(Regex(" +\n"), "\n"),
        )
    }

    @Test
    fun `no-break spaces padding a lyric under a wide chord are left out and those only separating words are kept`() {
        fun line(text: String) = ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), index * 6.0, (index + 1) * 6.0, 10.0) })
        fun chords(vararg chords: Pair<String, Double>) = ChordSheet.Line(
            chords.flatMap { (chord, x) -> chord.mapIndexed { index, c -> ChordSheet.Span(c.toString(), x + index * 6.0, x + (index + 1) * 6.0, 10.0, isBold = true) } },
        )
        val lines = listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0, isBold = true))),
            chords("Am" to 0.0, "Cmaj7" to 54.0, "G" to 90.0),
            line("Help you to\u00a0\u00a0\u00a0\u00a0day"),
            chords("G" to 12.0),
            line("I\u00a0come home"),
            chords("C" to 0.0, "Dsus4" to 36.0),
            line("Praise\u00a0\u00a0\u00a0\u00a0\u00a0"),
        )
        assertEquals(
            "{title: Song}\n\n[Am]Help you [Cmaj7]to[G]day\nI [G]come home\n[C]Praise[Dsus4]\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a column of short lines wraps a long one where a filled column of the same layout would`() {
        fun line(text: String, column: Int, start: Double) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * 6.0, start + (index + 1) * 6.0, 10.0) }, column = column)
        val lines = listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0, isBold = true))),
            line("G         C", 0, 0.0),
            line("Hello darkness my old friend I've", 0, 0.0),
            line("come to talk with you again", 0, 0.0),
            line("Left its seeds while I was", 1, 226.0),
            line("sleeping", 1, 226.0),
            line("And the vision", 2, 452.0),
        )
        assertEquals(
            "{title: Song}\n\n[G]Hello dark[C]ness my old friend I've come to talk with you again\nLeft its seeds while I was sleeping\n" +
                "And the vision\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a wrapped row’s first word takes the no-break spaces set after it along onto the row`() {
        fun line(text: String, column: Int, start: Double) =
            ChordSheet.Line(text.mapIndexed { index, c -> ChordSheet.Span(c.toString(), start + index * 6.0, start + (index + 1) * 6.0, 10.0) }, column = column)
        val lines = listOf(
            ChordSheet.Line(listOf(ChordSheet.Span("Song", 0.0, 80.0, 20.0, isBold = true))),
            line("G         C", 0, 0.0),
            line("Hello darkness my old friend I've", 0, 0.0),
            line("Because a vision softly came", 0, 0.0),
            line("home\u00a0\u00a0\u00a0\u00a0\u00a0", 0, 0.0),
            line("Left its seeds while I was", 1, 226.0),
        )
        assertEquals(
            "{title: Song}\n\n[G]Hello dark[C]ness my old friend I've\nBecause a vision softly came home\nLeft its seeds while I was\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    @Test
    fun `a credit under the title naming its words or music - longer than the title - is the song’s artist`() {
        fun convert(credit: String) = ChordSheetConverter.convert(
            ChordSheet(
                listOf(
                    ChordSheet.Page(
                        listOf(ChordSheet.Line(listOf(span("Hello", 0.0, 10.0, size = 2.0, bold = true))), ChordSheet.Line(listOf(span(credit, 0.0, 28.0, size = 1.0)))) +
                            ChordSheet.ofPlainText("Am    C\nHello world").pages.single().lines,
                    ),
                ),
            ),
        ).single()
        assertTrue(convert("Words: Frederic Weatherly").startsWith("{title: Hello}\n{artist: Frederic Weatherly}\n\n"), convert("Words: Frederic Weatherly"))
        assertTrue(convert("Lyrics and music: Somebody Else").startsWith("{title: Hello}\n{artist: Somebody Else}\n\n"))
        assertTrue(convert("Music by Somebody Else").startsWith("{title: Hello}\n{artist: Somebody Else}\n\n"))
    }

    @Test
    fun `a line between the title and the song’s key row is its artist - however long`() {
        val lines = listOf(ChordSheet.Line(listOf(span("Hello", 0.0, 10.0, size = 2.0, bold = true)))) +
            ChordSheet.ofPlainText("The Band With A Long Name\nKey: C\n\nAm    C\nHello world").pages.single().lines
        assertEquals(
            "{title: Hello}\n{key: C}\n{artist: The Band With A Long Name}\n\n[Am]Hello [C]world\n",
            ChordSheetConverter.convert(ChordSheet(listOf(ChordSheet.Page(lines)))).single(),
        )
    }

    private companion object {
        /** Verses in a quarter of the text whose conversion time is compared with the whole's. */
        const val QUARTER_LENGTH = 10_000

        /** Songs in a quarter of the lyrics-only book whose conversion time is compared with the whole's. */
        const val SONGBOOK_QUARTER = 500

        /** A chord row over its lyric, which makes a text a song. */
        const val VERSE = "Am     C\nHello world"
    }

    private fun headerOf(sheet: String) = ChordProParser.parseMetadata(convert(sheet)).let { it.title to it.artist }
}
