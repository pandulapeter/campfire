/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import kotlinx.serialization.Serializable

/**
 * Which setlist the setlists screen holds open, the rest folded to their headers: one device's view of the list, so
 * never a field of the setlist files, which travel through sync and export.
 */
@Serializable
sealed interface SetlistExpansion {

    /** Nothing chosen yet: the first setlist listed is open, so a first visit reads as the list always has. */
    @Serializable
    data object Unchosen : SetlistExpansion

    /** The setlist [fileName] chose to be open, or none at all once the open one was folded away. */
    @Serializable
    data class Chosen(val fileName: String?) : SetlistExpansion
}
