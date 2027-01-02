/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.songCard

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow

/** The [note] on a song's place in a setlist, under everything the card says of the song itself. */
@Composable
fun SongCardPlaceNote(note: String) = Text(
    text = note,
    maxLines = MAX_LINES,
    overflow = TextOverflow.Ellipsis,
)

/** More than a note of the longest kind takes on a phone. */
private const val MAX_LINES = 6
