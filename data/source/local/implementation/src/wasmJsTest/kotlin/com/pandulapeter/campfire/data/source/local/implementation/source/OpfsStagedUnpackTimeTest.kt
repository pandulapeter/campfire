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
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.source.local.implementation.staging.ImportStaging
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.OpfsFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.testing.TIMED_TEST_TIMEOUT
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * The web's time for the largest count of entries the large-archive tests import: a ZIP64 archive of 70,000 entries
 * staged in the origin private file system and unpacked by the wasm target in headless Chrome (`wasmJsBrowserTest`),
 * where every read of the staged file is a promise. It must grow with the entries alone: each local header read once and
 * the `File` snapshot reused, so the walks over it do not turn into minutes.
 */
class OpfsStagedUnpackTimeTest {

    private val storage = OpfsFileStorage(rootSegments = listOf("campfire-staged-unpack-${Uuid.random()}"))

    @AfterTest
    fun tearDown() = runTest {
        storage.listNames(StorageDirectory.IMPORTS).forEach { storage.delete(StorageDirectory.IMPORTS, it) }
    }

    @Test
    fun `a staged archive of 70000 entries is unpacked in time proportional to its entries`() = runTest(timeout = TIMED_TEST_TIMEOUT) {
        val staging = ImportStaging(storage, Logger { })
        val source = ArchiveLocalSourceImpl(logger = Logger { }, fileStorage = storage, importStaging = staging)
        assertTakesTimeInProportion(wholeSize = ENTRY_COUNT, inputOf = { size -> size / 4 to stagedArchiveOf(size, staging) }) { (songCount, staged) ->
            val unpacked = source.unpack(archive = staged, maxSize = ImportLimits.MAX_IMPORT_SIZE)
            assertEquals(songCount, unpacked.size)
            assertTrue(unpacked.all { file -> file.images.singleOrNull()?.content is IncomingContent.Staged })
        }
    }

    /** An archive of [entryCount] entries handed to [staging]: a quarter songs, a quarter their pictures, the rest no song's. */
    private suspend fun stagedArchiveOf(entryCount: Int, staging: ImportStaging): StagedFile {
        val songCount = entryCount / 4
        val archive = ZipWriter.write(
            (0 until songCount).map { ZipEntry("Songs/song_$it.cho", "{title: Song $it}\n{image: src=p$it.png}\n[C]La $it\n".encodeToByteArray()) } +
                (0 until songCount).map { ZipEntry("Songs/p$it.png", picture(it)) } +
                (0 until entryCount - 2 * songCount).map { ZipEntry("__MACOSX/Songs/._$it", byteArrayOf(0, 5, 22, 7)) },
        )
        val sink = staging.openArchive(staging.newRequest(), announcedSize = archive.size.toLong())
        var offset = 0
        while (offset < archive.size) {
            val length = minOf(SLICE_SIZE, archive.size - offset)
            sink.write(archive, offset, length)
            offset += length
        }
        return sink.finish()
    }

    /** A PNG header the import reads as a picture, then bytes of its own. */
    private fun picture(seed: Int): ByteArray {
        fun u32(value: Int) = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())
        val header = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + u32(13) + "IHDR".encodeToByteArray() +
            u32(64) + u32(48) + byteArrayOf(8, 2, 0, 0, 0) + u32(0)
        return header + u32(seed) + u32(seed * 31)
    }

    private companion object {
        const val ENTRY_COUNT = 70_000
        const val SLICE_SIZE = 1024 * 1024
    }
}
