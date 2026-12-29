/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.source.local.implementation.model.BackingDraftOriginDocument

internal fun BackingDraftOriginDocument.toModel(listedNameOf: (String) -> String): StyleOrigin? = when {
    styleFileName != null && styleText != null -> StyleOrigin.Library(fileName = listedNameOf(styleFileName), text = styleText)
    builtInId != null -> StyleOrigin.BuiltIn(id = builtInId)
    else -> null
}

internal fun StyleOrigin.toDocument() = when (this) {
    is StyleOrigin.BuiltIn -> BackingDraftOriginDocument(builtInId = id)
    is StyleOrigin.Library -> BackingDraftOriginDocument(styleFileName = fileName, styleText = text)
}
