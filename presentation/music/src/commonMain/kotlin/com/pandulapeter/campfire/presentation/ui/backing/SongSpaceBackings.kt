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

import androidx.compose.runtime.mutableStateMapOf
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination

/**
 * Whether the song each song details screen of [backStack] is reading has a backing Space would play (its page's
 * `SongBackingControls.starts`), by [CampfireDestination.SongDetails.id], reported by the screen: what the shortcuts
 * lists name Space by, which are drawn outside the screen. Snapshot state, observable.
 */
class SongSpaceBackings(private val backStack: List<CampfireDestination>) {

    private val hasBackingById = mutableStateMapOf<String, Boolean>()

    /**
     * Whether the song on top of the back stack has a backing, false until its screen has said; null where the top is
     * no song, so that a list naming Space for any song names it by the Backing tracks feature alone.
     */
    val onTop: Boolean?
        get() = (backStack.lastOrNull() as? CampfireDestination.SongDetails)?.let { hasBackingById[it.id] == true }

    /**
     * The song editor's Preview's play and stop while the Preview is shown with the Backing tracks on, which Space presses
     * there as it does song details' backing.
     */
    var editorPreview: (() -> Unit)? = null

    /** Reported by the song details screen [destination] whenever the page it reads gains or loses a backing. */
    fun report(destination: CampfireDestination.SongDetails, hasBacking: Boolean) {
        val ids = backStack.mapNotNullTo(mutableSetOf()) { (it as? CampfireDestination.SongDetails)?.id }
        hasBackingById.keys.retainAll(ids)
        if (destination.id in ids) hasBackingById[destination.id] = hasBacking
    }
}
