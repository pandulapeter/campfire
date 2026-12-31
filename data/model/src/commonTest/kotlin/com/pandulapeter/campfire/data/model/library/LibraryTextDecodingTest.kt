/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** How the bytes of a song or setlist file become text, which every storage and the import read through. */
internal class LibraryTextDecodingTest {

    @Test
    fun `reads UTF-8 as is`() {
        assertEquals("{title: Tükörfúrógép}", "{title: Tükörfúrógép}".encodeToByteArray().decodeLibraryText())
    }

    @Test
    fun `strips the byte order mark`() {
        assertEquals("{title: É}", "\uFEFF{title: É}".encodeToByteArray().decodeLibraryText())
    }

    @Test
    fun `strips every byte order mark at the start`() {
        assertEquals("{title: É}", "\uFEFF\uFEFF{title: É}".encodeToByteArray().decodeLibraryText())
    }

    @Test
    fun `keeps a byte order mark inside the text`() {
        assertEquals("{title: A}\n\uFEFFx", "{title: A}\n\uFEFFx".encodeToByteArray().decodeLibraryText())
    }

    @Test
    fun `reads Latin-1 letters of a file that is not UTF-8`() {
        // "Café à la crème" in Windows-1252: every accented letter is a single byte that starts no valid UTF-8 sequence.
        val bytes = bytes(0x43, 0x61, 0x66, 0xE9, 0x20, 0xE0, 0x20, 0x6C, 0x61, 0x20, 0x63, 0x72, 0xE8, 0x6D, 0x65)

        assertEquals("Café à la crème", bytes.decodeLibraryText())
    }

    @Test
    fun `reads the typographic range of Windows-1252`() {
        val bytes = bytes(0x93, 0x80, 0x35, 0x96, 0x8A, 0x9E, 0x9F, 0x85, 0x94, 0x99)

        assertEquals("“€5–ŠžŸ…”™", bytes.decodeLibraryText())
    }

    @Test
    fun `replaces the bytes Windows-1252 leaves undefined`() {
        assertEquals("a�����é", bytes(0x61, 0x81, 0x8D, 0x8F, 0x90, 0x9D, 0xE9).decodeLibraryText())
    }

    @Test
    fun `reads a Hungarian file in Windows-1250`() {
        // "Árvíztűrő tükörfúrógép": the ű and the ő are on the bytes where Windows-1252 has û and õ.
        val bytes = bytes(0xC1, 0x72, 0x76, 0xED, 0x7A, 0x74, 0xFB, 0x72, 0xF5, 0x20, 0x74, 0xFC, 0x6B, 0xF6, 0x72, 0x66, 0xFA, 0x72, 0xF3, 0x67, 0xE9, 0x70)

        assertEquals("Árvíztűrő tükörfúrógép", bytes.decodeLibraryText())
    }

    @Test
    fun `reads a Polish file in Windows-1250`() {
        // "Gęsi za wodą, żółw"
        val bytes = bytes(0x47, 0xEA, 0x73, 0x69, 0x20, 0x7A, 0x61, 0x20, 0x77, 0x6F, 0x64, 0xB9, 0x2C, 0x20, 0xBF, 0xF3, 0xB3, 0x77)

        assertEquals("Gęsi za wodą, żółw", bytes.decodeLibraryText())
    }

    @Test
    fun `reads a Polish file in ISO-8859-2`() {
        // "Się śmieją źrebięta, żółć": the ś, the ą and the ź are on the bytes where Windows-1250 has ¶, ± and Ľ.
        val bytes = bytes(
            0x53, 0x69, 0xEA, 0x20, 0xB6, 0x6D, 0x69, 0x65, 0x6A, 0xB1, 0x20, 0xBC, 0x72, 0x65, 0x62, 0x69, 0xEA, 0x74, 0x61, 0x2C,
            0x20, 0xBF, 0xF3, 0xB3, 0xE6,
        )

        assertEquals("Się śmieją źrebięta, żółć", bytes.decodeLibraryText())
    }

