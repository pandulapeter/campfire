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

import com.pandulapeter.campfire.data.formats.image.ImageLocation
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile

/**
 * A picture the user adds, without the place it was taken at, which a song's exports and shared links would hand on. Only
 * for such a picture: one that came by an import, sync, or its address is named by its content, which must stay the same
 * on every device. One too large to be kept as it is stays untouched, since its smaller copy carries no metadata.
 */
internal fun ImportedFile.withoutLocation(): ImportedFile {
    if (bytes.size > ImportLimits.MAX_IMAGE_FILE_SIZE) return this
    val cut = ImageLocation.cutFrom(bytes)
    return if (cut === bytes) this else copy(bytes = cut)
}
