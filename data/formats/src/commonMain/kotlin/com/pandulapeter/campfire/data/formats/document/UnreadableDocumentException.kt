/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

/**
 * A document that is whole but gives nothing to import: a scan, letters no font names, or more than is read of one
 * document. Any other failure of an extractor means that the file is not what its extension says, or no longer is.
 */
open class UnreadableDocumentException(message: String) : IllegalArgumentException(message)

/** Like `require`, for what a whole document holds rather than for its format. */
internal inline fun requireReadable(condition: Boolean, message: () -> String) {
    if (!condition) throw UnreadableDocumentException(message())
}
