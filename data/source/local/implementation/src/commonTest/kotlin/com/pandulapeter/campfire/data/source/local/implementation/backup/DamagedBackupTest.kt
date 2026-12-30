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

import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.source.local.implementation.model.SetlistDocumentFormat
import com.pandulapeter.campfire.testing.assertReadsDamaged
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test

/**
 * Other apps' files cut off or slipped in anywhere, a backslash or half an emoji their last character: each is read as
 * something or refused as its reader's callers expect, never an import that stops.
 */
internal class DamagedBackupTest {

    @Test
    fun `a song of another app cut off or damaged anywhere is read or refused`() {
        val sheet = "G        D\nDown by \\ the river\n\nChorus:\n[G]Sing \\it"
        mapOf<String, (String) -> Unit>(
            "Title: One \\\nArtist: Two\nKey: [G]\nCapo: 2\nMood: calm\nIntro: G D\n\nVerse 1:\n*$sheet</b> <_part>\n---\nThree\nKey: D\n\n[D]La\n" to { OnSongFile.read(it, "x") },
            "{version: 1}\r\n{chords_font: Arial}\r\n{t:One}\r\n{st:Two}\r\n{comment:Intro:}\r\n{sot}\r\n-|3--\r\n{eot}\r\n$sheet" to { ChordProManagerFile.read(it, "x") },
            "X:1\nT:Caf\\'e \\\"o\nK:G\n\"G\\\"\"GAB|\\\nc\nw:la\\-la\n\nX:2\nT:Two\nK:D\nDEF|" to { AbcFile.read(it, "x") },
            "<?xml version=\"1.0\"?><song><title>One &amp; \\</title><key>G</key><capo>2</capo><lyrics>[V1]\n.G      D\n1Down||by\n2Until|morning\n;Note\n---\n</lyrics></song>" to { OpenSongSong.read(it, "x") },
            "<set name=\"Sun\\day\"><slide_groups><slide_group name=\"One\" type=\"song\" path=\"a\\b/\"/></slide_groups></set>" to { OpenSongSet.read(it) },
            ("<song xmlns=\"http://openlyrics.info/namespace/2009/song\"><properties><titles><title>One</title></titles><verseOrder>v1 c</verseOrder></properties>" +
                "<lyrics><verse name=\"v1\"><lines><chord name=\"G\"/>Down<br/>by \\</lines></verse><verse name=\"c\"><lines>La</lines></verse></lyrics></song>") to { OpenLyricsSong.read(it, "x") },
            MusicXmlScores.LEAD_SHEET to { MusicXmlFile.read(it, "x") },
        ).forEach { (text, read) -> assertReadsDamaged(text, mapOf(text.take(20) to read), step = if (text.length > 2_000) 9 else 1) }
    }

    @Test
    fun `a JSON backup cut off or damaged anywhere is read or refused`() = assertReadsDamaged(
        text = """{"songs": [{"title": "O\"ne \\\\", "artist": "\u00e9\ud83d\udd25", "content": "G        D\nDown by the river\nC    G\nSing \\\\ until\t morning"}, {"name": "Two", "lyrics": "a\nb\nc\nd"}], "n": -1.5e3, "b": [true, null]}""",
        readers = mapOf("json" to { runNow { JsonSongs.read(it, "songs.json") } }),
    )

    @Test
    fun `a SongbookPro backup cut off or damaged anywhere is read or refused`() = assertReadsDamaged(
        text = "1.0\r\n" + """{"songs": [{"Id": 1, "name": "O\"ne\\\\", "key": "5", "_folders": "[1]", "content": "{c: Verse}\nLa[D] la\n"}], "sets": [{"details": {"Id": 1, "name": "Set", "date": "2024-01-02"}, "contents": [{"SongId": 1, "Order": 0}]}], "folders": [{"Id": 1, "Name": "F"}]}""",
        readers = mapOf("SongbookPro" to { runNow { SongbookProBackup.read(listOf(ImportedFile(name = "dataFile.txt", bytes = it.encodeToByteArray()))) } }),
    )

    @Test
    fun `the notes of an OnSong song cut off or damaged anywhere are read or left out`() = listOf(
        """{"tempo": 90, "a": "\"\\\\", "b": {"c": [1, 2]}}""",
        "<?xml version=\"1.0\"?><plist version=\"1.0\"><dict><key>tempo</key><integer>90</integer><key>a</key><string>b \\ &amp;</string></dict></plist>",
    ).forEach { text -> assertReadsDamaged(text, mapOf("notes" to { OnSongNotes.read(it) })) }

    @Test
    fun `a setlist cut off or damaged anywhere is read or refused as no setlist`() = assertReadsDamaged(
        text = """{"version": 1, "title": "O\"ne \\\\ \u00e9", "date": "2026-12-29", "songs": [{"file": "a.cho", "transposition": 2}, {"file": "b\u0000.cho"}]}""",
        readers = mapOf("setlist" to { SetlistDocumentFormat.decode(it) }),
        isRefusal = { it is IllegalArgumentException },
    )

    /** Runs a reader that only yields, all of it at once. */
    private fun runNow(read: suspend () -> Unit) {
        var result: Result<Unit>? = null
        read.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        result?.getOrThrow()
    }
}
