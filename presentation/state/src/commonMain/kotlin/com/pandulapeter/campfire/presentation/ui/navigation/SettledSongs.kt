/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import androidx.compose.runtime.mutableStateMapOf

/**
 * The song each song details screen on the back stack has settled on, by [CampfireDestination.SongDetails.id]: the pager is
 * the screen's own, and its page is the one thing about where the user is that the destination does not say.
 *
 * It also tells [onSongOpened] of a song the player has turned to, which is neither every settling (a screen uncovered by the
 * editor or a sheet settles again on the song it was left on) nor only a new one (a song opened twice is opened twice): the
 * screen on top rests on another pair of screen and song than the last one told of.
 *
 * @param top The screen on top of the back stack now.
 */
class SettledSongs(private val top: () -> CampfireDestination?) {

    /** Called with the file name of each song opened, never with one of an import preview, which names no file. */
    var onSongOpened: (songFileName: String) -> Unit = {}

    private val songs = mutableStateMapOf<String, String>()
    private var opened: Opened? = null

    init {
        takeAsOpened()
    }

    /** The song the details screen [id] rests on, null until it has settled once. */
    operator fun get(id: String) = songs[id]

    /** The details screen [id] has come to rest on [songFileName]. */
    fun settle(id: String, songFileName: String) {
        songs[id] = songFileName
        tellIfOpened()
    }

    /** Forgets every screen but [ids], those of a back stack that has just changed, which may have uncovered a song. */
    fun onBackStackChanged(ids: Set<String>) {
        songs.keys.retainAll(ids)
        tellIfOpened()
    }

    /** The song is the one it was under its new name, so nothing was opened. */
    fun followRename(from: String, to: String) {
        songs.entries.filter { it.value == from }.forEach { songs[it.key] = to }
        opened = opened?.let { if (it.songFileName == from) it.copy(songFileName = to) else it }
    }

    /**
     * Takes the song screen on top for the one the app was left on, whose song the player has not turned to now: a back stack
     * restored, and the song a start goes back to by itself. Its pager may settle on another page than the one it is opened
     * on, so the first song it settles on is taken, whichever it is.
     */
    fun takeAsOpened() {
        val screen = top() as? CampfireDestination.SongDetails ?: return
        opened = Opened(id = screen.id, songFileName = songs[screen.id])
    }

    private fun tellIfOpened() {
        val screen = (top() as? CampfireDestination.SongDetails)?.takeIf { it.importPreview == null } ?: return
        val now = Opened(id = screen.id, songFileName = songs[screen.id] ?: return)
        val last = opened
        if (now == last) return
        opened = now
        if (last != Opened(id = screen.id, songFileName = null)) onSongOpened(songs.getValue(screen.id))
    }

    /** @param songFileName Null for a screen whose song is taken as opened once it has settled. */
    private data class Opened(val id: String, val songFileName: String?)
}
