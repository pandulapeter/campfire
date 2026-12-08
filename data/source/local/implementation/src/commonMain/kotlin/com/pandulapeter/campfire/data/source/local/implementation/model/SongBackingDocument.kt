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

/** The on-disk shape of `song-backing.json`, Edit backing's working text and the song it edits. Only gains fields. */
@Serializable
internal data class SongBackingDocument(
    val fileName: String,
    val fileText: String,
    val openedText: String,
    val text: String,
)
