/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.formats.image.ImageData
import com.pandulapeter.campfire.data.formats.image.ImageFormats
import com.pandulapeter.campfire.data.formats.image.ImageInfo
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.image.ImageSize
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.hashing.Sha256

/** The rules a picture or an attachment is taken into the library by, the same for every way it arrives. */
internal object LibraryImages {

    /** What [examine] found: why the picture is refused, else the extension it is named with. */
    class Examined(val refusal: ImageRefusal?, val extension: String)

    /**
     * The size the picture [bytes] holds whole is shown at, or null where it is none to show: refused by [examine], or cut
     * off inside its data ([ImageData.isCutOff]), which its head does not say, so that a song shows it as missing.
     */
    fun shownSizeOf(bytes: ByteArray): ImageSize? =
        ImageInfo.of(bytes)?.takeUnless { ImageData.isCutOff(bytes) }?.let { ImageSize(width = it.width, height = it.height) }

    /** Judged by the bytes alone, never by the name a picture arrived with. */
    fun examine(bytes: ByteArray) = examine(head = bytes, size = bytes.size.toLong())

    /**
     * [examine] of a picture of [size] bytes from its [head], its first [ImageInfo.MAX_HEADER_BYTES] (or all of it), which
     * is everything a picture's header is read from: a staged picture is judged without being read whole, exactly as it
     * would be in memory.
     */
    fun examine(head: ByteArray, size: Long): Examined {
        if (size > ImportLimits.MAX_IMAGE_FILE_SIZE) return Examined(ImageRefusal.TOO_LARGE, "")
        val info = ImageInfo.of(head) ?: return Examined(
            refusal = when {
                ImageInfo.isOverPixelLimit(head) -> ImageRefusal.TOO_MANY_PIXELS
                ImageFormats.isRefusedImage(head) -> ImageRefusal.UNSUPPORTED_FORMAT
                else -> ImageRefusal.NOT_AN_IMAGE
            },
            extension = "",
        )
        return Examined(refusal = null, extension = info.format.extension)
    }

    /** [examineAttachment] of a file in memory. */
    fun examineAttachment(bytes: ByteArray, extension: String) = examineAttachment(size = bytes.size.toLong(), extension = extension)

    /**
     * Judged by its [size] and the [extension] it arrived with alone, lowercased (with or without its dot): an attachment
     * may be anything of [LibraryFiles.ATTACHMENT_EXTENSIONS], so its bytes say nothing a header could check.
     */
    fun examineAttachment(size: Long, extension: String): Examined {
        val named = extension.lowercase().let { if (it.startsWith('.')) it else ".$it" }
        return when {
            size > ImportLimits.MAX_ATTACHMENT_FILE_SIZE -> Examined(ImageRefusal.TOO_LARGE, "")
            named !in LibraryFiles.ATTACHMENT_EXTENSIONS -> Examined(ImageRefusal.UNSUPPORTED_FORMAT, "")
            else -> Examined(refusal = null, extension = named)
        }
    }

    /**
     * The names [bytes] may take, shortest first: its SHA-256's first [LibraryFiles.MIN_IMAGE_NAME_DIGITS] hex digits,
     * then one more at a time, for the rare different picture that took the shorter one. Every one passes
     * [LibraryFiles.isLibraryFileNamedFor], which is how sync tells a picture from a damaged one. Hashing an attachment
     * takes seconds, so the caller runs this on a computation dispatcher.
     */
    suspend fun contentNames(bytes: ByteArray, extension: String) = contentNamesOf(Sha256.hashToHexYielding(bytes), extension)

    /** [contentNames] of a file whose SHA-256 is [hex], hashed where it lies. */
    fun contentNamesOf(hex: String, extension: String): Sequence<String> =
        (LibraryFiles.MIN_IMAGE_NAME_DIGITS..LibraryFiles.MAX_IMAGE_NAME_DIGITS).asSequence().map { hex.take(it) + extension }

    /**
     * The names [content] may take ([contentNames]): a staged file's from the SHA-256 its staging took over
     * exactly the bytes it wrote, so it is never read whole for it. Null for a staged file with no hash (an archive), which
     * is nothing a song shows or attaches.
     */
    suspend fun contentNamesOf(content: IncomingContent, extension: String) = when (content) {
        is IncomingContent.Bytes -> contentNames(content.bytes, extension)
        is IncomingContent.Staged -> content.file.sha256Hex?.let { contentNamesOf(it, extension) }
    }
}
