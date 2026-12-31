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

import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.source.local.api.FollowedTake
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.staging.ImportStaging
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FollowedLocalSourceImplTest {

    private val storage = InMemoryFileStorage()
    private val staging = ImportStaging(storage, Logger.Standard)
    private val source = FollowedLocalSourceImpl(storage, staging, Logger.Standard)

    private val picture = byteArrayOf(1, 2, 3)
    private val pictureName = Sha256.hashToHex(picture) + ".png"

    @Test
    fun `a followed setlist names its songs and itself by the link and is never archived`() = runTest {
        assertIs<FollowedTake.Taken>(take(gig(SONG)))

        val bundle = assertNotNull(source.load(KEY))
        val setlist = assertNotNull(bundle.setlist)
        assertEquals("followed:$KEY/gig.setlist.json", setlist.fileName)
        assertEquals("followed:$KEY/song.cho", setlist.entries.single().songFileName)
        assertEquals(2, setlist.entries.single().transposition)
        assertFalse(setlist.isArchived)
        val song = bundle.songs.single()
        assertEquals("followed:$KEY/song.cho", song.fileName)
        assertEquals("song", song.title)
        assertFalse(song.canUpdateFileName)
        assertEquals(SONG, source.readSong(FollowedName(KEY, "song.cho")))
        assertNull(source.readSong(FollowedName(KEY, "gig.setlist.json")))
        assertNull(source.readSong(FollowedName(KEY, "other.cho")))
        assertTrue("\"title\"" in assertNotNull(source.readSetlistDocument(FollowedName(KEY, "gig.setlist.json"))))
        assertNull(source.readSetlistDocument(FollowedName(KEY, "song.cho")))
    }

    @Test
    fun `a picture is read by its content name and one holding anything else is not`() = runTest {
        val forged = "0".repeat(64) + ".png"
        take(gig(SONG, ZipEntry("images/$pictureName", picture), ZipEntry("images/$forged", picture)))

        assertContentEquals(picture, source.readLibraryFile(KEY, pictureName))
        assertNull(source.readLibraryFile(KEY, forged))
    }

    @Test
    fun `a picture attached as a file is read at any size a song may attach`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        val file = ByteArray(ImportLimits.MAX_IMPORT_SIZE.toInt() + 1)
        val name = Sha256.hashToHex(file) + ".png"
        take(gig(SONG, ZipEntry("images/$name", file)))

        assertEquals(file.size, source.readLibraryFile(KEY, name)?.size)
    }

    @Test
    fun `a damaged or cut off or newer version leaves the last good one`() = runTest {
        take(gig(SONG))
        val changed = gig("{title: Other}", ZipEntry("images/$pictureName", picture))

        assertEquals(FollowedTake.Unreadable, take(changed.copyOf(changed.size - 30)))
        assertEquals(FollowedTake.Unreadable, take(changed.copyOf().also { bytes -> bytes[bytes.indexOfPicture()] = 9 }))
        assertEquals(FollowedTake.Unreadable, take(ZipWriter.write(listOf(ZipEntry("song.cho", SONG.encodeToByteArray())))))
        assertEquals(FollowedTake.FromNewerVersion, take(ZipWriter.write(listOf(ZipEntry("gig.setlist.json", """{"version":2,"title":"Gig"}""".encodeToByteArray())))))

        assertEquals(SONG, source.readSong(FollowedName(KEY, "song.cho")))
    }

    @Test
    fun `a name the copy holds twice is one song - the one its text is read from`() = runTest {
        val other = ZipEntry("song.cho", "{title: Other}".encodeToByteArray())

        assertEquals("song", assertIs<FollowedTake.Taken>(take(gig(SONG, other))).bundle.songs.single().title)
        assertEquals("song", source.load(KEY)?.songs?.single()?.title)
        assertEquals(SONG, source.readSong(FollowedName(KEY, "song.cho")))
    }

    @Test
    fun `the same bytes again are no new version`() = runTest {
        take(gig(SONG))

        assertEquals(FollowedTake.Same, take(gig(SONG)))
    }

    @Test
    fun `a waiting version is read only once it is promoted`() = runTest {
        take(gig(SONG))
        val changed = gig("{title: Other}")

        assertIs<FollowedTake.Taken>(take(changed, isWaiting = true))
        assertEquals("song", source.load(KEY)?.songs?.single()?.title)
        assertEquals(FollowedTake.Same, take(changed, isWaiting = true))

        assertTrue(source.promote(KEY))
        assertFalse(source.promote(KEY))
        assertEquals("Other", source.load(KEY)?.songs?.single()?.title)
    }

    @Test
    fun `a song changed to a text of the same length is another song`() = runTest {
        val before = assertIs<FollowedTake.Taken>(take(gig("[D]One"))).bundle.songs.single()
        val after = assertIs<FollowedTake.Taken>(take(gig("[G]One"))).bundle.songs.single()

        assertTrue(before.lastModified > 0)
        assertTrue(after.lastModified >= before.lastModified)
    }

    @Test
    fun `the end of a copy is its whole directory so that any change of a file changes it`() = runTest {
        take(gig("[G]One"))
        val end = assertNotNull(source.endOf(KEY))
        val kept = gig("[G]One")
        val changed = gig("[A]One")

        assertEquals(kept.size, changed.size)
        assertEquals(end.version, SharedCopyCheck.versionOf(kept.size.toLong(), kept.copyOfRange(kept.size - end.size, kept.size)))
        assertNotEquals(end.version, SharedCopyCheck.versionOf(changed.size.toLong(), changed.copyOfRange(changed.size - end.size, changed.size)))
        assertNull(source.endOf("other"))
    }

    @Test
    fun `a copy is staged for an import and the kept one stays`() = runTest {
        take(gig(SONG))

        val staged = assertNotNull(source.stage(KEY))

        assertContentEquals(gig(SONG), storage.readBytes(StorageDirectory.IMPORTS, staged.name))
        assertNotNull(source.load(KEY))
        assertNull(source.stage("other"))
    }

    @Test
    fun `a copy is written out for an export byte for byte`() = runTest {
        take(gig(SONG))
        val written = mutableListOf<Byte>()
        val sink = object : ExportSink {
            override val position get() = written.size.toLong()

            override suspend fun write(bytes: ByteArray, offset: Int, length: Int) {
                written += bytes.copyOfRange(offset, offset + length).asList()
            }
        }

        assertTrue(source.write(KEY, sink))
        assertContentEquals(gig(SONG), written.toByteArray())
        assertFalse(source.write("other", sink))
    }

    @Test
    fun `what no link names is deleted`() = runTest {
        take(gig(SONG))
        take(gig(SONG), key = "other")
        take(gig("{title: Other}"), key = "other", isWaiting = true)

        source.deleteAllBut(setOf(KEY))

        assertEquals(listOf("$KEY.zip"), storage.listNames(StorageDirectory.FOLLOWED))
    }

    private suspend fun take(zip: ByteArray, key: String = KEY, isWaiting: Boolean = false) =
        source.take(key = key, kind = SharedLinkKind.SETLIST, file = staged(zip), isWaiting = isWaiting)

    private suspend fun staged(zip: ByteArray): StagedFile =
        staging.openArchive(staging.newRequest(), announcedSize = null).run {
            write(zip, 0, zip.size)
            finish()
        }

    private suspend fun gig(song: String, vararg others: ZipEntry) = ZipWriter.write(
        listOf(
            ZipEntry("gig.setlist.json", """{"title":"Gig","date":"2026-12-24","isArchived":true,"songs":[{"file":"song.cho","transposition":2}]}""".encodeToByteArray()),
            ZipEntry("song.cho", song.encodeToByteArray()),
        ) + others,
    )

    /** Where the picture's three bytes are, stored or deflated: right after its name in its local header. */
    private fun ByteArray.indexOfPicture(): Int {
        val name = pictureName.encodeToByteArray()
        return (0..size - name.size).first { start -> name.indices.all { this[start + it] == name[it] } } + name.size
    }

    private companion object {
        const val KEY = "0123456789abcdef0123456789abcdef"
        const val SONG = "{key: G}\n[G]One"
    }
}
