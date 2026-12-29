/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import kotlinx.serialization.Serializable

/** The on-disk shape of `editor-draft.json`: the song the editor was open on, the text it held, and what it was typed over, see `EditorDraft`. */
@Serializable
internal data class EditorDraftDocument(
    val fileName: String,
    val text: String,
    val startingTextHash: String? = null,
    val isSetAside: Boolean = false,
    val isDrawing: Boolean = false,
    val setAside: EditorDraftDocument? = null,
)
