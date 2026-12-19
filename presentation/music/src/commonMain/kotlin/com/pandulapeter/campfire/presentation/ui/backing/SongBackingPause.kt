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
 * A song's backing paused on song details (`SongBackingPlayback.pause`): the song [fileName], the loop's [bar] it plays
 * again from, and the [text] it was paused in, whose change forgets the pause.
 */
@Immutable
data class SongBackingPause(val fileName: String, val bar: Int, val text: String)
