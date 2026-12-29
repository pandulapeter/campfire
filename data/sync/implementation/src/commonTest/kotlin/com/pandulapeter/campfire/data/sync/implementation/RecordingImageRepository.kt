/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation

import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageSize
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.LibraryImageWriter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Counts what sync tells the pictures about, and runs what sync runs inside [withImagesKept] (with no writer: the app
 * stores pictures, never sync); nothing else of it is sync's to call.
 */
internal class RecordingImageRepository : ImageRepository {

    var changeCount = 0

    override val changes: StateFlow<Long> = MutableStateFlow(0L)

    override val librarySizes: StateFlow<LibraryFileSizes?> get() = throw UnsupportedOperationException()

    override suspend fun loadImage(name: String): ByteArray? = throw UnsupportedOperationException()

    override suspend fun loadImageSize(name: String): ImageSize? = throw UnsupportedOperationException()

    override suspend fun readImageSize(bytes: ByteArray): ImageSize? = throw UnsupportedOperationException()

    override suspend fun loadStagedImage(file: StagedFile): ByteArray? = throw UnsupportedOperationException()

    override suspend fun hashedStagedFile(file: StagedFile): StagedFile? = throw UnsupportedOperationException()

    override suspend fun loadLibraryImageNames(): List<String> = throw UnsupportedOperationException()

    override suspend fun libraryNameOf(content: IncomingContent): ImageIntake = throw UnsupportedOperationException()

    override suspend fun loadLibraryFileSizes(): Map<String, Long> = throw UnsupportedOperationException()

    override suspend fun libraryNameOfAttachment(content: IncomingContent, extension: String): ImageIntake = throw UnsupportedOperationException()

    override suspend fun addDraftImage(bytes: ByteArray): ImageIntake = throw UnsupportedOperationException()

    override suspend fun addDraftAttachment(bytes: ByteArray, extension: String): ImageIntake = throw UnsupportedOperationException()

    override fun holdEditorImages(names: Set<String>) = throw UnsupportedOperationException()

    override suspend fun holdPickedAttachments(names: Set<String>) = throw UnsupportedOperationException()

    override suspend fun clearDraftImages() = throw UnsupportedOperationException()
    override suspend fun releaseDeletedFiles() = throw UnsupportedOperationException()

    override suspend fun holdTakenBackFiles(names: Set<String>) = throw UnsupportedOperationException()

    override suspend fun <T> withImagesKept(block: suspend (LibraryImageWriter) -> T): T = block(
        object : LibraryImageWriter {
            override val heldNames: Set<String> = emptySet()

            override suspend fun addImage(content: IncomingContent): ImageIntake = throw UnsupportedOperationException()

            override suspend fun addAttachment(content: IncomingContent, extension: String): ImageIntake = throw UnsupportedOperationException()

            override suspend fun moveDraftImages(names: Set<String>): Map<String, String> = throw UnsupportedOperationException()
        },
    )

    /** How many [withPruningHeld] blocks are running now. */
    var pruningHolds = 0

    override suspend fun <T> withPruningHeld(block: suspend () -> T): T {
        pruningHolds++
        try {
            return block()
        } finally {
            pruningHolds--
        }
    }

    override fun onLibraryImagesChanged() {
        changeCount++
    }
}
