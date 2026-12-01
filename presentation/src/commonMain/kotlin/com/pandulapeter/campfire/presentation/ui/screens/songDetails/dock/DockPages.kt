/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.runtime.mutableStateMapOf
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper

/**
 * What the pages composed hand the dock: each page's [contents] and its stepper, which says where its reader is headed
 * ([steppers]), by its index.
 */
internal class DockPages {
    val contents = mutableStateMapOf<Int, DockContent>()
    val steppers = mutableStateMapOf<Int, SongStepper>()
}
