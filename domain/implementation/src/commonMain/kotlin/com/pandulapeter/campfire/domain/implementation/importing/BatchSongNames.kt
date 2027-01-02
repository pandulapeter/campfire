/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.setlist.withDistinctSongs

/**
 * The names the song files of an import arrived under, each with the picked file it came in. An archive may spell a song
 * one way in its setlist and another on its file (iOS stored the two in different Unicode forms, and a setlist written
 * by hand may differ in case), while the plan follows a setlist's songs by the names of their files.
 */
internal class BatchSongNames(files: List<Pair<Int?, String>>) {

    private val byOrigin = files.groupBy({ it.first }, { it.second }).mapValues { (_, names) -> Spellings(names) }
    private val all = Spellings(files.map { it.second })

    /** [setlist], from the picked file [origin], naming the songs of the batch as their files are named, its own archive's first. */
    fun respelled(setlist: Setlist, origin: Int?) = setlist.copy(
        entries = setlist.entries.map { entry ->
            val name = byOrigin[origin]?.find(entry.songFileName) ?: all.find(entry.songFileName)
            if (name == null) entry else entry.copy(songFileName = name)
        },
    ).withDistinctSongs()

    private class Spellings(names: List<String>) {
        private val names = names.toHashSet()
        private val byIdentity by lazy { names.asReversed().associateBy(LibraryFiles::identityKey) }

        fun find(name: String) = if (name in names) name else byIdentity[LibraryFiles.identityKey(name)]
    }
}
