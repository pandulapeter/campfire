/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

/**
 * A text field a [BackingDraft] writes its edits into, whose own undo history is the text's only one: the song editor's,
 * whose Backing page edits the text its Text page types. The draft keeps no history of its own beside it, and follows
 * whatever else the field comes to hold ([BackingDraft.follow]).
 */
fun interface BackingDraftField {

    /** Writes [text] into the field as one step of its history, the same step as the write before it where both name [merge]. */
    fun write(text: String, merge: Any?)
}
