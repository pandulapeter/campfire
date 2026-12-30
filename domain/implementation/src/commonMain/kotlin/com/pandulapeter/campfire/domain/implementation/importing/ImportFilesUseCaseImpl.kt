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

import com.pandulapeter.campfire.chordpro.edit.ChordProTags
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportProgress
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFileMissingException
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.ImportStagingRepository
import com.pandulapeter.campfire.data.repository.api.LibraryImageWriter
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.domain.implementation.importing.ImportPlanner
import com.pandulapeter.campfire.domain.implementation.importing.ImportPlanner.withSongFileNames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.yield
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class ImportFilesUseCaseImpl(
    private val songRepository: SongRepository,
    private val setlistRepository: SetlistRepository,
    private val logger: Logger,
    private val imageRepository: ImageRepository,
    private val importStagingRepository: ImportStagingRepository,
) : ImportFilesUseCase {

    /**
     * Songs first, setlists second: a setlist points at songs by file name, and a song that had to be renamed to
     * avoid a collision has to be followed to its new name before the setlist next to it in the archive is written.
     *
     * All of it inside one [ImageRepository.withImagesKept], each song's pictures stored just before the song, and the
     * songs adopted before the block ends: the library's pictures are pruned to what its songs name, and a prune between
     * a picture and the song naming it would delete the picture.
     *
     * Every staged file the plan names is asked for first, inside the block (so that nothing the block holds off can take
     * one in between), and one gone or no longer of its size throws [StagedFileMissingException] with nothing written.
     *
     * The block is let go of, and taken again, after the song with which the staged files moved in since it was taken
     * pass [MAX_STAGED_BYTES_PER_HOLD], the songs written so far adopted first, so a prune in between finds every file
     * moved in named: sync's deletions and the editor's Save, which wait for the block, wait for one share of a large
     * import rather than all of it (on the web, where a move writes the file, gigabytes take minutes). An import of files
     * in memory is written in one block, as before.
     */
    override suspend operator fun invoke(
        plan: ImportPlan,
        choices: ImportChoices,
        onProgress: (ImportProgress) -> Unit,
    ): ImportResult {
        val run = ImportRun(plan = plan, choices = choices, onProgress = onProgress)
        var isFirst = true
        var isDone = false
        while (!isDone) {
            imageRepository.withImagesKept { writer ->
                if (isFirst) {
                    requireStagedFiles(plan)
                    isFirst = false
                }
                try {
                    isDone = run.writeSongs(writer)
                    if (isDone) {
                        run.writeSetlists()
                        onProgress(ImportProgress(ImportProgress.Phase.IMPORTING, run.total, run.total))
                    }
                } catch (exception: CancellationException) {
                    isDone = true
                    throw exception
                } catch (exception: Exception) {
                    // Stop at the first write failure: setlists must never be remapped to songs that did not reach storage.
                    run.failAt(exception)
                    isDone = true
                } finally {
                    // One change to each list at the end (or at the end of each hold) rather than one per file, each of
                    // which would rebuild the lists downstream, and no read of the directory at all: every file written is
                    // in hand as what it became. It runs even when a write failed or the import was cancelled halfway,
                    // since the files written before that are on disk and would otherwise be missing from the lists until
                    // something else rescanned them.
                    if (isDone) onProgress(ImportProgress(ImportProgress.Phase.FINISHING))
                    withContext(NonCancellable) { run.adoptWritten() }
                }
            }
        }
        return run.result()
    }

    private suspend fun requireStagedFiles(plan: ImportPlan) {
        plan.songs.asSequence()
            .flatMap { it.images }
            .mapNotNull { (it.content as? IncomingContent.Staged)?.file }
            .distinct()
            .forEach { file -> if (!importStagingRepository.isIntact(file)) throw StagedFileMissingException(file.name) }
    }

    /** One import being written: what has been written, left out and reached so far, which the result is made of. */
    private inner class ImportRun(
        private val plan: ImportPlan,
        private val choices: ImportChoices,
        private val onProgress: (ImportProgress) -> Unit,
    ) {
        val importedSongs = mutableListOf<Song>()
        private var adoptedSongCount = 0
        private var adoptedSetlistCount = 0
        private val duplicateFileNames = mutableListOf<String>()
        private val convertedSongFileNames = mutableListOf<String>()
        private var restoredFileCount = 0
        private val songsWithFilesLeftOut = mutableListOf<ImportResult.SongWithFilesLeftOut>()

        /**
         * Where each imported file ended up, for the setlists. Only files that held exactly one song are in here: a file
         * that held several has no single name a setlist could have been pointing at. Kept per picked file the song came
         * out of, since names are only unique within one archive.
         */
        private val storedSongFileNamesByOrigin = mutableMapOf<Int?, MutableMap<String, String>>()

        val importedSetlists = mutableListOf<Setlist>()
        private val leftOut = mutableListOf<String>()
        val total = plan.songs.size + plan.setlists.size
        private var processedSongs = 0
        private var processedSetlists = 0
        private var currentFileName: String? = null
        private var failure: ImportResult.Failure? = null
        private var failedFileNames = emptyList<String>()
        private var unprocessedFileNames = emptyList<String>()

        private val storedImages = mutableMapOf<String, ImageIntake>()

        /**
         * Where each song of the plan ended up, by its place in the plan: a repeat of an earlier song of the batch is
         * wherever that one went, which was not known when the plan was made.
         */
        private val storedNames = arrayOfNulls<String>(plan.songs.size)

        /**
         * The songs of the plan the review left out, by their place in it: a repeat of one of them is left out with it
         * rather than being the duplicate of the different library song whose name they both wanted.
         */
        private val leftAloneIndices = mutableSetOf<Int>()

        /**
         * The files this import has written, folded as [libraryNames]: none is replaced by a later song of it, which goes
         * in numbered. Two songs can want one library file, and one deleted since the review leaves its name to be taken
         * by another song of the batch.
         */
        private val writtenNames = hashSetOf<String>()

        /**
         * The planner never asks about a name whose library file this import brings back unchanged; held here too, since
         * this is the one place anything is overwritten and the song lost would be one the import carries.
         */
        private val keptSongFileNames = plan.songs
            .filter { it.status == ImportPlan.Status.IDENTICAL && it.repeatedEntryIndex == null }
            .mapTo(hashSetOf()) { it.fileName }

        /**
         * A plan is held against the library as it was when it was reviewed; a sync run may have deleted, since then, the
         * file an identical song was going to be left as. The names come from the same list the planner used, folded the
         * way the storage layer compares names (LibraryFiles.identityKey), so a file another device re-spelt in case only is
         * still there. Read as the writing starts rather than at plan time, so that a sync run during the review is included.
         */
        private var libraryNames: Set<String>? = null

        /**
         * The same names, grown by every file this import writes, standing in for the listing of the songs folder the
         * storage would otherwise make for every song: on the web and iOS that made a large import quadratic. Kept apart
         * from [libraryNames], since a song written by this batch is not the library file an identical one matched.
         */
        private var takenNames: HashSet<String>? = null
        private var nextSongIndex = 0

        /**
         * Writes the songs from where the last call stopped, and answers whether every one is written: false where it
         * stopped after a song with which the staged files it moved in passed [MAX_STAGED_BYTES_PER_HOLD].
         */
        suspend fun writeSongs(writer: LibraryImageWriter): Boolean {
            if (nextSongIndex == 0) {
                libraryNames = songRepository.loadSongsIfNeeded()?.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.fileName) }
                takenNames = libraryNames?.toHashSet()
                noteNewSongs()
            }
            val libraryNames = libraryNames
            val takenNames = takenNames
            var stagedBytes = 0L
            while (nextSongIndex < plan.songs.size) {
                val index = nextSongIndex
                val entry = plan.songs[index]
                currentFileName = entry.sourceFileName ?: entry.fileName
                onProgress(ImportProgress(ImportProgress.Phase.IMPORTING, processedSongs, total, currentFileName))
                yield()
                val isGone = entry.isIdenticalToLibraryFile && libraryNames != null && LibraryFiles.identityKey(entry.fileName) !in libraryNames
                // A song that only gets its files back is the library's own, never the batch's: one deleted meanwhile
                // stays deleted, and its files are not stored for nobody.
                val isLibraryFileGone = isGone && !entry.isRestoringFiles
                val storedName = when (val action = if (isLibraryFileGone) Action.WRITE else action(ImportEntryKey(ImportEntryKey.Kind.SONG, index), entry.status)) {
                    Action.WRITE, Action.REPLACE -> {
                        // A replacement goes over the file as the library lists it; anything else is written under the
                        // name the app gives the song, which the storage layer numbers if it is taken. An identical
                        // song's name is the library file it matched, which may be a numbered sibling or a name of an
                        // older rule, so one written because that file has gone is named by its own header, the way the
                        // preparation named it.
                        val replacedFileName = entry.replacesFileName ?: entry.fileName
                        val shouldReplace = action == Action.REPLACE && replacedFileName !in keptSongFileNames &&
                            LibraryFiles.identityKey(replacedFileName) !in writtenNames
                        // Tagged in the text that is written rather than afterwards, so that each file is written once and
                        // a sync run sees a song arrive, not a song arrive and then change.
                        val text = choices.tags.fold(IncomingImages.store(entry, writer, storedImages)) { text, tag ->
                            ChordProTags.addTag(text, tag, fold = String::normalizedToNfc)
                        }
                        songRepository.importSong(
                            fileName = when {
                                shouldReplace -> replacedFileName
                                isLibraryFileGone -> songRepository.importFileName(
                                    fallbackTitle = entry.sourceFileName?.substringBeforeLast('.').orEmpty(),
                                    text = text,
                                )

                                else -> entry.fileName
                            },
                            text = text,
                            shouldReplace = shouldReplace,
                            takenNames = takenNames,
                        ).also {
                            LibraryFiles.identityKey(it.fileName).let { name ->
                                writtenNames += name
                                takenNames?.add(name)
                            }
                            importedSongs += it
                            if (entry.isConverted) convertedSongFileNames += it.fileName
                            noteFilesLeftOut(entry, it.fileName)
                        }.fileName
                    }

                    // Already in the library, or already written by this import, so the name it arrived under points there.
                    // The library's copy names the same pictures, which a library restored without them (Android's
                    // backup leaves them out) gets back from the archive here; a picture it holds is not written again.
                    Action.DISREGARD -> (entry.repeatedEntryIndex?.let(storedNames::getOrNull) ?: entry.fileName).also {
                        if (entry.isIdenticalToLibraryFile && !isGone) {
                            IncomingImages.store(entry, writer, storedImages)
                            noteFilesLeftOut(entry, it)
                            if (entry.isRestoringFiles) restoredFileCount += entry.images.size
                        }
                        // A repeat of an entry left out goes with it, and is not reported again: the review lists only
                        // the first of the repeats, which is already there.
                        if (isGone || entry.repeatedEntryIndex in leftAloneIndices) {
                            leftAloneIndices += index
                        } else {
                            duplicateFileNames += it
                        }
                    }

                    // The library's spelling of the name where it holds the file under another one (case, Unicode form),
                    // since that is the name the song list holds and the batch's setlists are pointed at. The result
                    // names it as the review did, by the file it arrived in, since the stored name is no file the user saw.
                    Action.LEAVE_ALONE -> (entry.replacesFileName ?: entry.fileName).also {
                        leftAloneIndices += index
                        leftOut += entry.sourceFileName ?: entry.fileName
                    }
                }
                storedNames[index] = storedName
                // A new song left out has no file a setlist could point at, and the name it would have had may be an
                // earlier song of the batch's: the setlists keep the name it arrived under, which shows as a missing song.
                val isLeftOutNew = entry.status == ImportPlan.Status.NEW && index in leftAloneIndices
                if (!isLeftOutNew) {
                    entry.sourceFileName?.let { storedSongFileNamesByOrigin.getOrPut(entry.origin) { mutableMapOf() }[it] = storedName }
                }
                processedSongs++
                currentFileName = null
                nextSongIndex++
                stagedBytes += entry.images.sumOf { image -> (image.content as? IncomingContent.Staged)?.size ?: 0L }
                if (stagedBytes >= MAX_STAGED_BYTES_PER_HOLD && nextSongIndex < plan.songs.size) return false
            }
            return true
        }

        /**
         * Says which songs this import is about to create, before the first of them: sync is told of each file the user puts
         * into the library, and one by one that is a write a song of a record as long as the import. One written under
         * another name than planned is told of as it is written.
         */
        private suspend fun noteNewSongs() {
            val created = plan.songs
                .filterIndexed { index, entry -> action(ImportEntryKey(ImportEntryKey.Kind.SONG, index), entry.status) == Action.WRITE }
                .map { it.fileName }
                .filter { LibraryFiles.identityKey(it) !in libraryNames.orEmpty() }
            if (created.size > 1) songRepository.noteImporting(created)
        }

        /** Puts the songs and setlists written since the last call into their lists, in one change each. */
        suspend fun adoptWritten() {
            songRepository.adoptImported(importedSongs.subList(adoptedSongCount, importedSongs.size).toList())
            setlistRepository.adoptImported(importedSetlists.subList(adoptedSetlistCount, importedSetlists.size).toList())
            adoptedSongCount = importedSongs.size
            adoptedSetlistCount = importedSetlists.size
        }

        suspend fun writeSetlists() {
            val librarySetlists = setlistRepository.loadSetlistsIfNeeded().orEmpty()
            // Planned again on the names the songs actually got: a song kept next to the one it collided with is
            // numbered, and a setlist pointing at it is then no longer the library's setlist it was the same as.
            val storedSongFileNames = ImportPlanner.SongFileNames(storedSongFileNamesByOrigin)
            val setlists = ImportPlanner.replanSetlists(
                planned = plan.setlists,
                librarySetlists = librarySetlists,
                songFileNames = storedSongFileNames,
            )
            plan.setlists.zip(setlists).forEachIndexed { index, (planned, entry) ->
                currentFileName = planned.sourceFileName
                onProgress(ImportProgress(ImportProgress.Phase.IMPORTING, processedSongs + processedSetlists, total, currentFileName))
                yield()
                val replacedFileName = entry.replacesFileName ?: entry.fileName
                // A question the review did not ask, or asked about another library file (sync may have changed the
                // setlists meanwhile), goes in numbered rather than being replaced by an answer that was not about it.
                val isAnswered = planned.status == ImportPlan.Status.CONFLICTING && (planned.replacesFileName ?: planned.fileName) == replacedFileName
                val key = ImportEntryKey(ImportEntryKey.Kind.SETLIST, index)
                val action = if (entry.status == ImportPlan.Status.CONFLICTING && !isAnswered && choices.isChosen(key)) {
                    Action.WRITE
                } else {
                    action(key, entry.status)
                }
                when (action) {
                    Action.WRITE, Action.REPLACE -> {
                        // The planner asks about each library setlist once, and never about one the batch brings back
                        // unchanged; it has just planned these, so a replacement needs no second check.
                        val shouldReplace = action == Action.REPLACE
                        // A setlist that arrived naming no day of its own carries the day it was imported on, the way a
                        // new one carries the day it was created here. Replacing a library setlist, it says nothing about
                        // that one's day or countdown, so both stay what the library had; written numbered instead, it is
                        // a new setlist and keeps the import's day.
                        val replaced = if (shouldReplace) librarySetlists.firstOrNull { it.fileName == replacedFileName } else null
                        importedSetlists += setlistRepository.importSetlist(
                            setlist = entry.setlist.withSongFileNames(storedSongFileNames.forOrigin(planned.origin)).let {
                                if (planned.isDated || replaced == null) it else it.copy(date = replaced.date, isCountdownShown = replaced.isCountdownShown)
                            }.copy(fileName = if (shouldReplace) replacedFileName else entry.fileName),
                            shouldReplace = shouldReplace,
                        )
                    }

                    Action.DISREGARD -> duplicateFileNames += entry.fileName
                    Action.LEAVE_ALONE -> leftOut += planned.sourceFileName
                }
                processedSetlists++
                currentFileName = null
            }
        }

        /** Counted as the review's row counts them, so that the report names what the review said would be missing. */
        private fun noteFilesLeftOut(entry: ImportPlan.SongEntry, fileName: String) {
            val pictureCount = entry.images.count { !it.isAttachment && it.name == null }
            val attachmentCount = entry.images.count { it.isAttachment && it.name == null }
            if (pictureCount + attachmentCount > 0) {
                songsWithFilesLeftOut += ImportResult.SongWithFilesLeftOut(fileName = fileName, pictureCount = pictureCount, attachmentCount = attachmentCount)
            }
        }

        fun failAt(exception: Exception) {
            logger.log("Could not import ${currentFileName ?: "the batch"}: ${exception.message}")
            failure = ImportResult.Failure.of(exception)
            failedFileNames = listOfNotNull(currentFileName)
            val remaining = plan.songs.drop(processedSongs).map { it.sourceFileName ?: it.fileName } +
                plan.setlists.drop(processedSetlists).map { it.sourceFileName }
            unprocessedFileNames = if (currentFileName == null) remaining else remaining.drop(1)
        }

        /**
         * An identical entry is disregarded even where the choices name it, since the review offers it no box: it is
         * already in the library, and leaving it out would only report a file the library still has as left out.
         */
        private fun action(key: ImportEntryKey, status: ImportPlan.Status) = when {
            status == ImportPlan.Status.IDENTICAL -> Action.DISREGARD
            !choices.isChosen(key) -> Action.LEAVE_ALONE
            status == ImportPlan.Status.NEW -> Action.WRITE
            else -> when (choices.resolutionOf(key)) {
                // The name is taken, so writing under it is what produces the "_2" the storage layer suffixes — which is
                // also how a NEW entry whose name an earlier file of the same import took gets its number.
                ImportConflictResolution.KEEP_BOTH -> Action.WRITE
                ImportConflictResolution.REPLACE -> Action.REPLACE
            }
        }

        fun result() = ImportResult(
            importedSongFileNames = importedSongs.map { it.fileName },
            importedSetlistFileNames = importedSetlists.map { it.fileName },
            skippedFiles = plan.skippedFiles,
            // One for every row the review left unticked, two files of the same name from two folders included.
            leftOutFileNames = leftOut,
            failure = failure,
            failedFileNames = failedFileNames,
            unprocessedFileNames = unprocessedFileNames,
            // Names library files and is filled once per incoming entry, so a song the batch brings twice would be named
            // twice; and a repeat of a song or a setlist this import wrote was not in the library before it.
            duplicateFileNames = duplicateFileNames.distinct() - importedSongs.mapTo(hashSetOf()) { it.fileName } -
                importedSetlists.mapTo(hashSetOf()) { it.fileName },
            convertedSongFileNames = convertedSongFileNames,
            songsWithFilesLeftOut = songsWithFilesLeftOut,
            restoredFileCount = restoredFileCount,
        )
    }

    /** What one planned file turns into once the review has been answered. */
    private enum class Action {
        WRITE,
        REPLACE,
        DISREGARD,
        LEAVE_ALONE,
    }

    /** An identical song that matched a library file rather than an earlier song of the same batch. */
    private val ImportPlan.SongEntry.isIdenticalToLibraryFile get() = status == ImportPlan.Status.IDENTICAL && repeatedEntryIndex == null

    internal companion object {

        /**
         * How much an import moves in from the staging folder while it holds `withImagesKept` before it lets go once: a
         * few seconds of the web's moves (about 130 MB a second on a desktop browser), nothing on a platform that renames.
         */
        const val MAX_STAGED_BYTES_PER_HOLD = 256L * 1024 * 1024
    }
}
