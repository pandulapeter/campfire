/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.edit.ChordProAttachments
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.ImportedImage
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.songFilePathKey
import com.pandulapeter.campfire.data.model.importing.songFileReferenceKey
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeImportedSongText
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository

/**
 * The pictures and attachments that arrived as files of their own, outside any archive, matched with the songs that name
 * them: what an unzipped export is. The songs of the batch come first, then the songs of the library whose file is
 * missing from it, which a file imported after its song finds that way.
 *
 * A song of the batch finds a file by its name, or, for one named by its content as Campfire's exports name theirs, by the
 * content, whatever a download or a file manager has renamed it to. Where the platform says which folder each file lay in,
 * a song first finds the file where the desktop looks beside it (its path, then its bare name, each also in an `images`
 * folder); a file another song finds that way is never its by name alone, and two files answering to one name are no
 * answer. A library song finds one by its content alone: a name such as `cover.png` may be anybody's.
 */
internal class LooseSongFiles private constructor(
    /** The songs of the batch that found any of their files, with those, by their place in the batch. */
    val songs: Map<Int, ImportedFile>,
    /** The places in the batch of the files that belong to a song. */
    val taken: Set<Int>,
    /** The library's songs that get back files they were missing. */
    val restoring: List<ImportPlan.SongEntry>,
) {

    companion object {

        suspend fun of(
            files: List<ImportedFile>,
            songRepository: SongRepository,
            songContentRepository: SongContentRepository,
            imageRepository: ImageRepository,
        ): LooseSongFiles {
            val candidates = files.withIndex().filter { (_, file) -> file.mayBelongToSong }
            if (candidates.isEmpty()) return LooseSongFiles(songs = emptyMap(), taken = emptySet(), restoring = emptyList())
            val batch = LooseFileNames(candidates, imageRepository)
            val held = imageRepository.loadLibraryImageNames().toHashSet()
            val taken = mutableSetOf<Int>()
            val songs = mutableMapOf<Int, ImportedFile>()
            val songSources = files.withIndex().mapNotNull { (index, file) ->
                if (!LibraryFiles.isSongFileName(file.name) || file.bytes.isEmpty() || file.isArchive) return@mapNotNull null
                val text = file.bytes.decodeImportedSongText()
                Triple(index, ChordProImages.referencedSources(text), ChordProAttachments.referencedSources(text))
            }
            val claimed = mutableMapOf<Int, MutableSet<Int>>()
            songSources.forEach { (index, imageSources, attachmentSources) ->
                (imageSources + attachmentSources).forEach { source ->
                    batch.atPath(files[index].folder, source)?.let { claimed.getOrPut(it.index, ::mutableSetOf) += index }
                }
            }
            songSources.forEach { (index, imageSources, attachmentSources) ->
                val file = files[index]
                suspend fun found(sources: Set<String>, isAttachment: Boolean) = sources.mapNotNull { source ->
                    batch.find(source, song = index, folder = file.folder, claimed = claimed, isContentSearched = source !in held)?.let { found ->
                        taken += found.index
                        val content = batch.contentOf(found)
                        ImportedImage(
                            source = source,
                            content = content,
                            problem = if (content == null) ImportedImage.Problem.TOO_LARGE else null,
                            isAttachment = isAttachment,
                        )
                    }
                }
                val images = found(imageSources, isAttachment = false) +
                    found(attachmentSources, isAttachment = true)
                if (images.isNotEmpty()) songs[index] = file.copy(images = images)
            }
            val restoring = restoring(candidates.filter { it.index !in taken }, held, batch, songRepository, songContentRepository)
            return LooseSongFiles(songs = songs, taken = taken + restoring.keys, restoring = restoring.values.distinct())
        }

        /** The library songs that get back any of [candidates], by the place of each file. */
        private suspend fun restoring(
            candidates: List<IndexedValue<ImportedFile>>,
            held: Set<String>,
            batch: LooseFileNames,
            songRepository: SongRepository,
            songContentRepository: SongContentRepository,
        ): Map<Int, ImportPlan.SongEntry> {
            if (candidates.isEmpty()) return emptyMap()
            val songsByMissingFile = mutableMapOf<String, Song>()
            songRepository.loadSongsIfNeeded().orEmpty().forEach { song ->
                song.libraryFileNames.forEach { name ->
                    if (name !in held && name !in songsByMissingFile && LibraryFiles.isLibraryFileName(name)) songsByMissingFile[name] = song
                }
            }
            if (songsByMissingFile.isEmpty()) return emptyMap()
            val found = candidates.mapNotNull { candidate ->
                batch.contentNamesOf(candidate).firstOrNull(songsByMissingFile::containsKey)?.let { name -> Triple(candidate, name, songsByMissingFile.getValue(name)) }
            }
            return found.groupBy { (_, _, song) -> song.fileName }.values.flatMap { files ->
                val song = files.first().third
                val text = songContentRepository.loadSongContent(song.fileName, useCache = false)?.text ?: return@flatMap emptyList()
                val entry = ImportPlan.SongEntry(
                    fileName = song.fileName,
                    text = text,
                    status = ImportPlan.Status.IDENTICAL,
                    sourceFileName = null,
                    title = song.title,
                    artist = song.artist,
                    images = files.distinctBy { it.second }.map { (candidate, name) ->
                        ImportPlan.SongImage(
                            source = name,
                            name = name,
                            content = batch.contentOf(candidate),
                            problem = null,
                            isAttachment = name !in song.imageNames,
                        )
                    },
                    isRestoringFiles = true,
                )
                files.map { (candidate) -> candidate.index to entry }
            }.toMap()
        }

        private val ImportedFile.mayBelongToSong
            get() = !LibraryFiles.isHiddenFileName(name) && !LibraryFiles.isSongFileName(name) && (staged != null || bytes.isNotEmpty() || isTooLarge) &&
                (LibraryFiles.isAttachmentFileName(name) || LibraryFiles.isImageFileName(name))
    }
}

