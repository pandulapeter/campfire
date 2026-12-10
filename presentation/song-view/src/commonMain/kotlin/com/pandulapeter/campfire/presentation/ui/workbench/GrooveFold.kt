/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Whether the song editor's Visual pane folds its groove and tempo into one row ([GrooveFoldRow]), so that the song comes
 * first. Held by the editor rather than the pane, which is composed anew each time it is shown, so the choice lasts while
 * the editor is open; it starts folded.
 */
@Stable
class GrooveFold {

    var isFolded by mutableStateOf(true)
        private set

    /** Folds the groove and tempo where [isFolded], else unfolds them, a breadcrumb of either. */
    fun fold(isFolded: Boolean) {
        if (this.isFolded == isFolded) return
        println(if (isFolded) "Backing groove and tempo hidden" else "Backing groove and tempo shown")
        this.isFolded = isFolded
    }
}