    @Test
    fun `reads a Polish letter inside a word as ISO-8859-2 with no other sign of Polish`() {
        assertEquals("jeśli", bytes(0x6A, 0x65, 0xB6, 0x6C, 0x69).decodeLibraryText())
    }

    @Test
    fun `keeps the bars and signs of a Western tab beside its letters`() {
        // Broken bars after a string's name and between chords, a pilcrow ending a line, and a plus-minus after a chord.
        listOf("e¦--0--¦ año", "G¦C¦D fête", "fin¶\nété", "Fin¶Été", "E± señor", "wo¬rd é").forEach { text ->
            assertEquals(text, bytes(*text.map { it.code }.toIntArray()).decodeLibraryText())
        }
    }

    @Test
    fun `reads a Hungarian file written in Windows-1250 or in ISO-8859-2 alike`() {
        // Every Hungarian letter is on the same byte in both code pages, so one array of bytes is the sentence in either.
        val text = "Öt szép szűz lány őrült írót nyúz, ÁRVÍZTŰRŐ TÜKÖRFÚRÓGÉP"
        val letters = mapOf(
            'á' to 0xE1, 'é' to 0xE9, 'í' to 0xED, 'ó' to 0xF3, 'ö' to 0xF6, 'ő' to 0xF5, 'ú' to 0xFA, 'ü' to 0xFC, 'ű' to 0xFB,
            'Á' to 0xC1, 'É' to 0xC9, 'Í' to 0xCD, 'Ó' to 0xD3, 'Ö' to 0xD6, 'Ő' to 0xD5, 'Ú' to 0xDA, 'Ü' to 0xDC, 'Ű' to 0xDB,
        )
        val bytes = bytes(*text.map { letters[it] ?: it.code.also { code -> check(code < 0x80) } }.toIntArray())

        assertEquals(text, bytes.decodeLibraryText())
    }

    @Test
    fun `keeps Western files that share bytes with Central European letters on Windows-1252`() {
        // Portuguese õ next to ç and ã, Estonian Õ next to ä, a French û with no á or í, and a Spanish ¿ opening a sentence.
        assertEquals("Corações não", bytes(0x43, 0x6F, 0x72, 0x61, 0xE7, 0xF5, 0x65, 0x73, 0x20, 0x6E, 0xE3, 0x6F).decodeLibraryText())
        assertEquals("Õhtu äär", bytes(0xD5, 0x68, 0x74, 0x75, 0x20, 0xE4, 0xE4, 0x72).decodeLibraryText())
        assertEquals("Sûr été", bytes(0x53, 0xFB, 0x72, 0x20, 0xE9, 0x74, 0xE9).decodeLibraryText())
        assertEquals("¿Qué año?", bytes(0xBF, 0x51, 0x75, 0xE9, 0x20, 0x61, 0xF1, 0x6F, 0x3F).decodeLibraryText())
    }

    @Test
    fun `reads Czech and Slovak files in Windows-1250 and in ISO-8859-2`() {
        listOf(
            "Příliš žluťoučký kůň úpěl ďábelské ódy",
            "Řeka teče, ještě svítá, Čáp letí domů",
            "Vŕba pri ceste, ľúbim ťa, moja, kôň sa pasie, šíp, žiaľ",
        ).forEach { text ->
            assertEquals(text, windows1250(text).decodeLibraryText())
            assertEquals(text, iso88592(text).decodeLibraryText())
        }
    }

    @Test
    fun `reads a Romanian file with its cedillas or its commas on the same bytes`() {
        assertEquals("Şi în noapte, fără tine, aşa-ţi cânt", windows1250("Şi în noapte, fără tine, aşa-ţi cânt").decodeLibraryText())
        assertEquals("şi luna, şi stelele, îmi", windows1250("şi luna, şi stelele, îmi").decodeLibraryText())
    }

