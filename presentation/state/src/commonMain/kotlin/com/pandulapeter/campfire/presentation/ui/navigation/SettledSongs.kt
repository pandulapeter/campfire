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
 * It also tells [onSongOpened] of a song the player has turned to: the screen on top rests on another pair of screen and song
 * than the last one told of. A song opened twice is opened twice, while a screen uncovered by the editor or Settings settles
 * again on the song it was left on, which is not. Nor is a song the library put there, by a sync or a deletion taking the one
 * before it from under the player, nor one the app went back to by itself ([taken]).
 *
 * @param stack The back stack now.
 */
class SettledSongs(private val stack: () -> List<CampfireDestination>) {

    /** Called with the file name of each song opened, never with one of an import preview, which names no file. */
    var onSongOpened: (songFileName: String) -> Unit = {}

    private val songs = mutableStateMapOf<String, String>()

    /** The songs each screen's pager had as it last settled. */
    private val shownSongs = mutableMapOf<String, List<String>>()

    /** The last one told of. */
    private var opened: Place? = null

    /** Where the player is without having turned to it, null once they have turned to another. */
    private var taken: Place? = null
    private var isClosingByItself = false

    init {
        takeAsOpened()
    }

    /** The song the details screen [id] rests on, null until it has settled once. */
    operator fun get(id: String) = songs[id]

    /** The details screen [id], whose pager holds [shown], has come to rest on [songFileName], or its songs have changed around it. */
    fun settle(id: String, songFileName: String, shown: List<String>) {
        val shownBefore = shownSongs.put(id, shown)
        songs[id] = songFileName
        if (shownBefore != null && shownBefore != shown && topmostSongScreen?.id == id) take(Place(id, songFileName)) else tellIfOpened()
    }

    /** Forgets every screen but [ids], those of a back stack that has just changed, which may have uncovered a song. */
    fun onBackStackChanged(ids: Set<String>) {
        songs.keys.retainAll(ids)
        shownSongs.keys.retainAll(ids)
        if (isClosingByItself) takeAsOpened() else tellIfOpened()
    }

    /** Runs [close], which closes a screen whose songs are all gone: the player did not turn to the song it uncovers. */
    fun closeByItself(close: () -> Unit) {
        isClosingByItself = true
        try {
            close()
        } finally {
            isClosingByItself = false
        }
    }

    /** The song is the one it was under its new name, so nothing was opened. */
    fun followRename(from: String, to: String) {
        songs.entries.filter { it.value == from }.forEach { songs[it.key] = to }
        shownSongs.entries.forEach { entry -> entry.setValue(entry.value.map { if (it == from) to else it }) }
        opened = opened?.renamed(from, to)
        taken = taken?.renamed(from, to)
    }

    /**
     * Takes the song the app is on, whatever covers it, for one the player has not turned to now: a back stack restored, and the
     * song a start goes back to by itself. Its pager may settle on another page than the one it is opened on, so the first song
     * it settles on is taken, whichever it is.
     */
    fun takeAsOpened() {
        topmostSongScreen?.let { take(Place(it.id, songs[it.id])) }
    }

    private val topmostSongScreen get() = stack().lastOrNull { it is CampfireDestination.SongDetails && it.importPreview == null } as CampfireDestination.SongDetails?

    /** Back on the one told of, as where a song put in or taken out before it moved the pager for a moment, nothing is taken. */
    private fun take(place: Place) {
        taken = place.takeIf { it != opened }
    }

    private fun tellIfOpened() {
        val screen = topmostSongScreen?.takeIf { it == stack().last() } ?: return
        val now = Place(screen.id, songs[screen.id] ?: return)
        when {
            now == opened -> taken = null
            now == taken -> Unit
            taken == Place(screen.id, songFileName = null) -> take(now)
            else -> {
                taken = null
                opened = now
                onSongOpened(songs.getValue(screen.id))
            }
        }
    }

    /** @param songFileName Null for a screen that has not settled yet. */
    private data class Place(val id: String, val songFileName: String?) {
        fun renamed(from: String, to: String) = if (songFileName == from) copy(songFileName = to) else this
    }
}
