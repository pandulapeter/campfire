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

import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.importing.ImportBookkeeping
import com.pandulapeter.campfire.data.model.importing.ImportBudget
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.data.source.local.api.ImportStagingLocalSource
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.JvmFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.domain.api.export.ExportLibraryUseCase
import com.pandulapeter.campfire.domain.api.importing.ApplyImportUseCase
import com.pandulapeter.campfire.domain.api.importing.DeleteImportStagingUseCase
import com.pandulapeter.campfire.domain.api.importing.PrepareImportUseCase
import kotlinx.coroutines.CancellationException
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * One device with an empty library in a folder of its own, wired as the app wires it (every data module and the domain's
 * use cases over a [JvmFileStorage]), but for the network: a picture an imported song names by its address is answered
 * by [LinkedPictures] rather than downloaded. [import] takes an archive the way a picked file reaches the import,
 * received into the staging folder, through the review's preparation and Import with every entry chosen, and then
 * settles it as the app does.
 */
internal class ImportApp : AutoCloseable {

    private val root: File = Files.createTempDirectory("campfire-import").toFile()

    /**
     * As much free space as a phone often has, whatever this machine has, so that what the import sets aside for an
     * archive is judged against a phone's room, as it would be judged there.
     */
    private val storage = object : FileStorage by JvmFileStorage(root) {
        override suspend fun availableSpace(directory: StorageDirectory) = PHONE_FREE_SPACE
    }
    private val koinApplication = importGraph(storage = storage, downloads = LinkedPictures)
    private val koin = koinApplication.koin

    /** [archive] received into the staging folder, as the intake receives one, and imported. */
    suspend fun import(name: String, archive: ByteArray) = importFile(staged(name, archive))

    private suspend fun staged(name: String, bytes: ByteArray) = ImportedFile(
        name = name,
        bytes = ByteArray(0),
        staged = koin.get<ImportStagingLocalSource>().receiveArchive(announcedSize = bytes.size.toLong()).run {
            write(bytes, 0, bytes.size)
            finish()
        },
    )

    /**
     * A file picked as the platforms read one ([ImportBudget.take]): an archive by its
     * name or its bytes received into the staging folder, anything else read whole or left unread as a picker leaves it.
     */
    suspend fun importPicked(name: String, bytes: ByteArray) = importPicked(listOf(name to bytes))

    /** [importPicked] of several files picked together. */
    suspend fun importPicked(files: List<Pair<String, ByteArray>>): ImportOutcome {
        val budget = ImportBudget()
        val picked = files.map { (name, bytes) ->
            budget.take(
                name = name,
                size = bytes.size.toLong(),
                head = bytes.copyOf(minOf(bytes.size, ImportLimits.SNIFF_LENGTH)),
                readBytes = { bytes },
                stage = { staged(name, bytes) },
            ) ?: fail("$name was not read")
        }
        return importFile(*picked.toTypedArray())
    }

    /** The whole library as the app exports it, failing where the export leaves anything out. */
    suspend fun exportLibrary(): ByteArray {
        val result = koin.get<ExportLibraryUseCase>()(leftOut = emptySet()) ?: fail("The library did not export")
        if (result.skippedFileNames.isNotEmpty()) fail("The export left out ${result.skippedFileNames}")
        return when (val content = result.file.content) {
            is ExportedContent.Bytes -> content.bytes
            is ExportedContent.TemporaryFile -> File(content.path).readBytes()
        }
    }

    private suspend fun importFile(vararg files: ImportedFile): ImportOutcome {
        val outcome = try {
            val plan = koin.get<PrepareImportUseCase>()(files.toList())
            val result = koin.get<ApplyImportUseCase>()(plan = plan, choices = ImportChoices(), bookkeeping = ImportBookkeeping())
            ImportOutcome(plan = plan, result = result, library = library(), failure = null)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            ImportOutcome(plan = null, result = null, library = library(), failure = exception::class.simpleName + ": " + exception.message)
        }
        koin.get<DeleteImportStagingUseCase>()(files.mapNotNull { it.staged })
        assertEquals(emptyList(), storage.listNames(StorageDirectory.IMPORTS), "The staging folder after importing ${files.map { it.name }} settled")
        return outcome
    }

    /** Every file under `library/` by its path, as the SHA-256 of its bytes. */
    fun library(): Map<String, String> {
        val library = File(root, "library")
        return library.walkTopDown().filter { it.isFile }.associate { it.relativeTo(library).invariantSeparatorsPath to Sha256.hashToHex(it.readBytes()) }
    }

    /** Writes [text] straight into the library file at [path] (relative to `library/`), as another version or a hand would. */
    fun writeLibraryFile(path: String, text: String) = File(File(root, "library"), path).run {
        parentFile.mkdirs()
        writeText(text)
    }

    /** The text of the library file at [path] (relative to `library/`), for a difference to be explained by. */
    fun libraryText(path: String) = File(File(root, "library"), path).readText()

    override fun close() {
        koinApplication.close()
        root.deleteRecursively()
    }

    private companion object {
        const val PHONE_FREE_SPACE = 1L shl 30
    }

    /**
     * Each address answered with a small picture of its own, the same on every device, so that the pictures songs name by
     * address are planned and written as the app would plan them, and charged against the same budgets.
     */
    private object LinkedPictures : ImportDownloadRepository {

        override suspend fun checkSharedCopy(link: SharedLink.CloudCopy, endSize: Int): SharedCopyCheck = SharedCopyCheck.Unreachable

        override suspend fun downloadSharedLink(link: SharedLink.Readable, maxSizeBytes: Long, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit): ImportDownload =
            throw NotImplementedError("An import of a file never downloads one.")

        override suspend fun download(url: String, onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit): ImportDownload =
            throw NotImplementedError("An import of a file never downloads one.")

        override suspend fun downloadPicture(url: String, maxSizeBytes: Long) =
            ImportDownload.File(name = url.substringAfterLast('/'), bytes = TestPictures.png(seed = url.hashCode(), size = 2_000))
    }
}
