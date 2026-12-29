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

import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.source.local.implementation.model.EditorDraftDocument

internal fun EditorDraftDocument.toModel(listedNameOf: (String) -> String): EditorDraft = EditorDraft(
    fileName = listedNameOf(fileName),
    text = text,
    startingTextHash = startingTextHash,
    isSetAside = isSetAside,
    isDrawing = isDrawing,
    setAside = setAside?.toModel(listedNameOf),
)

internal fun EditorDraft.toEditorDraftDocument(): EditorDraftDocument = EditorDraftDocument(
    fileName = fileName,
    text = text,
    startingTextHash = startingTextHash,
    isSetAside = isSetAside,
    isDrawing = isDrawing,
    setAside = setAside?.toEditorDraftDocument(),
)
