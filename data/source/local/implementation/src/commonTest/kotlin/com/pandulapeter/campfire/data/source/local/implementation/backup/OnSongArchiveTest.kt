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

import com.pandulapeter.campfire.data.model.importing.ImportIntake
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.source.local.implementation.source.ArchiveEntryPolicy
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone

class OnSongArchiveTest {

    @Test
    fun `a set shared from OnSong is its songs and its setlist in the order it plays them`() = runTest {
        val files = read(set(listOf(item(1, song("b", "Hill Song", "[D]Up the [A]hill", key = "D")), item(0, song("a", "Tűzfény", "[G]Down by the [D]river", key = "G", tempo = 96)))))

        assertEquals(listOf("Hill Song.cho", "Tűzfény.cho", "Evening.setlist.json"), files.map { it.name })
        assertEquals("{title: Tűzfény}\n{artist: The Invented Band}\n{key: G}\n{tempo: 96}\n", files[1].text.substringBefore("\n[").trimEnd() + "\n")
        assertTrue("[G]Down by the [D]river" in files[1].text, files[1].text)
        val setlist = files.last().text
        assertTrue(setlist.indexOf("Tűzfény.cho") in 0..<setlist.indexOf("Hill Song.cho"), setlist)
        assertTrue("2025-12-25" in setlist, setlist)
    }

    @Test
    fun `a song moved to another key is transposed in the setlist and one there twice is one song`() = runTest {
        val moved = song("a", "Riverlight", "[G]Down by the [D]river", key = "G") + ("transposedKey" to "A")
        val files = read(set(listOf(item(0, moved), item(1, moved))))

        assertEquals(2, files.size)
        assertTrue(Regex("\"transposition\": *2").containsMatchIn(files.last().text), files.last().text)
    }

    @Test
    fun `a song too long to convert and an item without its song are reported beside the rest of the set`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        val long = song("b", "Long", "G   C\nwe gather here\n".repeat(150_000), key = "G")
        val files = read(set(listOf(item(0, song("a", "Riverlight", "[G]Down by the [D]river", key = "G")), item(1, long), mapOf("\$class" to "SongSetItem", "orderIndex" to 2))))

        assertEquals(listOf("Riverlight.cho", "Long.cho", "Evening.setlist.json", "#3.cho"), files.map { it.name })
        assertEquals(listOf(null, ImportedFile.UnreadReason.TOO_LARGE, null, ImportedFile.UnreadReason.COULD_NOT_READ), files.map { it.unreadReason })
        assertTrue("Long.cho" !in files[2].text)
    }

    @Test
    fun `a property list of another program is none`() = runTest {
        assertNull(OnSongArchive.files(keyedArchive(mapOf("\$class" to "Drawing", "title" to "Evening")), ImportLimits.MAX_IMPORT_SIZE, TimeZone.UTC))
        assertNull(ArchiveEntryPolicy.foreignSongs(ImportedFile("Drawing.archive", keyedArchive(mapOf("\$class" to "Drawing")))))
    }

    @Test
    fun `an archive is read under any unknown name and only within its limit`() = runTest {
        val bytes = set(listOf(item(0, song("a", "Riverlight", "[G]Down by the [D]river", key = "G"))))

        assertEquals(ImportIntake.Decision.ReadWhole(ImportLimits.MAX_PROPERTY_LIST_SIZE), ImportIntake.decide("Evening.archive", bytes.size.toLong(), bytes))
        assertEquals(ImportIntake.Decision.LeaveUnread(isTooLarge = false), ImportIntake.decide("Evening.archive", ImportLimits.MAX_PROPERTY_LIST_SIZE + 1, bytes))
        assertEquals(2, ArchiveEntryPolicy.foreignSongs(ImportedFile("Evening.onsongarchive", bytes))?.size)
    }

    @Test
    fun `a text that names itself is none`() = runTest {
        val song = song("a", "Riverlight", "[G]Down by the [D]river", key = "G") + ("byline" to mapOf("\$class" to "NSMutableString", "NS.string" to Itself))

        assertTrue("artist" !in read(set(listOf(item(0, song)))).first().text)
    }

    @Test
    fun `an archive naming the same long notes or text from thousands of entries is refused`() = runTest {
        val notes = Dictionary(List(4_000) { "note $it" to true }.toMap())
        val item = item(0, song("a", "Riverlight", "[G]Down by the [D]river", key = "G")) + ("notes" to notes)
        assertNull(OnSongArchive.files(set(List(4_000) { item }), ImportLimits.MAX_IMPORT_SIZE, TimeZone.UTC))

        val long = Dictionary(mapOf("copyright" to "The Invented Band ".repeat(4_000)))
        val nameless = song("a", "Riverlight", "[G]Down by the [D]river", key = "G") - "ID" + ("notes" to long)
        val unnamed = mapOf("\$class" to "SongSetItem", "song" to nameless)
        assertNull(OnSongArchive.files(set(List(4_000) { unnamed }), ImportLimits.MAX_IMPORT_SIZE, TimeZone.UTC))
    }

    @Test
    fun `a song a set plays again and again is read once and played every time`() = runTest {
        val item = item(0, song("a", "Riverlight", "[G]Down by the [D]river", key = "G"))

        assertEquals(500, Regex("Riverlight.cho").findAll(read(set(List(500) { item })).last().text).count())
    }

    @Test
    fun `a damaged archive is read or refused but never fails`() = runTest {
        val bytes = set(List(3) { item(it, song("$it", "Song $it", "[G]Down by the [D]river", key = "G")) })
        val random = Random(7)

        repeat(2_000) {
            val damaged = bytes.copyOf(if (it % 4 == 0) random.nextInt(bytes.size) else bytes.size)
            if (damaged.isNotEmpty()) repeat(1 + it % 5) { damaged[random.nextInt(damaged.size)] = random.nextInt().toByte() }
            OnSongArchive.files(damaged, ImportLimits.MAX_IMPORT_SIZE, TimeZone.UTC)
        }
    }

    private suspend fun read(bytes: ByteArray) = OnSongArchive.files(bytes, ImportLimits.MAX_IMPORT_SIZE, TimeZone.UTC)!!

    private val ImportedFile.text get() = bytes.decodeToString()

    private fun set(items: List<Map<String, Any?>>) = keyedArchive(
        mapOf(
            "\$class" to "SongSet",
            "title" to "Evening",
            "summary" to null,
            "datetime" to mapOf("\$class" to "NSDate", "NS.time" to 788_313_976.75),
            "songs" to mapOf("\$class" to "SongSetItemCollection", "collection" to items),
        ),
    )

    private fun item(order: Int, song: Map<String, Any?>) = mapOf("\$class" to "SongSetItem", "songID" to song["ID"], "orderIndex" to order, "song" to song)

    private fun song(id: String, title: String, content: String, key: String, tempo: Int = 0) = mapOf(
        "\$class" to "Song",
        "ID" to id,
        "title" to title,
        "byline" to "The Invented Band",
        "key" to key,
        "transposedKey" to key,
        "capo" to null,
        "deleted" to 0.0,
        "usefile" to 0.0,
        "content" to mapOf("\$class" to "NSMutableString", "NS.string" to content),
        "notes" to Dictionary(mapOf("tempo" to tempo, "adjustForCapo" to false, "paperSize" to null)),
    )
}