/** What the files of a batch that may belong to a song are found by. */
private class LooseFileNames(
    private val candidates: List<IndexedValue<ImportedFile>>,
    private val imageRepository: ImageRepository,
) {

    private val byName = candidates.groupBy { LibraryFiles.identityKey(it.value.name) }
    private val byPath = candidates.groupBy { candidate -> candidate.value.folder?.let { songFilePathKey(it, candidate.value.name) } }
    private val contentNames = mutableMapOf<Int, Set<String>>()
    private val stagedContents = mutableMapOf<Int, IncomingContent?>()

    /**
     * The file [source] means for a song in [folder], looked for where `FilesBesideSong.fileBeside` looks, in its order:
     * the path, then its bare name, each beside the song and then in its `images` folder. Null for an address.
     */
    fun atPath(folder: String?, source: String): IndexedValue<ImportedFile>? {
        if (folder == null || "://" in source) return null
        val path = source.replace('\\', '/')
        return listOf(path, path.substringAfterLast('/')).distinct()
            .flatMap { listOf(it, LibraryFiles.ARCHIVE_FILES_FOLDER + it) }
            .firstNotNullOfOrNull { candidate ->
                val named = songFilePathKey(folder, candidate)?.let(byPath::get).orEmpty()
                named.singleOrNull() ?: named.singleOrNull { it.value.name == candidate.substringAfterLast('/') }
            }
    }

    /**
     * The file the song at [song] in the batch, which lay in [folder], names as [source], by its content too where
     * [isContentSearched]: hashing every file is only worth it for one the library lacks. [claimed] holds the songs that
     * find a file by its path, by the place of that file.
     */
    suspend fun find(
        source: String,
        song: Int,
        folder: String?,
        claimed: Map<Int, Set<Int>>,
        isContentSearched: Boolean,
    ): IndexedValue<ImportedFile>? {
        atPath(folder, source)?.let { return it }
        // A file another song of the batch finds in its own folder is that song's, whatever it is called.
        val named = songFileReferenceKey(source)?.let(byName::get).orEmpty().filter { claimed[it.index]?.contains(song) ?: true }
        (named.singleOrNull() ?: named.singleOrNull { it.value.name == source })?.let { return it }
        if (!isContentSearched || !LibraryFiles.isLibraryFileName(source)) return null
        return candidates.firstOrNull { source in contentNamesOf(it) }
    }

    /** What [candidate] holds, hashed only once it is asked for; null for one left unread. */
    suspend fun contentOf(candidate: IndexedValue<ImportedFile>): IncomingContent? {
        val file = candidate.value
        val staged = file.staged ?: return file.bytes.takeIf { it.isNotEmpty() }?.let(IncomingContent::Bytes)
        return stagedContents.getOrPut(candidate.index) { imageRepository.hashedStagedFile(staged)?.let(IncomingContent::Staged) }
    }

    /** The names the library would keep [candidate] under, as a picture and as an attachment. */
    suspend fun contentNamesOf(candidate: IndexedValue<ImportedFile>): Set<String> = contentNames.getOrPut(candidate.index) {
        val file = candidate.value
        val content = contentOf(candidate) ?: return@getOrPut emptySet()
        listOf(
            imageRepository.libraryNameOf(content),
            imageRepository.libraryNameOfAttachment(content, file.name.substringAfterLast('.', "")),
        ).mapNotNullTo(mutableSetOf()) { (it as? ImageIntake.Accepted)?.name }
    }
}
