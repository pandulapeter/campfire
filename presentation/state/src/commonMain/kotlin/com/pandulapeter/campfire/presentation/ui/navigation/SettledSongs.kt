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
 * than where the player was. A song opened twice is opened twice, while a screen uncovered by the editor or Settings settles
 * again on the song it was left on, which is not. Nor is a song the library put there, by a sync or a deletion taking the one
 * before it from under the player, nor one the app went back to by itself: the player is there without having turned to it.
 *
 * @param stack The back stack now.
 */
class SettledSongs(private val stack: () -> List<CampfireDestination>) {

    /** Called with the file name of each song opened, never with one of an import preview, which names no file. */
    var onSongOpened: (songFileName: String) -> Unit = {}

    private val songs = mutableStateMapOf<String, String>()

    /** The songs each screen's pager had as it last settled. */
    private val shownSongs = mutableMapOf<String, List<String>>()

    /** Where the player is, whether they turned to it or were put there. */
    private var current: Place? = null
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
        when {
            shownBefore == null || shownBefore == shown -> tellIfOpened()
            // Where the song the player is on is still there, the pager is only on another until it has found it again.
            current?.id == id && current?.songFileName !in shown -> current = Place(id, songFileName)
        }
    }

    /** Forgets every screen but [ids], those of a back stack that has just changed, which may have uncovered a song. */
    fun onBackStackChanged(ids: Set<String>) {
        songs.keys.retainAll(ids)
        shownSongs.keys.retainAll(ids)
        if (isClosingByItself) songOnTop()?.let { current = it } else tellIfOpened()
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
        current = current?.let { if (it.songFileName == from) it.copy(songFileName = to) else it }
    }

    /**
     * Takes the song the app is on, whatever covers it, for one the player has not turned to now: a back stack restored, and the
     * song a start goes back to by itself. Its pager may settle on another page than the one it is opened on, so the first song
     * it settles on is taken, whichever it is.
     */
    fun takeAsOpened() {
        stack().asReversed().firstNotNullOfOrNull { it.asSongOfLibrary() }?.let { current = Place(it.id, songs[it.id]) }
    }

    private fun CampfireDestination.asSongOfLibrary() = (this as? CampfireDestination.SongDetails)?.takeIf { it.importPreview == null }

    /** Null where no song is on top, or its screen has not settled yet. */
    private fun songOnTop() = stack().lastOrNull()?.asSongOfLibrary()?.let { screen -> songs[screen.id]?.let { Place(screen.id, it) } }

    private fun tellIfOpened() {
        val now = songOnTop() ?: return
        val before = current
        current = now
        if (now != before && before != Place(now.id, songFileName = null)) onSongOpened(songs.getValue(now.id))
    }

    /** @param songFileName Null for a screen that has not settled yet. */
    private data class Place(val id: String, val songFileName: String?)
}
