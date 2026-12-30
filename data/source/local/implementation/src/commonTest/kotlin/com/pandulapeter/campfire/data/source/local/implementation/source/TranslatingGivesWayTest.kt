/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlArchive
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores
import com.pandulapeter.campfire.data.source.local.implementation.backup.OnSongArchive
import com.pandulapeter.campfire.data.source.local.implementation.backup.OpenSongArchive
import com.pandulapeter.campfire.data.source.local.implementation.backup.SongbookProBackup
import com.pandulapeter.campfire.data.source.local.implementation.backup.keyedArchive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A library of another app gives way before each of its songs, however it is read: the web's page has the one thread, and
 * a Cancel is heard nowhere else. A new reader joins the list.
 */
class TranslatingGivesWayTest {

    @Test
    fun `other work goes on between the songs of every other app’s library`() = runTest {
        mapOf<String, suspend () -> List<ImportedFile>>(
            "OnSong" to { OnSongArchive.files(onSongSet(), ImportLimits.MAX_IMPORT_SIZE, TimeZone.UTC)!! },
            "OpenSong" to { openSong() },
            "SongbookPro" to { (SongbookProBackup.read(listOf(songbookPro())) as SongbookProBackup.Result.Library).files },
            "a MusicXML opus" to { opus() },
            "loose files" to { (1..SONGS).flatMap { ArchiveEntryPolicy.foreignSongs(ImportedFile("Song $it.onsong", "Song $it\n\n[G]La la".encodeToByteArray()))!! } },
        ).forEach { (name, read) ->
            var turns = 0
            val other = launch {
                while (true) {
                    turns++
                    yield()
                }
            }
            val files = read()
            other.cancel()
            assertTrue(files.count { it.unreadReason == null } >= SONGS, "$name: ${files.map { it.name to it.unreadReason }}")
            assertTrue(turns >= SONGS, "$name: $turns turns")
        }
    }

    private fun onSongSet() = keyedArchive(
        mapOf(
            "\$class" to "SongSet",
            "title" to "Evening",
            "songs" to mapOf(
                "\$class" to "SongSetItemCollection",
                "collection" to (1..SONGS).map {
                    mapOf(
                        "\$class" to "SongSetItem",
                        "songID" to "$it",
                        "orderIndex" to it,
                        "song" to mapOf("\$class" to "Song", "ID" to "$it", "title" to "Song $it", "content" to "[G]La la"),
                    )
                },
            ),
        ),
    )

    private suspend fun openSong(): List<ImportedFile> {
        val set = "<set name=\"Sunday\"><slide_groups>" + (1..SONGS).joinToString("") { "<slide_group name=\"Song $it\" type=\"song\" path=\"\"/>" } + "</slide_groups></set>"
        val files = listOf(ImportedFile("Sunday.xml", set.encodeToByteArray())) +
            (1..SONGS).map { ImportedFile("Song $it.xml", "<song><title>Song $it</title><lyrics>[V]\n.G\n La la\n</lyrics></song>".encodeToByteArray()) }
        return OpenSongArchive.read(files.map { it.name }, files)!!.files
    }

    private fun songbookPro() = ImportedFile(
        name = SongbookProBackup.DATA_FILE_NAME,
        bytes = "1.0\n{\"songs\": [${(1..SONGS).joinToString { "{\"Id\": $it, \"name\": \"Song $it\", \"content\": \"La\"}" }}]}".encodeToByteArray(),
    )

    private suspend fun opus(): List<ImportedFile> {
        val texts = mapOf(
            "META-INF/container.xml" to "<container><rootfiles><rootfile full-path=\"opus.xml\"/></rootfiles></container>",
            "opus.xml" to "<opus>" + (1..SONGS).joinToString("") { "<score href=\"$it.xml\"/>" } + "</opus>",
        ) + (1..SONGS).associate { "$it.xml" to MusicXmlScores.LEAD_SHEET }
        return MusicXmlArchive.read(texts.keys.toList(), texts.map { (name, text) -> ImportedFile(name, text.encodeToByteArray()) }, archiveName = null)!!
    }

    private companion object {
        const val SONGS = 50
    }
}
