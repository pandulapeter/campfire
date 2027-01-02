/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.keepingSongs
import com.pandulapeter.campfire.data.model.setlist.withSongsAtEnd

/**
 * The setlist with [songFileName] ticked in or out, as one tick of the song picker asks: a song ticked in goes to the
 * end with the library's overrides ([newSetlistEntry]), unless the setlist already names it; ticked out, its entry goes, with its slot and its overrides. Everything
 * else is the setlist as it is now, whatever another device or a rescan did to it while the picker was open.
 *
 * Every edit in this file finds an entry by identity ([LibraryFiles.identityKey]): the screens name a song as the library
 * spells it (`setlistsSpeltAsLibrary`), and the setlist changed is its file's, which may spell it in another case or
 * Unicode form, kept as it is.
 */
internal fun Setlist.withSongTicked(songFileName: String, isTicked: Boolean, preferences: UserPreferences?): Setlist = when {
    isTicked && entries.none { LibraryFiles.isSameLibraryName(it.songFileName, songFileName) } -> withSongsAtEnd(listOf(newSetlistEntry(songFileName, preferences)))
    isTicked -> this
    else -> keepingSongs { !LibraryFiles.isSameLibraryName(it.songFileName, songFileName) }
}

/**
 * The setlist with every one of [songFileNames] it does not name yet added to its end, in the order given and with the
 * library's overrides ([newSetlistEntry]), as one write of the selection's Choose setlists sheet. The songs it names already keep their places and their overrides.
 */
internal fun Setlist.withSongsAdded(songFileNames: List<String>, preferences: UserPreferences?): Setlist {
    val named = entries.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.songFileName) }
    val added = songFileNames.distinct().filterNot { LibraryFiles.identityKey(it) in named }
    return if (added.isEmpty()) this else withSongsAtEnd(added.map { newSetlistEntry(it, preferences) })
}

/** The setlist without the entries of [songFileNames], which is how the selection's sheet takes back what it added. */
internal fun Setlist.withSongsTakenOut(songFileNames: Collection<String>): Setlist {
    val takenOut = songFileNames.mapTo(hashSetOf(), LibraryFiles::identityKey)
    return keepingSongs { LibraryFiles.identityKey(it.songFileName) !in takenOut }
}
