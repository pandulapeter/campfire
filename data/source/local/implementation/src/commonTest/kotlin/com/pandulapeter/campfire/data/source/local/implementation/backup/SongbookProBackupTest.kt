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
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** SongbookPro's backup, in the shape its version 1.0 `dataFile.txt` has been seen written. */
internal class SongbookProBackupTest {

    @Test
    fun `songs get a header from what SongbookPro keeps beside their text`() = runTest {
        val files = read(
            """{"Id": 1, "name": "Amazing Grace", "author": "John Newton", "Capo": "2", "key": "5", "TempoInt": "72",
            "timeSig": "3/4", "Duration": "217", "Copyright": "Public Domain", "Url": "https://example.com/grace", "Deleted": "False",
            "_folders": "[1]", "content": "{c: Verse 1}\nAmazing[D] Grace\n"}""",
            folders = """[{"Id": 1, "Name": "Hymns", "Deleted": 0}]""",
        )

        assertEquals(listOf("Amazing Grace.cho"), files.map { it.name })
        assertEquals(
            """
            {title: Amazing Grace}
            {artist: John Newton}
            {key: C}
            {capo: 2}
            {tempo: 72}
            {time: 3/4}
            {duration: 3:37}
            {copyright: Public Domain}
            {meta: link https://example.com/grace}
            {tag: Hymns}
            {c: Verse 1}
            Amazing[C] Grace

            """.trimIndent(),
            files.single().bytes.decodeToString(),
        )
    }

    @Test
    fun `chords and the key SongbookPro keeps as they sound under a capo are written as the shapes the capo raises`() = runTest {
        val files = read(
            """{"Id": 1, "name": "One", "key": 15, "Capo": 2, "content": "{sov}\n[Am]La [F]la [C/E]la\n{eov}\n{sot}\ne|--3--|\n{eot}"}""",
            """{"Id": 2, "name": "Two", "key": 15, "Capo": 2, "content": "{capo: 2}\n[Am]La"}""",
        )

        assertEquals("{title: One}\n{key: Gm}\n{capo: 2}\n{sov}\n[Gm]La [Eb]la [Bb/D]la\n{eov}\n{sot}\ne|--3--|\n{eot}\n", files[0].bytes.decodeToString())
        assertEquals("{title: Two}\n{key: Am}\n{capo: 2}\n[Am]La\n", files[1].bytes.decodeToString())
    }

    @Test
    fun `minor keys numbered after the major ones are written as the relative minor of their major key`() = runTest {
        val files = read(
            """{"Id": 1, "name": "One", "key": 12, "content": "[F#m]La"}""",
            """{"Id": 2, "name": "Two", "key": "15", "content": "[Am]La"}""",
            """{"Id": 3, "name": "Three", "key": 23, "content": "[Fm]La"}""",
            """{"Id": 4, "name": "Four", "key": 24, "content": "[C]La"}""",
        )

        assertEquals(listOf("F#m", "Am", "Fm", null), files.map { ChordProParser.parse(it.bytes.decodeToString()).metadata.key })
    }

    @Test
    fun `header values are flattened onto one line without braces`() = runTest {
        val files = read(
            """{"Id": 1, "name": "Song", "author": "A\nB", "Copyright": "Line1\r\nLine2", "Url": "https://x.com/a b",
            "_folders": "[1]", "_tags": ["x}"], "content": "La"}""",
            folders = """[{"Id": 1, "Name": "Hymns}\n{title: Hijack", "Deleted": 0}]""",
        )

        val text = files.single().bytes.decodeToString()
        assertEquals(
            """
            {title: Song}
            {artist: A / B}
            {copyright: Line1 / Line2}
            {meta: link https://x.com/a%20b}
            {tag: Hymns) / (title: Hijack}
            {tag: x)}
            La

            """.trimIndent(),
            text,
        )
        val metadata = ChordProParser.parseMetadata(text)
        assertEquals("Song", metadata.title)
        assertEquals("A / B", metadata.artist)
        assertEquals(listOf("https://x.com/a%20b" to null), metadata.links.map { it.url to it.name })
    }