    @Test
    fun `keeps a Western file that holds a Slavic name or a sign inside its words on Windows-1252`() {
        listOf(
            "Voilà, Dušan est là, très loin, naïf",
            "Dušan chante à la fenêtre, père et mère",
            "Dušan è qui, perciò canta più forte",
            "Très¹ belle, ¾cup, «mère»",
            "Søster Dušan går på vej, så følg med",
            "Nº 1, 2ºandar, não, coração",
            "Così Dušan cantò, perché di più non può",
            "La virtù degli Indù, però «più»dolce e lì",
            "Não vou [Bºm7]mais, [F#ºadd9]não, na nºum",
            "Þú ert mín, ást og ýmislegt, æ",
        ).forEach { text -> assertEquals(text, windows1252(text).decodeLibraryText()) }
    }

    @Test
    fun `reads Ukrainian - Greek - Hebrew - and Persian in their own code pages`() {
        assertEquals("Подільський їжак, ґанок і щастя", bytes(0xCF, 0xEE, 0xE4, 0xB3, 0xEB, 0xFC, 0xF1, 0xFC, 0xEA, 0xE8, 0xE9, 0x20, 0xBF, 0xE6, 0xE0, 0xEA, 0x2C, 0x20, 0xB4, 0xE0, 0xED, 0xEE, 0xEA, 0x20, 0xB3, 0x20, 0xF9, 0xE0, 0xF1, 0xF2, 0xFF).decodeLibraryText())
        assertEquals("Όταν γυρνά ο άνεμος πίσω", bytes(0xBC, 0xF4, 0xE1, 0xED, 0x20, 0xE3, 0xF5, 0xF1, 0xED, 0xDC, 0x20, 0xEF, 0x20, 0xDC, 0xED, 0xE5, 0xEC, 0xEF, 0xF2, 0x20, 0xF0, 0xDF, 0xF3, 0xF9).decodeLibraryText())
        assertEquals("שיר ארוך על הדרך, חלום נסתר", bytes(0xF9, 0xE9, 0xF8, 0x20, 0xE0, 0xF8, 0xE5, 0xEA, 0x20, 0xF2, 0xEC, 0x20, 0xE4, 0xE3, 0xF8, 0xEA, 0x2C, 0x20, 0xE7, 0xEC, 0xE5, 0xED, 0x20, 0xF0, 0xF1, 0xFA, 0xF8).decodeLibraryText())
        assertEquals("پرنده گفت: چرا کتاب ژاله", bytes(0x81, 0xD1, 0xE4, 0xCF, 0xE5, 0x20, 0x90, 0xDD, 0xCA, 0x3A, 0x20, 0x8D, 0xD1, 0xC7, 0x20, 0x98, 0xCA, 0xC7, 0xC8, 0x20, 0x8E, 0xC7, 0xE1, 0xE5).decodeLibraryText())
    }

    @Test
    fun `leaves a word that a Latin text could hold too on the Latin code pages`() {
        // "żółć", which is "їуіж" in Windows-1251, and the letters a singer holds.
        assertEquals("żółć", bytes(0xBF, 0xF3, 0xB3, 0xE6).decodeLibraryText())
        assertEquals("óóó ááá, éé", bytes(0xF3, 0xF3, 0xF3, 0x20, 0xE1, 0xE1, 0xE1, 0x2C, 0x20, 0xE9, 0xE9).decodeLibraryText())
    }

    @Test
    fun `keeps a song whose refrain is held vowels on its own code page`() {
        val portuguese = "Vem dançar, amor\nA noite é nossa\n" + "[C]Ôôôô, [G]Êêêê, [Am]Ááá\n".repeat(3)
        val french = "Ôôôô, Êêê, Ééé, Àààà\nl[C]áá, Ûûû, Îîî\n"
        listOf(portuguese, french).forEach { assertEquals(it, windows1252(it).decodeLibraryText()) }
        assertEquals("Óóóó, Ááá, Ééé, Ííí, Úúú", windows1250("Óóóó, Ááá, Ééé, Ííí, Úúú").decodeLibraryText())
        assertEquals("${portuguese}é", (portuguese.encodeToByteArray() + bytes(0xE9)).decodeLibraryText())
    }

    @Test
    fun `leaves a few lines with nothing but letters Western texts hold too on Windows-1252`() {
        // "Čekám" alone could as well be a Western word with an È.
        assertEquals("Èekám", windows1250("Čekám").decodeLibraryText())
    }

