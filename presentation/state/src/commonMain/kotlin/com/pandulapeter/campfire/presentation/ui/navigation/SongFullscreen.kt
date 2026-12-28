/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The fullscreen mode of a song details screen on [backStack], where the song is all there is besides a slim strip and
 * the step controls. It belongs to the one screen it was entered on, whose id no other screen ever has, so it stays on
 * under whatever is opened over that screen, and is gone with the screen without anything having to end it. This is the
 * only truth about the mode: the system's own full screen follows it, and never the other way round.
 */
class SongFullscreen(private val backStack: List<CampfireDestination>) {

    private var songDetailsId by mutableStateOf<String?>(null)

    /** Whether the song on top cannot be made fullscreen just now, as while it is drawn on, whose tools the mode would take. */
    var isRefused by mutableStateOf(false)

    /** Whether the mode is on for the song details screen on top, with nothing but a dialog or a sheet over it. */
    val isOnTop get() = backStack.lastOrNull().let { it is CampfireDestination.SongDetails && isOn(it) }

    fun isOn(destination: CampfireDestination.SongDetails) = destination.id == songDetailsId

    /** Turns the mode on for the song details screen on top, or off, and answers whether it could: never on over an import's preview. */
    fun toggle(): Boolean {
        if (leave()) return true
        val song = backStack.lastOrNull() as? CampfireDestination.SongDetails
        if (song == null || song.importPreview != null || isRefused) return false
        println("Song fullscreen: on")
        songDetailsId = song.id
        return true
    }

    /** Turns the mode off where it is on for the screen on top, and answers whether it was. */
    fun leave(): Boolean {
        if (!isOnTop) return false
        println("Song fullscreen: off")
        songDetailsId = null
        return true
    }
}
