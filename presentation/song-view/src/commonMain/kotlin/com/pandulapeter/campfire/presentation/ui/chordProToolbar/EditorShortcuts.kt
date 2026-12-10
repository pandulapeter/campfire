/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

/**
 * Which Shortcuts the rows offer: a song's, every directive the app shows ([SONG], the song editor's), or a backing
 * draft's ([BACKING], the Backing screen's Text view), only what a groove and a chord chart are written with: the key,
 * the key change, the tempo, and the time signature, the Grid and Backing menus, and on a plain line the chord and its
 * shape. The caret's other contexts (a grid's row, a chord, a backing line's parts) are the same in both.
 */
enum class EditorShortcuts { SONG, BACKING }
