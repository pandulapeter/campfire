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

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.source.local.api.ImageLocalSource
import com.pandulapeter.campfire.data.source.local.api.ImageShelf

/** Zero where the folder cannot be listed, so that a failure leaves Settings showing the songs' size rather than none. */
internal suspend fun ImageLocalSource.listLibrarySizes(logger: Logger): LibraryFileSizes {
    val sizes = logger.recovering(describe = { "Could not list the library's files: ${it::class.simpleName}" }, fallback = { emptyMap() }) {
        listImageSizes(ImageShelf.LIBRARY)
    }
    val draftSizes = logger.recovering(describe = { "Could not list the draft's files: ${it::class.simpleName}" }, fallback = { emptyMap() }) {
        listImageSizes(ImageShelf.DRAFT)
    }
    val (pictures, attachments) = sizes.entries.partition { LibraryFiles.isLibraryImageName(it.key) }
    return LibraryFileSizes(
        picturesSize = pictures.sumOf { it.value },
        attachmentsSize = attachments.sumOf { it.value },
        fileSizes = draftSizes + sizes,
    )
}