    @Test
    fun `only a time signature the app reads is written`() = runTest {
        val files = read(
            """{"Id": 1, "name": "A", "timeSig": "4/0", "content": "a"}""",
            """{"Id": 2, "name": "B", "timeSig": "17/8", "content": "b"}""",
            """{"Id": 3, "name": "C", "timeSig": "0/0", "content": "c"}""",
            """{"Id": 4, "name": "D", "timeSig": "C", "content": "d"}""",
            """{"Id": 5, "name": "E", "timeSig": "6/8", "content": "e"}""",
        )

        assertEquals(
            listOf(null, null, null, "{time: C}", "{time: 6/8}"),
            files.map { file -> file.bytes.decodeToString().lines().singleOrNull { it.startsWith("{time") } },
        )
    }

    @Test
    fun `what the text declares itself is not declared again`() = runTest {
        val files = read("""{"Id": 1, "name": "Title", "key": 3, "Capo": 0, "TempoInt": 0, "content": "{t: Own title}\n{key: Am}\n[Am]La"}""")

        assertEquals("{t: Own title}\n{key: Am}\n[Am]La\n", files.single().bytes.decodeToString())
    }

    @Test
    fun `deleted songs are left out and songs without text reported and repeated titles numbered`() = runTest {
        val files = read(
            """{"Id": 1, "name": "Song", "content": "a"}""",
            """{"Id": 2, "name": "Song", "content": "b"}""",
            """{"Id": 3, "name": "Gone", "content": "c", "Deleted": "True"}""",
            """{"Id": 4, "name": "Picture", "content": ""}""",
            """{"Id": 5, "name": ".hidden/one", "content": "d"}""",
        )

        assertEquals(listOf("Song.cho", "Song 2.cho", "Picture.cho", "hidden one.cho"), files.map { it.name })
        assertEquals(listOf(ImportedFile.unread("Picture.cho", ImportedFile.UnreadReason.COULD_NOT_READ)), files.filter { it.bytes.isEmpty() })
    }

    @Test
    fun `sets become setlists of the songs in order with the capo where it differs`() = runTest {
        val files = read(
            """{"Id": 1, "name": "First", "Capo": 2, "content": "a"}""",
            """{"Id": 2, "name": "Second", "Capo": 0, "content": "b"}""",
            sets = """[{"details": {"Id": 7, "name": "", "date": "2021-08-08T00:00:00.000", "Deleted": 0}, "contents": [
                {"Order": 1, "SongId": 1, "Capo": 2, "ItemType": 1, "Deleted": 0},
                {"Order": 0, "SongId": 2, "Capo": 3, "ItemType": 1, "Deleted": 0},
                {"Order": 2, "SongId": 99, "Capo": 0, "ItemType": 1, "Deleted": 0},
                {"Order": 3, "SongId": 1, "Capo": 0, "ItemType": 1, "Deleted": 1}
            ]}]""",
        )

        val setlist = files.single { it.name.endsWith(".setlist.json") }
        assertEquals("2021-08-08.setlist.json", setlist.name)
        val document = SetlistDocumentFormat.decode(setlist.bytes.decodeToString())
        assertEquals("2021-08-08", document.title)
        assertEquals("2021-08-08", document.date)
        assertEquals(listOf("Second.cho" to 3, "First.cho" to null), document.songs.map { it.file to it.capo })
    }

