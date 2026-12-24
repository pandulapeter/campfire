/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.pictures

import com.pandulapeter.campfire.data.formats.image.ImageData
import com.pandulapeter.campfire.data.formats.image.ImageFormats
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.ui.platform.PictureAttempt
import com.pandulapeter.campfire.presentation.ui.platform.pictureAttemptsFor

/**
 * Makes a picture the user adds themselves (the editor's Image button, a picture opened, shared, or dropped alone, or a
 * missing picture's Add image) one the library takes, where the library would refuse it only for its size or for being a
 * HEIC or AVIF photo: such a picture is re-encoded on the device, and the copy is what the ordinary intake is handed, so
 * that its name is its own content's. A picture the library takes as it is is never touched, and nothing arriving by an
 * archive or by sync comes here.
 *
 * @param examine What the library would make of a picture, writing nothing (`ExamineImageUseCase`).
 * @param reencode The platform's re-encoder (`reencodePicture`), replaced by tests.
 * @param work What every fitting is tracked as, for the progress bar to show a slow one.
 */
class PictureFitter(
    private val examine: suspend (bytes: ByteArray) -> ImageIntake,
    private val reencode: suspend (bytes: ByteArray, attempts: List<PictureAttempt>, maxBytes: Long) -> ByteArray?,
    private val work: PictureWork,
) {

    suspend fun fit(bytes: ByteArray): PictureFit = work.track { fitNow(bytes) }

    /** [file] fitted, unless it was never read. */
    suspend fun fit(file: ImportedFile): PictureFit = when (file.unreadReason) {
        ImportedFile.UnreadReason.TOO_LARGE -> PictureFit.TooLargeToRead
        ImportedFile.UnreadReason.COULD_NOT_READ -> PictureFit.CouldNotBeRead
        ImportedFile.UnreadReason.UNOPENED_ARCHIVE, null -> fit(file.bytes)
    }

    private suspend fun fitNow(bytes: ByteArray): PictureFit {
        if (ImageData.isCutOff(bytes)) return PictureFit.CouldNotBeRead
        val reason = (examine(bytes) as? ImageIntake.Refused)?.reason ?: return PictureFit.Kept(bytes)
        if (!isReencodable(bytes, reason)) return PictureFit.Refused(reason)
        val copy = reencode(bytes, pictureAttemptsFor(ImageFormats.signatureFormatOf(bytes)), ImportLimits.MAX_IMAGE_FILE_SIZE)
        return when {
            copy == null || examine(copy) !is ImageIntake.Accepted -> PictureFit.Refused(reason)
            reason == ImageRefusal.UNSUPPORTED_FORMAT -> PictureFit.Converted(copy)
            else -> PictureFit.Shrunk(copy)
        }
    }

    /**
     * Whether a copy is worth trying: a picture too large in pixels, one too large in bytes that is a picture at all by its
     * signature (an SVG or a large document named as a picture is not), and a HEIC or AVIF photo. An SVG is never drawn
     * into pixels, since its size is whatever it is drawn at.
     */
    private fun isReencodable(bytes: ByteArray, reason: ImageRefusal) = when (reason) {
        ImageRefusal.TOO_MANY_PIXELS -> true
        ImageRefusal.TOO_LARGE -> ImageFormats.signatureFormatOf(bytes) != null || ImageFormats.isHeif(bytes)
        ImageRefusal.UNSUPPORTED_FORMAT -> ImageFormats.isHeif(bytes)
        ImageRefusal.NOT_AN_IMAGE -> false
    }
}