    @Test
    fun `reads a stray Windows-1252 byte inside UTF-8 as the letter it stands for`() {
        assertEquals("éé", ("é".encodeToByteArray() + bytes(0xE9)).decodeLibraryText())
    }

    @Test
    fun `keeps every UTF-8 character of a songbook with one stray line`() {
        val songs = "{title: Tükörfúrógép}\n".repeat(20)
        // "Café\n" in Windows-1252, pasted from an old document.
        val bytes = songs.encodeToByteArray() + bytes(0x43, 0x61, 0x66, 0xE9, 0x0A)

        assertEquals(songs + "Café\n", bytes.decodeLibraryText())
    }

    @Test
    fun `reads stray Hungarian bytes through Windows-1250`() {
        // Only the double acutes of "tűrő" are Windows-1250; the UTF-8 "Á" and "í" are what make the text Hungarian.
        assertEquals("Árvíz tűrő", ("Árvíz ".encodeToByteArray() + bytes(0x74, 0xFB, 0x72, 0xF5)).decodeLibraryText())
    }

    @Test
    fun `keeps a Windows-1252 file with one accidental UTF-8 pair on Windows-1252`() {
        // "Ã©" happens to be a well-formed UTF-8 "é", against four accented letters that are not UTF-8 at all.
        val bytes = bytes(
            0xC3, 0xA9, 0x20, 0xE0, 0x20, 0x6C, 0x61, 0x20, 0x63, 0x72, 0xE8, 0x6D, 0x65, 0x2C, 0x20,
            0x64, 0xE9, 0x6A, 0xE0, 0x20, 0x76, 0x75,
        )

        assertEquals("Ã© à la crème, déjà vu", bytes.decodeLibraryText())
    }

    @Test
    fun `reads UTF-16 with and without byte order marks`() {
        val text = "{title: Tükörfúrógép}\r\n[Am]Őszi szél"
        listOf(true, false).forEach { bigEndian ->
            assertEquals(text, utf16(text, bigEndian, hasMark = true).decodeLibraryText())
            assertEquals(text, utf16(text, bigEndian, hasMark = false).decodeLibraryText())
        }
    }

    @Test
    fun `preserves surrogate pairs and replaces malformed UTF-16`() {
        assertEquals("{c: 𝄞 segno}", utf16("{c: 𝄞 segno}", false, true).decodeLibraryText())
        assertEquals("�A", bytes(0xFF, 0xFE, 0x34, 0xD8, 0x41, 0x00).decodeLibraryText())
        assertEquals("A�", bytes(0xFF, 0xFE, 0x41, 0x00, 0x00, 0xDC).decodeLibraryText())
        assertEquals("A�", bytes(0xFF, 0xFE, 0x41, 0x00, 0x42).decodeLibraryText())
    }

    @Test
    fun `a song in any encoding holds text and one of random bytes does not`() {
        val song = "{title: Árvíztűrő}\n{artist: Ákos}\n\n[Am]First [G]line\tof the song\n".repeat(20)
        assertTrue(LibraryFiles.holdsText(song.encodeToByteArray()))
        assertTrue(LibraryFiles.holdsText(utf16(song, isBigEndian = false, hasMark = false)))
        assertTrue(LibraryFiles.holdsText(utf16(song, isBigEndian = true, hasMark = true)))
        assertTrue(LibraryFiles.holdsText(byteArrayOf()))

        repeat(50) { seed -> assertFalse(LibraryFiles.holdsText(Random(seed).nextBytes(4_096)), "Seed $seed") }
        assertFalse(LibraryFiles.holdsText(ByteArray(4_096)))
    }

