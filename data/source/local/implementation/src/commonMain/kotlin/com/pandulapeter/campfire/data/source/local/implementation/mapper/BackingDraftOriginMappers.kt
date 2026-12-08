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

import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.data.source.local.implementation.model.BackingDraftOriginDocument

internal fun BackingDraftOriginDocument.toModel(): GrooveOrigin? = when {
    grooveFileName != null && grooveText != null -> GrooveOrigin.Library(fileName = grooveFileName, text = grooveText)
    builtInId != null -> GrooveOrigin.BuiltIn(id = builtInId)
    else -> null
}

internal fun GrooveOrigin.toDocument() = when (this) {
    is GrooveOrigin.BuiltIn -> BackingDraftOriginDocument(builtInId = id)
    is GrooveOrigin.Library -> BackingDraftOriginDocument(grooveFileName = fileName, grooveText = text)
}