    /**
     * A song SongbookPro keeps in Am is in Am whatever its capo: at 2 its file is written in Gm shapes. A set playing it at
     * 5 shows Em shapes there, so the file's shapes go down three for Campfire's capo to raise back to Am; one playing it
     * open shows Am itself, so they go up two.
     */
    @Test
    fun `a song a set plays at another capo keeps sounding in its key with the shapes of that capo`() = runTest {
        val files = read(
            """{"Id": 1, "name": "Lower", "key": 15, "Capo": 2, "content": "[Am]La"}""",
            """{"Id": 2, "name": "Open", "key": 15, "Capo": 2, "content": "[Am]La"}""",
            """{"Id": 3, "name": "Put on", "key": 15, "Capo": 0, "content": "[Am]La"}""",
            """{"Id": 4, "name": "Own", "key": 15, "Capo": 2, "content": "{capo: 2}\n[Am]La"}""",
            sets = """[{"details": {"Id": 7, "name": "Set", "Deleted": 0}, "contents": [
                {"Order": 0, "SongId": 1, "Capo": 5, "ItemType": 1, "Deleted": 0},
                {"Order": 1, "SongId": 2, "Capo": 0, "ItemType": 1, "Deleted": 0},
                {"Order": 2, "SongId": 3, "Capo": 2, "ItemType": 1, "Deleted": 0},
                {"Order": 3, "SongId": 4, "Capo": 5, "ItemType": 1, "Deleted": 0}
            ]}]""",
        )

        val entries = SetlistDocumentFormat.decode(files.single { it.name.endsWith(".setlist.json") }.bytes.decodeToString()).songs
        val shapes = entries.map { entry ->
            val text = files.single { it.name == entry.file }.bytes.decodeToString()
            Regex("""\[(\w+)]""").find(ChordProTransposer.transposeText(text, semitones = entry.transposition))!!.groupValues[1]
        }
        assertEquals(listOf("Em", "Am", "Gm", "Am"), shapes)
        assertEquals(listOf<Int?>(5, 0, 2, 5), entries.map { it.capo })
        assertEquals(listOf(-3, 2, -2, 0), entries.map { it.transposition })
    }

    @Test
    fun `a set without a name or a date is titled by its number`() = runTest {
        val files = read(
            sets = """[
                {"details": {"Id": 7, "name": "", "Deleted": 0}, "contents": []},
                {"details": {"name": "", "Deleted": 0}, "contents": []}
            ]""",
        )

        assertEquals(listOf("#7", "#2"), files.map { SetlistDocumentFormat.decode(it.bytes.decodeToString()).title })
    }

    @Test
    fun `an archive without SongbookPro document is not a SongbookPro library`() = runTest {
        assertIs<SongbookProBackup.Result.NotABackup>(SongbookProBackup.read(listOf(ImportedFile("song.cho", "{title: A}".encodeToByteArray()))))
        assertIs<SongbookProBackup.Result.NotABackup>(SongbookProBackup.read(listOf(dataFile("Just some notes"))))
    }

    @Test
    fun `a document that cannot be read is unreadable where SongbookPro bookkeeping or version line says it is a backup`() = runTest {
        assertIs<SongbookProBackup.Result.Unreadable>(SongbookProBackup.read(listOf(dataFile("{\"library\": {}}"), ImportedFile.unread("dataFile.hash"))))
        assertIs<SongbookProBackup.Result.NotABackup>(SongbookProBackup.read(listOf(dataFile("{\"library\": {}}"))))
        assertIs<SongbookProBackup.Result.Unreadable>(SongbookProBackup.read(listOf(dataFile("2.0\n{\"library\": {}}"))))
    }

    @Test
    fun `a data file past the token budget is unreadable rather than parsed`() = runTest {
        val text = "1.0\n{\"songs\": [" + List(600_001) { "0" }.joinToString(",") + "]}"

        assertIs<SongbookProBackup.Result.Unreadable>(SongbookProBackup.read(listOf(dataFile(text))))
    }

    @Test
    fun `a document named in another case or starting with a blank line is still the library`() = runTest {
        val library = ImportedFile(name = "DataFile.txt", bytes = "\n1.0\n{\"songs\": [{\"Id\": 1, \"name\": \"A\", \"content\": \"La\"}]}".encodeToByteArray())

        val files = assertIs<SongbookProBackup.Result.Library>(SongbookProBackup.read(listOf(library))).files

        assertEquals(listOf("A.cho"), files.map { it.name })
    }

    private fun dataFile(text: String) = ImportedFile(name = SongbookProBackup.DATA_FILE_NAME, bytes = text.encodeToByteArray())

    private suspend fun read(vararg songs: String, folders: String = "[]", sets: String = "[]") = assertIs<SongbookProBackup.Result.Library>(
        SongbookProBackup.read(listOf(dataFile("1.0\n{\"songs\": [${songs.joinToString()}], \"sets\": $sets, \"folders\": $folders}"))),
    ).files
}
