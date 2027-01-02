/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.notes

import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.withoutConflictCopyNumbers
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * What its reader put on one song for themselves, one `library/notes/<name>.notes.json`. Two devices change their copies
 * without hearing of each other, and [mergedInto] makes one of any two with neither a clock nor a common ancestor: an item never
 * changes, and what was taken out is remembered by its id. So a document is emptied, never deleted.
 *
 * Built by the functions here alone, which keep it in the one form two devices write alike: the items and ids in the order of
 * their ids, and only the texts an item was put on.
 */
data class SongNotes(
    /** The document's own file name, see [fileNameFor]. */
    val fileName: String,
    /** Null where there are no [items]. */
    val song: NotedSong?,
    /** The whole texts of the song the [items] were put on, by [SongNote.base]. Kept as they were, whatever the song is changed to. */
    val bases: Map<String, String>,
    val items: List<SongNote>,
    /** The ids of the items taken out, at most [MAX_REMOVED]. */
    val removed: List<String>,
    /** What a later version's document holds besides, as the text of a JSON object, or nothing; see `Setlist.unknownFields`. */
    val unknownFields: String = "",
) {

    /** The private pictures shown here, by their names in `library/note-pictures`. */
    val pictureFileNames get() = items.mapNotNull { (it.content as? SongNote.Content.Picture)?.fileName }

    /** The name of the document this is a copy of, where sync numbered it, or its own. */
    val documentFileName get() = withoutConflictCopyNumbers(fileName)

    /** Whether this is a version of a document that sync kept beside it, and holds what [foldedInto] would put there. */
    val isCopyToFold get() = fileName != documentFileName && (items.isNotEmpty() || removed.isNotEmpty())

    /**
     * Whether a later version's item or member says [name] anywhere, which may be how it names a picture or a text of [bases]: what
     * this version cannot tell is unneeded is kept.
     */
    fun mayBeNamedUnknown(name: String) = name in unknownFields || items.any { name in it.unknownFields }

    /**
     * These notes with [added] put on [text], the whole of [song] as it is now, and without the items whose ids are in
     * [removedIds]. An edit is both at once.
     */
    fun changed(song: NotedSong, text: String, added: List<NewSongNote>, removedIds: Set<String>): SongNotes {
        val base = baseKeyOf(text)
        return copy(
            song = song,
            bases = bases + (base to text),
            items = items + added.map { new ->
                SongNote(id = newId(), base = base.takeIf { new.line != null }, line = new.line, content = new.content)
            },
            removed = removed + items.map { it.id }.filter { it in removedIds },
        ).tidied()
    }

    /**
     * Every item of this version and of the one in the sync [folder] but those either has taken out. All else is the
     * folder's, so that every device merging into it writes the same bytes.
     */
    fun mergedInto(folder: SongNotes) = folder.copy(
        song = folder.song ?: song,
        bases = bases + folder.bases,
        items = folder.items + items,
        removed = folder.removed + removed,
    ).tidied()

    /** [mergedInto] the [document] this is a copy of, or what that document is to be where there is none. */
    fun foldedInto(document: SongNotes?) = mergedInto(document ?: copy(fileName = documentFileName))

    /**
     * What is left of a copy once it was [foldedInto] its document. Its items are not among the [removed], since they were moved and
     * not taken out, and what a later version put into it besides them stays, as no merge takes that along.
     */
    fun emptied() = copy(items = emptyList(), removed = emptyList()).tidied()

    /** The one form the document is written in, whatever order and leftovers it was put together with or read from a file with. */
    fun tidied(): SongNotes {
        val gone = removed.toHashSet()
        val kept = items.filter { it.id !in gone }.distinctBy { it.id }.sortedBy { it.id }
        val named = kept.mapNotNullTo(hashSetOf()) { it.base }
        return copy(
            song = song.takeIf { kept.isNotEmpty() },
            bases = bases.keys.filter { it in named || mayBeNamedUnknown(it) }.sorted().associateWith(bases::getValue),
            items = kept,
            removed = gone.sorted().take(MAX_REMOVED),
        )
    }

    companion object {

        /**
         * Far past what is ever taken off one song. Over it some are forgotten, which ones being arbitrary (the newest too), and the
         * worst that comes of it is an erased stroke back from a copy that still held it when the two were merged.
         */
        const val MAX_REMOVED = 10_000

        private const val BASE_KEY_DIGITS = 16

        fun emptyFor(songFileName: String) =
            SongNotes(fileName = fileNameFor(songFileName), song = null, bases = emptyMap(), items = emptyList(), removed = emptyList())

        /**
         * The name of the document of the song called [songFileName] in the library, or of a followed link (`FollowedName`): a
         * hash, since a followed song's name is no file name, and one for every spelling of a library name that is one file.
         */
        fun fileNameFor(songFileName: String) =
            Sha256.hashToHex(LibraryFiles.identityKey(songFileName).encodeToByteArray()) + LibraryFiles.NOTES_EXTENSION

        private fun baseKeyOf(text: String) = Sha256.hashToHex(text.encodeToByteArray()).take(BASE_KEY_DIGITS)

        @OptIn(ExperimentalUuidApi::class)
        private fun newId() = Uuid.random().toHexString()
    }
}