    @Test
    fun `a picture a PDF a database and a zip never hold text`() {
        val png = bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52)
        val pdf = "%PDF-1.7\n%\u00E2\u00E3\u00CF\u00D3\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n".encodeToByteArray()
        val database = "SQLite format 3\u0000".encodeToByteArray() + bytes(0x10, 0x00, 0x01, 0x01, 0x00, 0x40, 0x20, 0x20)
        val zip = bytes(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00, 0x08, 0x00) + "a.cho".encodeToByteArray()
        listOf(png, pdf, database, zip).forEach { assertFalse(LibraryFiles.holdsText(it), it.decodeToString()) }
    }

    @Test
    fun `a short song keeps one stray control character but a few NUL bytes are no song`() {
        assertTrue(LibraryFiles.holdsText("{title: A}\n[G]La\u001A".encodeToByteArray()))
        assertTrue(LibraryFiles.holdsText("La\u000Bla\u000Bla\u000Bla\u001A".encodeToByteArray()))
        assertFalse(LibraryFiles.holdsText("La\u0007la\u001A".encodeToByteArray()))
        assertFalse(LibraryFiles.holdsText(ByteArray(3)))
        assertFalse(LibraryFiles.holdsText(ByteArray(1)))
    }

    @Test
    fun `NUL bytes ending a file are padding under the name of a song alone`() {
        val song = "{title: A}\n[G]La la\n"
        val padded = song.encodeToByteArray() + ByteArray(2_048)
        assertTrue(LibraryFiles.holdsText(song.encodeToByteArray() + ByteArray(1), isNamedAsSong = true))
        assertTrue(LibraryFiles.holdsText(padded, isNamedAsSong = true))
        assertTrue(LibraryFiles.holdsText(utf16(song, isBigEndian = false, hasMark = true) + ByteArray(2), isNamedAsSong = true))
        assertFalse(LibraryFiles.holdsText(padded))
        assertFalse(LibraryFiles.holdsText(ByteArray(3), isNamedAsSong = true))
    }

    @Test
    fun `whatever a song of the library holds is text under the name of a song and other bytes are not`() {
        val song = "{title: A}\n[G]La la\n"
        listOf(song + "\u0000" + song, song + "\u0007\u0008\u001B").forEach { assertTrue(LibraryFiles.holdsText(it.encodeToByteArray(), isNamedAsSong = true)) }
        val picture = bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52)
        listOf(picture, song.encodeToByteArray() + picture, "%PDF-1.7".encodeToByteArray()).forEach { assertFalse(LibraryFiles.holdsText(it, isNamedAsSong = true)) }
    }

    private fun utf16(text: String, isBigEndian: Boolean, hasMark: Boolean): ByteArray {
        val units = (if (hasMark) "\uFEFF" else "") + text
        return ByteArray(units.length * 2) { index ->
            val unit = units[index / 2].code
            val isHighByte = (index % 2 == 0) == isBigEndian
            (if (isHighByte) unit shr 8 else unit and 0xFF).toByte()
        }
    }

    private fun windows1250(text: String) = encoded(text, "ŠšŤťŽžĽľŔŕŘřČčĚěĎďŇňŮůĂăŢţŞş", 0x8A, 0x9A, 0x8D, 0x9D, 0x8E, 0x9E, 0xBC, 0xBE, *LETTERS_OF_BOTH, 0xC3, 0xE3, 0xDE, 0xFE, 0xAA, 0xBA)

    private fun iso88592(text: String) = encoded(text, "ŠšŤťŽžĽľŔŕŘřČčĚěĎďŇňŮů", 0xA9, 0xB9, 0xAB, 0xBB, 0xAE, 0xBE, 0xA5, 0xB5, *LETTERS_OF_BOTH)

    private fun windows1252(text: String) = encoded(text, "Šš", 0x8A, 0x9A)

    /** [text] in a code page that has [letters] on [values], and every other character on the byte Latin-1 has it on. */
    private fun encoded(text: String, letters: String, vararg values: Int) =
        bytes(*text.map { letters.indexOf(it).let { at -> if (at < 0) it.code.also { code -> check(code < 0x100) } else values[at] } }.toIntArray())

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private companion object {
        /** `ŔŕŘřČčĚěĎďŇňŮů`, which Windows-1250 and ISO-8859-2 have on the same bytes. */
        val LETTERS_OF_BOTH = intArrayOf(0xC0, 0xE0, 0xD8, 0xF8, 0xC8, 0xE8, 0xCC, 0xEC, 0xCF, 0xEF, 0xD2, 0xF2, 0xD9, 0xF9)
    }
}
