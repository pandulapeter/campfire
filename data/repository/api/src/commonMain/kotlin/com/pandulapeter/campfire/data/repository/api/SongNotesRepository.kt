/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNotes
import kotlinx.coroutines.flow.Flow

/**
 * What the reader put on their songs, and on those of the links they follow, for themselves alone: strokes, notes, and pictures
 * kept beside each song (`SongNotes`) and never in its text, which everything that leaves the app is made from. Cached as
 * [StyleRepository] caches the styles.
 *
 * Every change is made on the document as its file holds it at that moment. One that is there and cannot be read, damaged or
 * written by a later version, is never written over: the change throws and is not made.
 */
interface SongNotesRepository {

    /**
     * One of every song that ever had notes, the emptied ones included; find a song's by `SongNotes.fileNameFor`. Besides them
     * the numbered copies sync kept of documents changed on two devices: every read folds them into their documents, so that what
     * one still holds is in its document as well, or that document is not there or could not be read or written, or a
     * [withUpkeepHeld] has not ended.
     */
    val notes: Flow<DataState<List<SongNotes>>>

    /** Every document that can be read, or null if the folder could not be. */
    suspend fun loadNotesIfNeeded(): List<SongNotes>?

    /** Reads the whole notes directory again, when the songs directory is, see `SongRepository.rescan`. */
    suspend fun rescan()

    /** Reads these documents again after something outside the repository changed them, see [StyleRepository.refresh]. */
    suspend fun refresh(fileNames: Set<String>)

    /**
     * Runs [block], a whole sync run, with no copy folded and no picture deleted for being named by no document, and does both after
     * it where there is anything to do: a run brings a copy before its document, and pictures before the documents showing them, and
     * what was folded after it listed the files would go up in part. The block must end with the documents it wrote read
     * ([refresh]). Changes the reader makes meanwhile are made.
     */
    suspend fun <T> withUpkeepHeld(block: suspend () -> T): T

    /**
     * Puts [added] on [song], whose whole text is [text] now, and takes the items [removedIds] off it, in one write: an edit is
     * both at once. An id the document does not hold is passed over, and a change of nothing writes nothing.
     */
    suspend fun changeNotes(song: NotedSong, text: String, added: List<NewSongNote>, removedIds: Set<String>): SongNotes

    /**
     * [changeNotes] with one picture added from its [bytes], above [line] of [text] or on the song as a whole where that is null.
     * Judged as every picture of a song is; a refused one changes nothing.
     */
    suspend fun addPicture(song: NotedSong, text: String, line: Int?, bytes: ByteArray, width: String?): ImageIntake

    /** The private picture called [name], or null where it is not there or cannot be read. */
    suspend fun loadPicture(name: String): ByteArray?
}
