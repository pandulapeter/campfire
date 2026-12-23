/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.chordpro.edit.ChordProExtras
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.library.ArchiveEntry
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.repository.api.ArchiveRepository
import com.pandulapeter.campfire.data.repository.api.ExportFileRepository
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.domain.api.export.ExportSetlistUseCase
import com.pandulapeter.campfire.domain.implementation.export.exportFileName
import org.koin.core.annotation.Factory

@Factory
internal class ExportSetlistUseCaseImpl(
    private val setlistRepository: SetlistRepository,
    private val songRepository: SongRepository,
    private val songContentRepository: SongContentRepository,
    private val archiveRepository: ArchiveRepository,
    private val exportFileRepository: ExportFileRepository,
    private val imageRepository: ImageRepository,
    private val followedRepository: FollowedRepository,
) : ExportSetlistUseCase {

    /**
     * The setlist document goes in exactly as it is stored, so that the transpositions in it survive the trip, and
     * the songs it names go in next to it. A song whose file is missing is left out rather than failing the export:
     * the setlist still names it, and importing it somewhere the song does exist will find it again.
     */
    override suspend operator fun invoke(setlistFileName: String, leftOut: Set<ChordProExtra>): ExportedFile? {
        FollowedName.parse(setlistFileName)?.let { return if (leftOut.isEmpty()) exportFollowed(it.key) else exportFollowed(it, leftOut) }
        val setlist = setlistRepository.loadSetlistsIfNeeded().orEmpty().firstOrNull { it.fileName == setlistFileName } ?: return null
        val document = setlistRepository.loadSetlistDocument(setlistFileName) ?: return null
        // The entries keep their library names, accents and all: the setlist document points at its songs by file
        // name, and an import follows those names to wherever the songs land.
        // A song the setlist names twice goes in once, as an archive cannot hold two entries of one name.
        val written = mutableSetOf(setlistFileName)
        // A setlist may spell a song as another case or Unicode form of its file's name, which only some file systems
        // find: the song is read by the library's spelling on every platform, as a shared copy reads it, and goes in
        // under the setlist's, which is what an import follows.
        val libraryNames = songRepository.loadSongsIfNeeded().orEmpty().associate { LibraryFiles.identityKey(it.fileName) to it.fileName }
        val libraryNameOf = { name: String -> libraryNames[LibraryFiles.identityKey(name)] ?: name }
        val images = ExportedImages.of(imageRepository)
        val songs = setlist.entries.map { entry ->
            suspend {
                songContentRepository.loadSongContent(libraryNameOf(entry.songFileName), useCache = false)
                    ?.takeIf { written.add(entry.songFileName) }
                    ?.let { ArchiveEntry(name = entry.songFileName, bytes = ChordProExtras.without(it.text, leftOut).also(images::named).encodeToByteArray()) }
            }
        }
        return exportedArchive(
            archiveRepository = archiveRepository,
            exportFileRepository = exportFileRepository,
            // Named after its title, the one thing about a setlist the user named: the file name only follows it, and
            // is numbered where two setlists share one.
            name = exportFileName(base = setlist.title, extension = LibraryFiles.ARCHIVE_EXTENSION),
            entries = listOf<suspend () -> ArchiveEntry?>({ ArchiveEntry(name = setlistFileName, bytes = document.encodeToByteArray()) }) + songs,
            images = images,
        )
    }

    /** The copy of a followed link is such an archive already, so it goes out as it arrived. */
    private suspend fun exportFollowed(key: String): ExportedFile? {
        val setlist = followedRepository.loadIfNeeded().firstOrNull { it.link.key == key }?.bundle?.setlist ?: return null
        val name = exportFileName(base = setlist.title, extension = LibraryFiles.ARCHIVE_EXTENSION)
        val writer = exportFileRepository.createUnique(name)
        val content = try {
            if (followedRepository.writeCopy(key, writer)) writer.finish() else null
        } catch (throwable: Throwable) {
            writer.abandon()
            throw throwable
        }
        if (content == null) {
            writer.abandon()
            return null
        }
        return ExportedFile(name = name, mimeType = ExportedFile.ZIP_MIME_TYPE, content = content)
    }

    /** The copy of a followed link packed anew, laid out as it arrived, with the texts of its songs without [leftOut]. */
    private suspend fun exportFollowed(name: FollowedName, leftOut: Set<ChordProExtra>): ExportedFile? {
        val bundle = followedRepository.loadIfNeeded().firstOrNull { it.link.key == name.key }?.bundle ?: return null
        val setlist = bundle.setlist ?: return null
        val document = followedRepository.loadSetlistDocument(name) ?: return null
        val images = ExportedImages.of(imageRepository, followedRepository)
        val songs = bundle.songs.mapNotNull { FollowedName.parse(it.fileName) }.map { song ->
            suspend {
                followedRepository.loadSongText(song)
                    ?.let { ArchiveEntry(name = song.fileName, bytes = ChordProExtras.without(it, leftOut).also(images::named).encodeToByteArray()) }
            }
        }
        return exportedArchive(
            archiveRepository = archiveRepository,
            exportFileRepository = exportFileRepository,
            name = exportFileName(base = setlist.title, extension = LibraryFiles.ARCHIVE_EXTENSION),
            entries = listOf<suspend () -> ArchiveEntry?>({ ArchiveEntry(name = name.fileName, bytes = document.encodeToByteArray()) }) + songs,
            images = images,
        )
    }
}
