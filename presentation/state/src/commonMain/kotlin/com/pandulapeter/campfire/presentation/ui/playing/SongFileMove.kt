/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink

/**
 * What one Save to song changed, for its Undo ([PlayingOverrides.saveIntoSong]).
 *
 * @param file What the song file written is called whenever the answer is asked ([SongFileTexts.following]).
 * @param before The song file's text the save replaced, written back only over [after].
 * @param selectors The instrument the file was read for, which the text written back is read for too.
 * @param semitones The transposition saved, taken off every place of [moved].
 * @param tempo The tempo override the save took back at [place], or null where it wrote no tempo.
 * @param capo The capo override the save took back at [place], or null where it wrote no capo.
 */
internal class SongFileMove(
    val place: SongPlace,
    val file: () -> String?,
    val before: String,
    val after: String,
    val selectors: List<String>,
    val semitones: Int,
    val moved: MovedTranspositions,
    val tempo: Int?,
    val capo: Int?,
) {

    /** This for the song file by the name [fileName] it has now. */
    fun under(fileName: String) = SongFileMove(
        place = place.copy(songFileName = fileName),
        file = file,
        before = before,
        after = after,
        selectors = selectors,
        semitones = semitones,
        moved = moved.copy(places = moved.places.mapTo(mutableSetOf()) { it.copy(songFileName = fileName) }),
        tempo = tempo,
        capo = capo,
    )
}

/**
 * The [places] whose stored transposition one Save to song moved, and the [deletions] of setlists where it did, as it left them.
 *
 * @param since When it did, in milliseconds since the epoch: a setlist of [places] deleted later is its newest deletion.
 */
internal data class MovedTranspositions(
    val places: Set<SongPlace> = emptySet(),
    val deletions: List<RecentlyDeleted.Setlist> = emptyList(),
    val since: Long = 0,
) {

    /** The [places] still in the library, and those of the [deletions] restored to it since, which hold in [setlists] what was left in them. */
    fun placesNow(songFileName: String, deletionsNow: List<RecentlyDeleted.Setlist>, setlists: List<Setlist>): Set<SongPlace> {
        val restored = (deletions - keptIn(deletionsNow)).map { it.setlist }
            .filter { gone -> setlists.any { it.fileName == gone.fileName && it.entries == gone.entries } }
        return places.filterTo(mutableSetOf()) { deletionSince(it, deletionsNow) == null } + restored.map { SongPlace(songFileName = songFileName, setlistFileName = it.fileName) }
    }

    /** The ids of the [deletions] not restored since, and of the ones that hold [places] by now. */
    fun deletionsNow(deletionsNow: List<RecentlyDeleted.Setlist>): Set<String> =
        (keptIn(deletionsNow) + places.mapNotNull { deletionSince(it, deletionsNow) }).mapTo(mutableSetOf()) { it.id }

    private fun keptIn(deletionsNow: List<RecentlyDeleted.Setlist>) = deletionsNow.mapTo(mutableSetOf()) { it.id }.let { ids -> deletions.filter { it.id in ids } }

    private fun deletionSince(place: SongPlace, deletionsNow: List<RecentlyDeleted.Setlist>) =
        deletionsNow.filter { it.setlist.fileName == place.setlistFileName && it.deletedAt >= since }.maxByOrNull { it.deletedAt }
}

/**
 * The places that hold a transposition of the song file [fileName]: the [library]'s and every setlist's, archived ones
 * too. Moving the file's chords by n moves every one of them by n; taking n off each keeps them all playing as they
 * did, and a place holding none follows the file.
 */
internal fun placesTransposing(fileName: String, library: Map<String, Int>, setlists: List<Setlist>): Set<SongPlace> = buildSet {
    if (wrapTransposition(library[fileName] ?: 0) != 0) add(SongPlace(songFileName = fileName, setlistFileName = null))
    setlists.forEach { setlist ->
        if (setlist.entries.any { LibraryFiles.isSameLibraryName(it.songFileName, fileName) && wrapTransposition(it.transposition) != 0 }) add(SongPlace(songFileName = fileName, setlistFileName = setlist.fileName))
    }
}

/** Says that the song file was not written: it failed ([result], a full disk having a message of its own), or the file had changed. */
internal fun MessageSink.saySongFileNotWritten(result: Result<Boolean>) {
    val failure = result.exceptionOrNull()
    println("Save to song: the file could not be written: ${failure?.message ?: "it has changed"}")
    if (failure == null) sendMessage(Message.SongFileNotWritten) else sendFailure(failure, Message.SongFileNotWritten)
}
