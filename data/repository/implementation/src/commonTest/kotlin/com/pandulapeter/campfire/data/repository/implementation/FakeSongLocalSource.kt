/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.library.conflictCopyName
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.source.local.api.SongLocalSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.yield

/**
 * A songs directory held in a map, whose reads and writes can be held back until the test lets them through. A song
 * is titled with what its file holds, so that a list entry shows whether it was read before or after a write.
 */
internal class FakeSongLocalSource(files: Map<String, String> = emptyMap()) : SongLocalSource {

    val files = files.toMutableMap()

    /** Every file whose text [loadSongContent] read, in order. */
    val reads = mutableListOf<String>()

    /** Awaited by [loadSongContent] once it has taken the file's text, before it hands it back. */
    var readGate: CompletableDeferred<Unit>? = null

    /** Awaited by a read of the file it is filed under, as a slow storage would keep a refresh reading. */
    val loadGates = mutableMapOf<String, CompletableDeferred<Unit>>()

    /** Awaited once a save or a deletion has reached the map: the file changed, the caller has not heard yet. */
    var afterWriteGate: CompletableDeferred<Unit>? = null

    /** A file whose deletion fails, as one held open by another program would on Windows. */
    var undeletableFileName: String? = null

    /** A file whose text cannot be read, though it can be deleted. */
    var unreadableFileName: String? = null

    /** Files that cannot be written, as on a full disk. */
    val unwritableFileNames = mutableSetOf<String>()

    /** The name a file asked for by another spelling is listed under, as a storage that composes names lists it. */
    var listedNameOf: (String) -> String = { it }

    /** Every save and copy asked for, in order, whether or not it went through. */
    val events = mutableListOf<String>()

    /** The name [copySongToItsName] copies each file to; a file not in it is one whose header already gives its name. */
    val renames = mutableMapOf<String, String>()

    override suspend fun loadSongs(known: List<Song>, onProgress: (List<Song>) -> Unit) = files.keys.map(::song)

    override suspend fun loadSongFileSizes() = files.mapValues { (_, text) -> text.length.toLong() }

    override suspend fun loadSong(fileName: String): Song? {
        loadGates[fileName]?.await()
        val listedName = listedNameOf(fileName)
        return if (listedName in files) song(listedName) else null
    }

    override suspend fun loadSongContent(fileName: String): SongContent? {
        reads += fileName
        if (fileName == unreadableFileName) throw IllegalStateException("The file cannot be read.")
        val text = files[fileName]
        readGate?.await()
        return text?.let { SongContent(fileName = fileName, text = it) }
    }

    override suspend fun loadSongContents(fileNames: List<String>) = fileNames.mapNotNull { loadSongContent(it) }

    override suspend fun saveSongContent(content: SongContent) {
        events += "write ${content.fileName}"
        if (content.fileName in unwritableFileNames) throw IllegalStateException("The disk is full.")
        files[content.fileName] = content.text
        afterWriteGate?.await()
    }

    override suspend fun createSong(title: String, artist: String, text: String): Song {
        val fileName = generateSequence(1) { it + 1 }.map { if (it == 1) "$title.cho" else "${title}_$it.cho" }.first { it !in files }
        // The storage finds the name free on one trip and writes under it on another, and this is the gap between them.
        yield()
        files[fileName] = text
        return song(fileName)
    }

    override fun importFileName(fallbackTitle: String, text: String) = throw UnsupportedOperationException()

    override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?) = throw UnsupportedOperationException()

    override suspend fun copySongToItsName(song: Song): SongCopy? {
        val newName = renames[song.fileName] ?: return null
        val text = files[song.fileName] ?: return null
        files[newName] = text
        return SongCopy(song = song(newName), text = text)
    }

    override suspend fun copySongAsOtherVersion(fileName: String): String? {
        val text = files[fileName] ?: return null
        val copyName = generateSequence(2) { it + 1 }.map { conflictCopyName(fileName, it) }.first { it !in files }
        events += "write $copyName"
        if (copyName in unwritableFileNames) throw IllegalStateException("The disk is full.")
        files[copyName] = text
        return copyName
    }

    /** Every song said to have been put here by the user, in order. */
    val created = mutableListOf<String>()

    override suspend fun noteCreated(fileNames: Collection<String>) {
        created += fileNames
    }

    override suspend fun deleteSong(fileName: String) {
        if (fileName == undeletableFileName) throw IllegalStateException("The file is in use.")
        files.remove(fileName)
        afterWriteGate?.await()
    }

    override suspend fun exists(fileName: String) = fileName in files

    fun song(fileName: String) = Song(
        fileName = fileName,
        title = files[fileName] ?: fileName,
        artist = "",
        key = null,
        transpose = 0,
        tags = emptyList(),
        languages = emptyList(),
        coverArtUrl = null,
        hasChords = false,
        canUpdateFileName = false,
        lastModified = 0L,
        size = 0L,
    )
}
