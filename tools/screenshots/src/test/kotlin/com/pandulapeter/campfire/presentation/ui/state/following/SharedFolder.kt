/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.following

import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.domain.api.importing.ReceiveImportArchiveUseCase
import com.pandulapeter.campfire.presentation.ui.state.importing.stage
import org.koin.dsl.module
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * The cloud folder of whoever shared a link, whose copy a test replaces.
 *
 * @param setlist The title of the setlist the copy is of, null for a copy of [songs] alone.
 */
internal class SharedFolder(private val setlist: String?, vararg songs: String) {

    fun module() = module { single<ImportDownloadRepository> { Downloads(receiveArchive = get()) } }

    @Volatile
    var songs = songs.toList()

    /** What a link to the copy is answered with, staged as a real download is. */
    private inner class Downloads(private val receiveArchive: ReceiveImportArchiveUseCase) : ImportDownloadRepository {

        override suspend fun download(url: String, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) = ImportDownload.Unreachable

        override suspend fun checkSharedCopy(link: SharedLink.CloudCopy, endSize: Int): SharedCopyCheck = SharedCopyCheck.Version(songs.joinToString())

        override suspend fun downloadSharedLink(link: SharedLink.Readable, maxSizeBytes: Long, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit) =
            ImportDownload.File(name = "copy.zip", bytes = ByteArray(0), staged = receiveArchive.stage(copyOf(songs)))

        override suspend fun downloadPicture(url: String, maxSizeBytes: Long) = ImportDownload.Unreachable
    }

    private fun copyOf(songs: List<String>): ByteArray {
        val archive = ByteArrayOutputStream()
        ZipOutputStream(archive).use { zip ->
            setlist?.let { title ->
                zip.putNextEntry(undated("$title.setlist.json"))
                zip.write("""{"title": "$title", "date": "2026-05-01", "songs": [${songs.joinToString { """{"file": "$it.cho"}""" }}]}""".encodeToByteArray())
            }
            songs.forEach { song ->
                zip.putNextEntry(undated("$song.cho"))
                zip.write("{title: $song}\n{artist: The Senders}\n\n{start_of_verse}\n[G]Words of $song\n{end_of_verse}\n".encodeToByteArray())
            }
        }
        return archive.toByteArray()
    }

    /** The same files make the same bytes whenever they are packed, as a sender's do. */
    private fun undated(name: String) = ZipEntry(name).apply { time = 0 }
}
