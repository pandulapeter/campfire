/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import java.io.File
import java.nio.file.Files

/**
 * [arrived] with the files its songs name, found where they lie on the disk: one a folder's walk left unread is received after
 * all, and one that was not chosen is added after the rest. Each is copied into the staging folder, never held in memory.
 */
internal fun withFilesBesideSongs(arrived: List<Pair<File, ImportedFile>>, receiver: ArchiveReceiver): List<ImportedFile> {
    val read = arrived.map { (file, imported) -> file to imported.copy(folder = file.folderPath()) }
    val beside = read.flatMapTo(linkedSetOf()) { (file, imported) -> imported.songFileSources.mapNotNull { file.fileBeside(it) } }
    if (beside.isEmpty()) return read.map { it.second }
    println("Import: ${beside.size} files named by the songs found beside them.")
    val known = read.map { (file, imported) ->
        val isWanted = beside.remove(file.realFile()) && imported.bytes.isEmpty() && imported.receiving == null
        if (isWanted) receiver.companionOf(file) else imported
    }
    return known + beside.map { receiver.companionOf(it) }
}

/**
 * The file this song names as [source], looked for as an archive's is: beside the song, then in an `images` folder there,
 * then by its bare name in both. Never outside the song's own folder, by a path or a link, and only of a type a song can
 * show or attach, since the song may be anybody's.
 */
internal fun File.fileBeside(source: String): File? {
    if ("://" in source) return null
    val folder = realFile()?.parentFile ?: return null
    val path = source.replace('\\', '/')
    return listOf(path, path.substringAfterLast('/')).distinct()
        .flatMap { listOf(it, LibraryFiles.ARCHIVE_FILES_FOLDER + it) }
        .firstNotNullOfOrNull { candidate ->
            // Judged by its spelling before the disk is asked: a rooted name is looked up where it points, which on Windows
            // may be another computer (`\\host\share\a.png`).
            folder.resolve(candidate).normalize().takeIf { it.startsWith(folder) }?.realFile()?.takeIf { file ->
                file.isFile && file.startsWith(folder) && file.length() in 1..ImportLimits.MAX_ATTACHMENT_FILE_SIZE &&
                    !LibraryFiles.isHiddenFileName(file.name) && LibraryFiles.isAttachmentFileName(file.name)
            }
        }
}

/** This file with every link in its path followed, or null where there is none. */
private fun File.realFile(): File? = runCatching { toPath().toRealPath().toFile() }.getOrNull()

/** The folder this file really lies in, as [ImportedFile.folder] says it, or null where it cannot be found. */
private fun File.folderPath(): String? = realFile()?.parentFile?.path?.replace('\\', '/')

/** Opened only once its turn comes, see [ArchiveReceiver.receiveCompanion]. */
private fun ArchiveReceiver.companionOf(file: File) = receiveCompanion(name = file.name, announcedSize = file.length()) { copy ->
    Files.newInputStream(file.toPath()).use { it.copyInto(copy, expectedSize = file.length()) }
}.copy(folder = file.folderPath())
