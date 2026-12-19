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

import androidx.compose.runtime.Immutable

/**
 * The section a press started a song's backing from or moved it to ([section]), until its first bar is heard
 * (`SongBackingPlayback.pending`), and whether the playing backing was moved there ([isMove]) rather than started: a moved
 * loop plays on in the bar heard until the move's bar line, so only a move's section is where a pause belongs before it.
 */
@Immutable
data class PendingSection(
    val section: SongBackingSection,
    val isMove: Boolean,
)
