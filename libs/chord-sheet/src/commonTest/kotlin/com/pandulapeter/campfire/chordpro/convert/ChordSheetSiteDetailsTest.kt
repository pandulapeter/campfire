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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetSiteDetailsTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    @Test
    fun `a details block glued into one line becomes the header`() {
        val result = convert("Riverlight Chords by Someone\nTuning: E A D G B EKey: GCapo: No capo\n\n[Verse 1]\nG      C\nHello world")
        val metadata = ChordProParser.parse(result).metadata
        assertEquals("G", metadata.key)
        assertEquals(null, metadata.capo)
        assertFalse("Tuning" in result || "capo" in result.lowercase() || "{meta" in result, result)
        assertTrue("[G]Hello [C]world" in result, result)
    }

    @Test
    fun `a details row whose last value is on the line under its label is read as one row`() {
        val song = "\n\n[Verse]\nG      C\nHello world"
        val split = convert("Riverlight Chords by Someone\nTuning: E A D G B ECapo: \n2nd fret$song")
        assertEquals(convert("Riverlight Chords by Someone\nTuning: E A D G B ECapo: 2nd fret$song"), split)
        val metadata = ChordProParser.parse(split).metadata
        assertEquals("Riverlight", metadata.title)
        assertEquals("Someone", metadata.artist)
        assertTrue("{capo: 2}" in split, split)
        assertFalse("fret" in split || "Tuning" in split, split)
        // A page's crop starts at the row, the title read from the page's own header, as the import's crop does.
        val cropped = ChordSheetConverter.convert(
            sheet = ChordSheet.ofPlainText("Tuning: E A D G B ECapo: \n2nd fret\nSomeone - Riverlight$song"),
            guessesTitle = false,
            knownTitle = PageTitle("Riverlight", "Someone"),
        ).single()
        assertTrue("{capo: 2}" in cropped, cropped)
        assertFalse("fret" in cropped || "Tuning" in cropped || "Riverlight" in cropped, cropped)
        for ((label, value) in listOf("Capo:" to "II", "Key:" to "Em", "Tempo:" to "96 BPM", "Tempo:" to "96.5 bpm", "Time:" to "3/4", "Capo:" to "No capo")) {
            val result = convert("Riverlight\n$label\n$value$song")
            assertFalse(value in result.substringAfter("}\n\n"), result)
        }
    }

    @Test
    fun `a sung line under a details label with no value stays a line of the song`() {
        for ((label, lyric) in listOf("Capo:" to "2 hearts beating", "Key:" to "Hello my love", "Tuning: E A D G B ECapo:" to "Fret not my dear")) {
            val result = convert("Riverlight\n$label\n$lyric\n\n[Verse]\nG      C\nHello world")
            assertTrue(lyric in result, result)
            assertFalse("{capo" in result || "{key" in result, result)
        }
    }

    @Test
    fun `a glued block keeps a capo a tempo and a non-standard tuning`() {
        val result = convert("Song\nSomeone\nDifficulty: novice\nTuning: Eb Ab Db Gb Bb EbKey: EbCapo: 2nd fretTempo: 96\n\nG      C\nHello world")
        assertTrue(result.contains("{meta: tuning Eb Ab Db Gb Bb Eb}"), result)
        assertTrue(result.contains("{key: Eb}") && result.contains("{capo: 2}") && result.contains("{tempo: 96}"), result)
        assertFalse("novice" in result || "Difficulty" in result, result)
    }

    @Test
    fun `details on lines of their own become the header in every language the app ships`() {
        val cases = listOf(
            "Tuning: E A D G B E\nKey: Em\nCapo: 2nd fret" to "{key: Em}\n{capo: 2}\n",
            "Afinação: Padrão\nTom: G\nCapotraste na 2ª casa" to "{key: G}\n{capo: 2}\n",
            "Afinación: Estándar\nTono: Sol\nCejilla: 3" to "{key: Sol}\n{capo: 3}\n",
            "Stimmung: Standard\nTonart: G\nKapodaster: 0" to "{key: G}\n",
            "Accordage: Standard\nTonalité: Sol" to "{key: Sol}\n",
            "Accordatura: Standard\nTonalità: Sol\nCapotasto: nessuno" to "{key: Sol}\n",
            "Hangolás: Normál\nHangnem: G\nCapo: nincs" to "{key: G}\n",
            "Acordaj: Standard\nTonalitate: G\nCapodastru: fără" to "{key: G}\n",
            "Strój: Standardowy\nTonacja: G\nKapodaster: brak" to "{key: G}\n",
            "Ladění: Standardní\nTónina: G\nKapodastr: 2" to "{key: G}\n{capo: 2}\n",
        )
        for ((lines, header) in cases) {
            val result = convert("$lines\n\nG      C\nHello world")
            assertTrue(result.startsWith(header), "$lines\n---\n$result")
            assertTrue(result.endsWith("[G]Hello [C]world\n") && !result.contains("{meta"), result)
        }
        // A capo whose value names no fret and no "none" stays the line of text an unreadable one is.
        assertTrue(convert("Capo: no way\n\nG      C\nHello world").contains("Capo: no way"))
    }

    @Test
    fun `a Persian page’s details become the header with the value on its label’s line or the next`() {
        val song = "\n\nG      C\nHello world"
        // "Key: F sharp minor", "Tempo", "Meter", "Composer", and "Lyricist".
        val result = convert("گام: فا دیز مینور\nتمپو: 96\nمیزان: 6/8\nآهنگساز: Another\nترانه‌سرا: Someone$song")
        assertTrue(result.startsWith("{key: F#m}\n{tempo: 96}\n{time: 6/8}\n{composer: Another}\n{lyricist: Someone}\n"), result)
        for ((label, value) in listOf("گام:" to "سی بمل ماژور", "تمپو:" to "120", "ریتم:" to "3/4")) {
            val split = convert("Riverlight\n$label\n$value$song")
            assertFalse(value in split.substringAfter("}\n\n"), split)
        }
        assertTrue(convert("Riverlight\nگام:\nسی بمل ماژور$song").contains("{key: Bb}"))
        assertTrue(convert("گام: لا مینور\nکاپو: 2$song").startsWith("{key: Am}\n{capo: 2}\n"))
        // A rhythm or a bar named with no time signature is as likely sung.
        assertTrue(convert("ریتم: دل من$song").contains("ریتم: دل من"))
    }

    @Test
    fun `a Persian detail is read with either keyboard’s digits and letters`() {
        val details = listOf(
            "تمپو: ۱۲۰" to ("tempo" to "120"),
            "تمپو: ١٢٠" to ("tempo" to "120"),
            "کاپو: ۲" to ("capo" to "2"),
            "\u0643اپو: ۲" to ("capo" to "2"),
            "میزان: ۶/۸" to ("time" to "6/8"),
            "ر\u064aتم: ۶/۸" to ("time" to "6/8"),
            "۱۲۰ BPM" to ("tempo" to "120"),
            "گام: لا م\u064aنور" to ("key" to "Am"),
            "گام: ری ماژور" to ("key" to "D"),
            "آهنگ\u200cساز: Another" to ("composer" to "Another"),
            "آهنگ ساز: Another" to ("composer" to "Another"),
        )
        for ((line, detail) in details) assertEquals(detail, ChordSheetMetadata.metadata(line), line)
    }

    @Test
    fun `a Persian detail is read from the line under its label with either keyboard’s digits and letters`() {
        val song = "\n\nG      C\nHello world"
        for ((lines, directive) in listOf("تمپو:\n۱۲۰" to "{tempo: 120}", "ر\u064aتم:\u200f\n۳/۴" to "{time: 3/4}", "کاپو:\n۲" to "{capo: 2}")) {
            val result = convert("Riverlight\n$lines$song")
            assertTrue(directive in result, "$lines\n---\n$result")
        }
    }

    @Test
    fun `a direction mark beside a label’s colon is no part of its value`() {
        for (line in listOf("گام:\u200f لا مینور", "گام\u200f: لا مینور", "\u200fگام: لا مینور\u200f", "טונליות:\u200f Am", "טונליות: Am")) {
            assertEquals("key" to "Am", ChordSheetMetadata.metadata(line), line)
        }
    }

    @Test
    fun `a title and a year keep the letters and digits they were typed with`() {
        assertEquals("title" to "أغن\u064aة ٢٠٢٤", ChordSheetMetadata.metadata("Title: أغن\u064aة ٢٠٢٤"))
        assertEquals("year" to "۱۳۹۹", ChordSheetMetadata.metadata("Year: ۱۳۹۹"))
    }

    @Test
    fun `a capo of none is written as nothing`() {
        for (line in listOf("Capo: No capo", "Capo: none", "Capo: 0", "Capo: -", "Capotraste: Sem capotraste", "Kapodaster: ohne", "Sem capotraste")) {
            assertEquals("[G]Hello [C]world\n", convert("$line\nG      C\nHello world"), line)
        }
    }

    @Test
    fun `a time signature and the credits of the app’s languages become directives`() {
        val result = convert("Time signature: 6/8\nLetra y música: Someone\nComposição: Another\n\nG      C\nHello world")
        assertTrue(result.startsWith("{time: 6/8}\n{artist: Someone}\n{composer: Another}\n"), result)
        assertTrue(convert("Words and Music: Someone\n\nG      C\nHello world").startsWith("{artist: Someone}\n"))
        // A strumming pattern's beat (`Tempo 4: Batida`) is no tempo.
        assertTrue(convert("Tempo 96\n\nG      C\nHello world").startsWith("{tempo: 96}"))
        assertTrue(convert("Tempo 120 (swing)\n\nG      C\nHello world").contains("{tempo: 120"))
        assertTrue(convert("Tempo 120bpm\n\nG      C\nHello world").contains("{tempo: 120"))
        assertFalse(convert("Tempo 4/4\n\nG      C\nHello world").contains("{tempo"))
        assertFalse(convert("Tempo 4: Batida normal para baixo\n\nG      C\nHello world").contains("{tempo"))
        // A long song's composer credited under it, as Cifra Club credits every song, is read there too.
        val verses = List(12) { "G      C\nHello world\n" }.joinToString("\n")
        assertTrue(convert("$verses\n\nComposición: Another").contains("{composer: Another}"))
        assertTrue(convert("$verses\n\nComposition: Another").contains("{composer: Another}"))
        assertTrue(convert("$verses\n\nComposer: Another\nLyricist: Someone").contains("{lyricist: Someone}"))
        assertTrue(convert("$verses\n\nComposer: Another\nG      C\nHello again").contains("Composer: Another"))
    }

    @Test
    fun `a CCLI number is kept and the licence and terms are left out`() {
        val result = convert(
            "Verse 1\nG      C\nHello world\n\nCCLI Song # 1234567\n© 2010 Someone Music\n" +
                "For use solely with the SongSelect® Terms of Use. All rights reserved. www.ccli.com\nCCLI License # 7654321",
        )
        assertTrue(result.contains("{meta: ccli 1234567}") && result.contains("{copyright: 2010 Someone Music}"), result)
        assertFalse("SongSelect" in result || "7654321" in result, result)
    }

    @Test
    fun `a chord site’s chrome around the song is left out`() {
        val text = "Riverlight Chords by Someone\n1,234,567 views, added to favorites 3,210 times\nAuthor: someone [a] 1,234. 2 contributors total, " +
            "last edit on Mar 19, 2024\nCheck out the tab »\nAutoscroll\n\n[Verse 1]\nG      C\nHello world\n\nLast update: Mar 19, 2024\nTranspose\n" +
            "Simplify\nReport bad tab"
        val result = convert(text)
        assertEquals("Riverlight", ChordProParser.parse(result).metadata.title, result)
        for (word in listOf("views", "contributors", "Check out", "Autoscroll", "Last update", "Transpose", "Simplify", "Report")) {
            assertFalse(word in result, "$word\n$result")
        }
    }

    @Test
    fun `a transcriber’s credit before the song is the site’s and is left out in every language the app ships`() {
        val song = "\n\nG      C\nHello world"
        for (credit in listOf("Tabbed: Someone (someone@example.com)", "Transcribed by: Someone", "Transkription: Jemand", "Lejegyezte: Valaki", "Přepis: Někdo")) {
            val result = convert("Riverlight\nSomeone\n$credit$song")
            assertEquals("Riverlight", ChordProParser.parse(result).metadata.title, result)
            assertFalse(credit.substringBefore(':') in result, result)
        }
        // Between two lyric lines past the header's reach the same words are as likely sung.
        val verses = List(8) { "G      C\nHello world" }.joinToString("\n")
        assertTrue(convert("$verses\nTabbed: once more\nG      C\nHello again").contains("Tabbed: once more"))
    }

    @Test
    fun `glued counters and the save and interactive tab buttons over the song are left out`() {
        val result = convert("6,799 views201 saves\nSave\nInteractive tab\n\nG      C\nHello world\nSave\nG      C\nHello again")
        assertEquals("[G]Hello [C]world\nSave\n[G]Hello [C]again\n", result)
    }

    @Test
    fun `a list of the chords the song plays one a line is left out of the song`() {
        val song = "\n\n| Am Em | F C/H |\n\nAm      C\nHello world\nF       G\nHello again"
        val result = convert("Am\nC\n2fr\nF\nC/B\nG$song")
        assertTrue(result.startsWith("{start_of_grid}"), result)
        // Its label goes with it, in any language of the app.
        for (label in listOf("Chords in the song", "Akkordok a dalban", "Acordes:")) {
            assertTrue(convert("$label\nAm\nC\nF\nG$song").startsWith("{start_of_grid}"), label)
        }
        // A detail of the song right under the list leaves it a list, and is read as the detail it is.
        val keyed = convert("A#\nA#m\nAm\nC\nF\nG\nTono: C\nIntro\n\nF        Am\nNo te preocupes\nA#   A#m\nmi amor\nC        G\nla voy a ver")
        assertEquals("C", ChordProParser.parse(keyed).metadata.key, keyed)
        assertFalse(keyed.contains("[G]Tono") || keyed.contains("A#\n"), keyed)
        // A run naming a chord twice, one the song never plays, or one under a heading is the song's own.
        for (run in listOf("Am\nC\nAm", "Am\nC\nD", "Outro:\nAm\nC\nF")) {
            assertTrue(convert("$song\n\n$run").contains("[C]"), run)
            assertTrue(convert("$song\n\n$run").substringAfter("[G]").contains(run.lines().last()), run)
        }
    }

    @Test
    fun `an author’s credit glued to the site’s difficulty is the transcriber’s and goes with it`() {
        assertEquals("[G]Hello [C]world\n", convert("Author: someone [pro] 52Difficulty: Intermediate\n\nG      C\nHello world"))
        // Beside a detail of the song's own, the credit is as likely the song's author, so the line stays.
        assertTrue(convert("Author: John Newton Key: G\n\nG      C\nHello world").contains("John Newton"))
    }

    @Test
    fun `lyrics that only contain a details word are never eaten`() {
        for (line in listOf("Key to my heart", "Speed of sound", "Tuning in to you", "Simplify my life", "Author of my story", "Difficulty is my name")) {
            val result = convert("Verse 1\nG      C\nHello world\n$line\nG      C\nHello again")
            assertTrue(result.contains(line), result)
        }
        // A word of the chrome sung between two lyric lines is a lyric, and so is a song's author named alone.
        assertTrue(convert("Verse 1\nG      C\nHello world\nTranspose\nG      C\nHello again").contains("Transpose"))
        assertTrue(convert("Author: Isaac Watts\n\nG      C\nHello world").contains("Author: Isaac Watts"))
    }

    @Test
    fun `glued labels are cut apart only where a line opens with a details label`() {
        assertEquals(listOf("Tuning: E A D G B E", "Key: G", "Capo: No capo"), ChordSheetSiteDetails.parts("Tuning: E A D G B EKey: GCapo: No capo"))
        assertEquals(listOf("Key: G", "Capo: 2"), ChordSheetSiteDetails.parts("Key: G Capo: 2"))
        assertEquals(listOf("Artist: Someone Key: G"), ChordSheetSiteDetails.parts("Artist: Someone Key: G"))
        assertEquals(listOf("The Key: unlocked"), ChordSheetSiteDetails.parts("The Key: unlocked"))
    }

    @Test
    fun `a site’s capo picker and capo tip over the song are left out`() {
        val song = "\n\n[Verse]\nG      C\nHello world"
        val pickers = listOf(
            "Capo\nnincs\n1. bund\n2. bund\n3. bund\nKönnyebben megy: capo a 5. bundon, Em fogásokkal. Kipróbálom",
            "Capo\nNone\n1st fret\n2nd fret\nEasier: capo on the 5th fret with Em shapes. Try it",
            // A crop keeps any few of the options, and a picker's label may carry a colon, which reads no capo from it.
            "4. bund\n6. bund\n9. bund",
            "Capo:\n1. bund\n2. bund",
            "Capo:\nnincs\n1. bund",
        )
        for (picker in pickers) {
            val result = convert("Riverlight\n$picker$song")
            assertEquals("Riverlight", ChordProParser.parse(result).metadata.title, result)
            assertEquals(null, ChordProParser.parse(result).metadata.capo, result)
            for (word in listOf("Capo", "bund", "fret", "nincs", "None", "Easier")) assertFalse(word in result, "$word\n$result")
        }
    }

    @Test
    fun `a capo the song is played with is never taken for a site’s picker or tip`() {
        val song = "\n\n[Verse]\nG      C\nHello world"
        // A details field printed as a label over its single value stays, and a capo named in a sentence is read.
        for (details in listOf("CAPO\n2", "CAPO\nNone", "CAPO\n4th (optional)")) {
            val result = convert("Riverlight\n$details$song")
            for (line in details.lines()) assertTrue(line in result, "$line\n$result")
        }
        for (details in listOf("Play with a capo on the 3rd fret", "Standard tuning - capo on 3rd fret")) assertTrue("{capo: 3}" in convert("Riverlight\n$details$song"), details)
        assertTrue("{capo: 2}" in convert("Riverlight\nCapo:\n2nd fret$song"))
        // Between two lyrics the same words are as likely sung.
        val verses = List(8) { "G      C\nHello world" }.joinToString("\n")
        val sung = convert("$verses\nCapo\n2nd fret\nG      C\nHello again")
        assertTrue("Capo\n2nd fret" in sung, sung)
    }

    @Test
    fun `the standard tuning is told from another`() {
        for (value in listOf("E A D G B E", "EADGBE", "Standard", "Standard (E A D G B E)", "Padrão", "E A D G B e")) {
            assertTrue(ChordSheetSiteDetails.isStandardTuning(value), value)
        }
        for (value in listOf("Eb Ab Db Gb Bb Eb", "D A D G B E", "Drop D", "Half step down", "Open G")) {
            assertFalse(ChordSheetSiteDetails.isStandardTuning(value), value)
        }
    }

    @Test
    fun `the details row of Campfire’s own PDF is read by the labels of each of its languages`() {
        val rows = listOf(
            "Tom: Am   Transposição: +2   Andamento: 96 BPM   Compasso: 3/4",
            "Tonacja: Am   Transpozycja: +2   Tempo: 96 BPM   Metrum: 3/4",
            "Tónina: Am   Transpozice: +2   Tempo: 96 BPM   Takt: 3/4",
            "Tónina: Am   Transpozícia: +2   Tempo: 96 BPM   Takt: 3/4",
            "Тональність: Am   Транспонування: +2   Темп: 96 BPM   Розмір: 3/4",
            "Toonsoort: Am   Transpositie: +2   Tempo: 96 BPM   Maatsoort: 3/4",
            "Τόνος: Am   Αλλαγή τόνου: +2   Τέμπο: 96 BPM   Μέτρο: 3/4",
            "گام: Am   تغییر گام: +2   تمپو: 96 BPM   میزان\u200cنما: 3/4",
        )
        val expected = listOf("key" to "Am", ChordSheetMetadata.TRANSPOSITION to "+2", "tempo" to "96", "time" to "3/4")
        for (row in rows) assertEquals(expected, ChordSheetMetadata.labelledRow(row, isHeader = true), row)
    }

    @Test
    fun `a lyric opening with a language’s word for a time or a tempo stays a lyric`() {
        for (line in listOf("Metrum serca", "Takt: raz dwa", "Compasso: um dois", "Maatsoort: van mijn hart", "Розмір: мого серця", "Μέτρο: της καρδιάς", "Andamento: lento", "Темп: мого серця", "Τέμπο: της καρδιάς", "Τόνος: της καρδιάς")) {
            assertTrue(ChordSheetMetadata.metadata(line)?.second.isNullOrBlank(), line)
            assertTrue(line in convert("$line\n\nG      C\nHello world"), line)
        }
    }
}
