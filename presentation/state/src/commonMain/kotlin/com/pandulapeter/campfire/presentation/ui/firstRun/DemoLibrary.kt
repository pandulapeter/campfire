/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.firstRun

import com.pandulapeter.campfire.data.model.importing.ImportBookkeeping
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * The handful of songs and the one setlist the app is shipped with, so that a library that has never been filled has
 * something in it to read, transpose and play from.
 *
 * They are bundled as the plain ChordPro and setlist files they are, and they reach the library through the very
 * import the file picker and a dropped archive go through — nothing here writes anything itself. That is what makes
 * them ordinary: they collide, they are numbered, they are skipped when the same file is already there, and the user
 * can edit or delete any of them without the app ever putting one back on its own.
 *
 * Every song is public domain, and every file is named exactly as the library would name the song inside it
 * (`LibraryFiles.songBaseName` plus `.cho`), so that the one list below serves both reading
 * the resources and asking whether they are already in the library.
 */
object DemoLibrary {

    /**
     * What the demo consists of, as library file names. The setlist is last for the reason an import writes the
     * setlists last: it points at the songs above it by name.
     */
    private val songFileNames = listOf(
        "traditional_american-home_on_the_range_my_western_home.cho",
        "traditional_american-house_of_the_rising_sun.cho",
    )

    private const val SETLIST_FILE_NAME = "getting_started.setlist.json"

    /** Every file of the demo, in the order they are imported in. */
    val fileNames = songFileNames + SETLIST_FILE_NAME

    /** Whether [fileName] is one of the demo's songs, under the name it is planted with, edited since or not. */
    fun isDemoSong(fileName: String) = fileName in songFileNames

    /** Whether the library already holds all of it, which is what takes the offer to load it out of the settings. */
    fun isPresentIn(songs: List<Song>, setlists: List<Setlist>) = missingFileNames(songs = songs, setlists = setlists).isEmpty()

    /**
     * The files of the demo the library holds nothing under the name of, in the order they are imported in. One that is
     * there counts whatever it holds by now: a song deleted has left the setlist too, and importing the setlist over that
     * would ask about a change the user never made.
     */
    fun missingFileNames(songs: List<Song>, setlists: List<Setlist>): List<String> {
        val storedFileNames = songs.mapTo(mutableSetOf()) { it.fileName }.apply { setlists.mapTo(this) { it.fileName } }
        return fileNames.filterNot { it in storedFileNames }
    }

    /**
     * What an import of the demo records of what it wrote: the songs and the setlist under the demo's own names, while a
     * numbered copy of either is not the demo's, and is not remembered as one.
     */
    val bookkeeping get() = ImportBookkeeping(demoSongFileNames = songFileNames.toSet(), demoSetlistFileNames = setOf(SETLIST_FILE_NAME))

    /**
     * The bundled files called [fileNames], read as the import wants them. It throws the way reading any resource does, and the caller
     * reports that as a failed import: a demo that cannot be read is nothing worse than one that was not loaded.
     */
    @OptIn(ExperimentalResourceApi::class)
    suspend fun read(fileNames: List<String> = this.fileNames): List<ImportedFile> = fileNames.map { fileName ->
        ImportedFile(
            name = fileName,
            bytes = Res.readBytes("$DIRECTORY/$fileName"),
        )
    }

    private const val DIRECTORY = "files/demo"
}
