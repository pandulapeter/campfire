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

import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.data.formats.image.ImageInfo
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.image.ImageSize
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.importing.StagedFileMissingException
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.repository.api.EditorDraftRepository
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.LibraryImageWriter
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.implementation.base.RepositoryEnvironment
import com.pandulapeter.campfire.data.source.local.api.ImageLocalSource
import com.pandulapeter.campfire.data.source.local.api.ImageShelf
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLocalSource
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

/**
 * Pruning follows [CoverArtRepositoryImpl]'s: after each finished read of the library (never a scan's batches, which
 * would prune the pictures of songs not read yet). Unlike a cover, a picture exists nowhere else once deleted here and
 * synced, so a prune deletes only where it is sure: under [keeping], which every write of a picture and the songs naming
 * it holds, from the songs as the repository holds them at that moment, and only once every song file of the folder is
 * among them (one that could not be read may name the picture) and the folder itself is there (one moved away from outside
 * the app lists as empty, and comes back naming every picture it did). A sync run writes pictures before the songs naming them,
 * read only as its refreshes catch up, so it holds the pruning for its whole length ([withPruningHeld]).
 */
@Single
internal class ImageRepositoryImpl(
    private val imageLocalSource: ImageLocalSource,
    private val songRepository: SongRepository,
    private val libraryFileLocalSource: LibraryFileLocalSource,
    private val editorDraftRepository: EditorDraftRepository,
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    private val environment: RepositoryEnvironment,
) : ImageRepository {

    private val scope = environment.scopeFor("images")
    private val keeping = Mutex()
    private val sizes = mutableMapOf<String, ImageSize>()
    private val sizesMutex = Mutex()
    private val _changes = MutableStateFlow(0L)
    override val changes = _changes.asStateFlow()
    private val _librarySizes = MutableStateFlow<LibraryFileSizes?>(null)
    override val librarySizes = _librarySizes.asStateFlow()

    /** What the editor's open text names, or until it says, what the draft it left behind names. Guarded by [keeping]. */
    private var editorImages = emptySet<String>()
    private var hasEditorReported = false

    /**
     * Everything the editor's text has named since the editor opened, which its Undo may name again after a Save let the
     * library prune it. Guarded by [keeping].
     */
    private val editorSessionImages = mutableSetOf<String>()

    /** What an open Attachments sheet picked and has not saved, kept from the draft shelf's tidying. Guarded by [keeping]. */
    private var pickedAttachments = emptySet<String>()

    /**
     * What the launch's tidying of the draft shelf waits for: a process restored with an Attachments sheet open holds what
     * that sheet had picked, which nothing else names. One started in the background, with no app to report, tidies nothing.
     */
    private val havePicksBeenReported = MutableStateFlow(false)

    /** Draft pictures written by this process, which the launch's tidying of the draft shelf must not take. */
    private val draftImagesWrittenHere = mutableSetOf<String>()

    /**
     * What a prune moved from the library to the draft shelf for an editor, kept there for the rest of the process rather
     * than only while that editor is open: a line cut from one song is pasted into another in the next editor, whose Save
     * takes the file from the shelf. The next launch's tidying deletes it, and a picture nothing named in either is
     * never shelved. Guarded by [keeping].
     */
    private val prunedToDraft = mutableSetOf<String>()

    /** What the draft found at the launch names, null until it has been read, or where it cannot be. Guarded by [keeping]. */
    private var launchDraftFiles: Set<String>? = null

    /**
     * The names the songs held at the last prune, null before the first. A prune with the same set is skipped unless a
     * picture may have been left unnamed since: one written to the library, or one the editor let go of.
     */
    private var prunedFor: Set<String>? = null
    private var mayHaveStrays = false

    /**
     * How many [withPruningHeld] blocks are running (counted outside [keeping], read by a prune under it), and whether a
     * prune was asked for while any was, which the last to end then makes, judging every picture again. The flag is
     * guarded by [keeping].
     */
    private val pruningHolds = MutableStateFlow(0)
    private var isPruneOwed = false
    private val pruneRequests = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            // Null where the draft could not be read: it may name any of the draft's pictures, so they are all kept, for the
            // editor that reads it after all and for the next launch's tidying.
            val draftNames = environment.logger.recovering(describe = { "Could not read the editor's draft: ${it::class.simpleName}" }, fallback = { null }) {
                editorDraftRepository.loadEditorDraft()?.all?.flatMapTo(mutableSetOf()) { libraryFilesNamedBy(it.text) }.orEmpty()
            }
            keeping.withLock {
                // An editor that has already said what it holds knows better than the draft it was restored from.
                if (!hasEditorReported) editorImages = draftNames.orEmpty()
                launchDraftFiles = draftNames
            }
            if (draftNames != null) {
                launch {
                    havePicksBeenReported.first { it }
                    releaseDeletedFiles()
                }
            }
            launch { songRepository.songs.filterIsInstance<DataState.Idle<*>>().collect { pruneRequests.send(Unit) } }
            launch {
                changes.collectLatest {
                    // An import stores thousands of files inside one kept block, each a change, and a listing stats every
                    // file of the folder (opens it, on the web) without stopping for a newer change: the sizes are listed
                    // once the block lets go, not over and over behind the import.
                    keeping.withLock { }
                    _librarySizes.value = imageLocalSource.listLibrarySizes(environment.logger)
                }
            }
            for (request in pruneRequests) prune()
        }
    }

    override suspend fun loadImage(name: String): ByteArray? = environment.logger.recovering(
        describe = { "Could not read the picture \"$name\": ${it::class.simpleName}" },
        fallback = { null },
    ) {
        imageLocalSource.readImage(ImageShelf.LIBRARY, name) ?: imageLocalSource.readImage(ImageShelf.DRAFT, name)
    }

    /** Cached by name for good: a name is its content, so what it says about a picture never changes. */
    override suspend fun loadImageSize(name: String): ImageSize? {
        sizesMutex.withLock { sizes[name] }?.let { return it }
        val size = loadImage(name)?.let { bytes -> withContext(environment.computation) { LibraryImages.shownSizeOf(bytes) } } ?: return null
        sizesMutex.withLock { sizes[name] = size }
        return size
    }

    override suspend fun readImageSize(bytes: ByteArray) = withContext(environment.computation) { LibraryImages.shownSizeOf(bytes) }

    override suspend fun loadStagedImage(file: StagedFile): ByteArray? = if (file.size > ImportLimits.MAX_IMAGE_FILE_SIZE) {
        null
    } else {
        environment.logger.recovering(
            describe = { "Could not read the staged picture \"${file.name}\": ${it::class.simpleName}" },
            fallback = { null },
        ) {
            imageLocalSource.readStagedHead(file, file.size.toInt())
        }
    }

    override suspend fun hashedStagedFile(file: StagedFile) = withContext(environment.computation) {
        imageLocalSource.hashStaged(file)?.let { file.copy(sha256Hex = it) }
    }

    override suspend fun loadLibraryImageNames() = imageLocalSource.listImageNames(ImageShelf.LIBRARY).sorted()

    override suspend fun loadLibraryFileSizes() = imageLocalSource.listImageSizes(ImageShelf.LIBRARY)

    override suspend fun libraryNameOf(content: IncomingContent) = nameFor(content) { examinePicture(content) }

    override suspend fun libraryNameOfAttachment(content: IncomingContent, extension: String) =
        nameFor(content) { LibraryImages.examineAttachment(content.size, extension) }

    private suspend fun nameFor(content: IncomingContent, examine: suspend () -> LibraryImages.Examined): ImageIntake = withContext(environment.computation) {
        val examined = examine()
        examined.refusal?.let { return@withContext ImageIntake.Refused(it) }
        LibraryImages.contentNamesOf(content, examined.extension)?.firstOrNull { name -> !otherBytesUnder(name, content, ImageShelf.LIBRARY) }
            ?.let { ImageIntake.Accepted(it) }
            ?: ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE)
    }

    /** [LibraryImages.examine] of [content], a staged picture from its head and size alone, never read whole. */
    private suspend fun examinePicture(content: IncomingContent) = when (content) {
        is IncomingContent.Bytes -> LibraryImages.examine(content.bytes)
        is IncomingContent.Staged -> if (content.size > ImportLimits.MAX_IMAGE_FILE_SIZE) {
            LibraryImages.examine(head = ByteArray(0), size = content.size)
        } else {
            val head = imageLocalSource.readStagedHead(content.file, ImageInfo.MAX_HEADER_BYTES) ?: throw StagedFileMissingException(content.file.name)
            LibraryImages.examine(head = head, size = content.size)
        }
    }

    override suspend fun addDraftImage(bytes: ByteArray): ImageIntake = addDraft(bytes) { LibraryImages.examine(bytes) }

    override suspend fun addDraftAttachment(bytes: ByteArray, extension: String) = addDraft(bytes) { LibraryImages.examineAttachment(bytes, extension) }

    private suspend fun addDraft(bytes: ByteArray, examine: suspend () -> LibraryImages.Examined): ImageIntake = withContext(NonCancellable) {
        val content = IncomingContent.Bytes(bytes)
        keeping.withLock {
            store(content, shelf = ImageShelf.DRAFT, examine = examine, isTaken = { name -> otherBytesUnder(name, content, ImageShelf.LIBRARY, ImageShelf.DRAFT) })
                .also { intake -> if (intake is ImageIntake.Accepted) draftImagesWrittenHere += intake.name }
        }
    }

    override fun holdEditorImages(names: Set<String>) {
        scope.launch {
            val hasReleased = keeping.withLock {
                hasEditorReported = true
                editorSessionImages += names
                (editorImages - names).isNotEmpty().also { hasReleased ->
                    editorImages = names
                    if (hasReleased) mayHaveStrays = true
                }
            }
            if (hasReleased) pruneRequests.send(Unit)
        }
    }

    override suspend fun holdTakenBackFiles(names: Set<String>) = withContext(NonCancellable) {
        keeping.withLock { editorSessionImages += names }
    }

    override suspend fun holdPickedAttachments(names: Set<String>) = withContext(NonCancellable) {
        keeping.withLock { pickedAttachments = names }
        havePicksBeenReported.value = true
    }

    override suspend fun clearDraftImages() = withContext(NonCancellable) {
        keeping.withLock {
            draftImagesWrittenHere.clear()
            editorSessionImages.clear()
            launchDraftFiles = emptySet()
            tidyDraftShelf(keep = pickedAttachments)
        }
    }

    /** Also the launch's tidying. Before an Attachments sheet could say what it holds, or with a draft unread, that is left to it. */
    override suspend fun releaseDeletedFiles() = withContext(NonCancellable) {
        keeping.withLock {
            val draftFiles = launchDraftFiles
            if (havePicksBeenReported.value && draftFiles != null) {
                tidyDraftShelf(keep = draftFiles + editorImages + editorSessionImages + pickedAttachments)
            }
        }
    }

    override suspend fun <T> withImagesKept(block: suspend (LibraryImageWriter) -> T): T = keeping.withLock {
        try {
            block(writer)
        } finally {
            // The songs the block wrote are in the repository by now, so a prune that finds a picture of it unnamed is
            // looking at a song that was not saved after all.
            if (mayHaveStrays) pruneRequests.trySend(Unit)
        }
    }

    override suspend fun <T> withPruningHeld(block: suspend () -> T): T {
        pruningHolds.update { it + 1 }
        try {
            return block()
        } finally {
            // Let go of without waiting for [keeping], which an import may hold for minutes: the prune owed runs on this
            // repository's scope, and finds whatever the import wrote by then.
            if (pruningHolds.updateAndGet { it - 1 } == 0) {
                scope.launch {
                    val isOwed = keeping.withLock { isPruneOwed.also { if (it) mayHaveStrays = true } }
                    if (isOwed) pruneRequests.send(Unit)
                }
            }
        }
    }

    override fun onLibraryImagesChanged() = _changes.update { it + 1 }

    private val writer: LibraryImageWriter = object : LibraryImageWriter {

        /** Read only inside [withImagesKept], under [keeping], which guards [editorImages]. */
        override val heldNames get() = editorImages

        override suspend fun addImage(content: IncomingContent): ImageIntake = addToLibrary(content) { examinePicture(content) }

        override suspend fun addAttachment(content: IncomingContent, extension: String) =
            addToLibrary(content) { LibraryImages.examineAttachment(content.size, extension) }

        private suspend fun addToLibrary(content: IncomingContent, examine: suspend () -> LibraryImages.Examined) = withContext(NonCancellable) {
            store(content, shelf = ImageShelf.LIBRARY, examine = examine, isTaken = { name -> otherBytesUnder(name, content, ImageShelf.LIBRARY) })
        }

        override suspend fun moveDraftImages(names: Set<String>): Map<String, String> = withContext(NonCancellable) {
            val renamed = mutableMapOf<String, String>()
            names.forEach { name ->
                when (val intake = withContext(environment.computation) { copyDraftFile(name) }) {
                    null -> Unit
                    is ImageIntake.Accepted -> if (intake.name != name) renamed[name] = intake.name
                    // Taken in as a draft, so it passes again; were it ever refused, the song shows it as missing.
                    is ImageIntake.Refused -> environment.logger.log("Could not keep the file \"$name\": ${intake.reason}")
                }
            }
            renamed
        }

        /**
         * A draft file put into the library under the content name it was given at intake, checked by hashing it where it
         * lies: a name the library holds with the same bytes needs nothing written, one it holds with other bytes passes to
         * the next content name, as [store] does. Copied rather than moved, never read whole: the editor may still show it
         * from the draft shelf, and its Undo may bring back a line naming it after a later Save let the library prune it.
         * Null where the draft holds no such file.
         */
        private suspend fun copyDraftFile(name: String): ImageIntake? {
            val size = imageLocalSource.imageSize(ImageShelf.DRAFT, name) ?: return null
            val hex = imageLocalSource.hashImage(ImageShelf.DRAFT, name) ?: return null
            if (!LibraryFiles.isLibraryFileNamedFor(name, hex)) {
                // Not what its name says (damaged, or put there by hand): taken in from its bytes, as any file is.
                return imageLocalSource.readImage(ImageShelf.DRAFT, name)?.let { addDraftFile(name, it) }
            }
            for (candidate in LibraryImages.contentNamesOf(hex, "." + name.substringAfterLast('.'))) {
                when (imageLocalSource.imageSize(ImageShelf.LIBRARY, candidate)) {
                    null -> {
                        imageLocalSource.copyImage(from = ImageShelf.DRAFT, name = name, to = ImageShelf.LIBRARY, toName = candidate)
                        mayHaveStrays = true
                        _changes.update { it + 1 }
                        return ImageIntake.Accepted(candidate)
                    }
                    size -> if (imageLocalSource.hashImage(ImageShelf.LIBRARY, candidate) == hex) return ImageIntake.Accepted(candidate)
                }
            }
            return ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE)
        }

        /**
         * A draft file stored as what its name says: an attachment keeps the extension it was taken in with, and a name
         * that is a picture's is stored as a picture, or as an attachment where it is none (a picture attached rather than
         * shown may be larger than a picture can be).
         */
        private suspend fun addDraftFile(name: String, bytes: ByteArray): ImageIntake {
            val asPicture = if (LibraryFiles.isLibraryImageName(name)) addImage(bytes) else null
            return if (asPicture is ImageIntake.Accepted) asPicture else addAttachment(bytes, name.substringAfterLast('.'))
        }
    }

    /**
     * Must be called under [keeping]. Examining, hashing, and comparing a file are one hop to [RepositoryEnvironment.computation]:
     * the editor and the Attachments sheet call this from the main thread, which a 50 MB attachment would hold for
     * seconds, long enough that the work bar waiting to appear could not either.
     */
    private suspend fun store(
        content: IncomingContent,
        shelf: ImageShelf,
        examine: suspend () -> LibraryImages.Examined,
        isTaken: suspend (String) -> Boolean,
    ): ImageIntake {
        val (examined, name) = withContext(environment.computation) {
            val examined = examine()
            if (examined.refusal != null) return@withContext examined to null
            // Every name taken by another picture would take 49 pictures sharing a SHA-256 prefix of 64 digits.
            examined to LibraryImages.contentNamesOf(content, examined.extension)?.firstOrNull { !isTaken(it) }
        }
        examined.refusal?.let { return ImageIntake.Refused(it) }
        if (name == null) return ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE)
        when (content) {
            is IncomingContent.Bytes -> if (!imageLocalSource.hasImage(shelf, name)) {
                imageLocalSource.writeImage(shelf, name, content.bytes)
                onStored(shelf)
            }
            // Never over a file of the name, which holds the same bytes (isTaken said so): its staged copy goes instead.
            is IncomingContent.Staged -> {
                imageLocalSource.moveStagedFile(content.file, shelf, name)
                onStored(shelf)
            }
        }
        return ImageIntake.Accepted(name)
    }

    private fun onStored(shelf: ImageShelf) {
        if (shelf == ImageShelf.LIBRARY) mayHaveStrays = true
        _changes.update { it + 1 }
    }

    private suspend fun Sequence<String>.firstOrNull(predicate: suspend (String) -> Boolean): String? {
        for (name in this) if (predicate(name)) return name
        return null
    }

    /**
     * Whether a shelf holds different bytes under [name], which makes the name another picture's. A file of another size is
     * that without being read; one of the same size is compared with [content] a slice at a time, neither read whole.
     */
    private suspend fun otherBytesUnder(name: String, content: IncomingContent, vararg shelves: ImageShelf) = shelves.any { shelf ->
        when (imageLocalSource.imageSize(shelf, name)) {
            null -> false
            content.size -> !imageLocalSource.holdsContent(shelf, name, content)
            else -> true
        }
    }

    /** Must be called under [keeping]. Deletes nothing while the deletions cannot say what they name, for the next launch's tidying. */
    private suspend fun tidyDraftShelf(keep: Set<String>) {
        val held = keep + prunedToDraft + (recentlyDeletedRepository.heldFileNames() ?: return)
        environment.logger.recovering(describe = { "Could not tidy the draft's pictures: ${it::class.simpleName}" }, fallback = {}) {
            imageLocalSource.listImageNames(ImageShelf.DRAFT)
                .filter { it !in held && it !in draftImagesWrittenHere }
                .forEach { imageLocalSource.deleteImage(ImageShelf.DRAFT, it) }
        }
    }

    private suspend fun prune() = environment.logger.recovering(
        describe = { "Could not prune the library's pictures: ${it::class.simpleName}" },
        fallback = {},
    ) {
        keeping.withLock {
            if (pruningHolds.value > 0) {
                isPruneOwed = true
                return@withLock
            }
            isPruneOwed = false
            // The repository's list as it is now, rather than the state that asked for the prune, which may be from before
            // the songs a kept block just wrote.
            val songs = songRepository.loadSongsIfNeeded() ?: return@withLock
            val named = songs.flatMapTo(mutableSetOf()) { it.libraryFileNames }
            if (named == prunedFor && !mayHaveStrays) return@withLock
            val unnamed = imageLocalSource.listImageNames(ImageShelf.LIBRARY).filter { it !in named && it !in editorImages }
            if (unnamed.isNotEmpty()) {
                if (libraryFileLocalSource.isFolderMissing(LibraryCollections.SONGS)) {
                    environment.logger.log("Kept ${unnamed.size} files no song names: the songs' folder is missing.")
                    return@withLock
                }
                val read = songs.mapTo(mutableSetOf()) { it.fileName }
                val unread = songRepository.loadSongFileSizes().keys.filter { it !in read }
                if (unread.isNotEmpty()) {
                    environment.logger.log("Kept ${unnamed.size} files no song names: ${unread.size} song files could not be read.")
                    return@withLock
                }
            }
            // What could not be taken out is tried again by the next finished read, whatever its songs name.
            mayHaveStrays = !takeOutOfLibrary(unnamed)
            prunedFor = named
        }
    }

    /**
     * Takes the files [unnamed] by any song out of the library, and answers whether all of them went. Each fails on its own,
     * and what nothing holds goes first: songs are often deleted to make room on a full device. Under [keeping].
     */
    private suspend fun takeOutOfLibrary(unnamed: List<String>): Boolean {
        // Null where the deletions cannot say what they name, and any of the files may be one of theirs.
        val held = recentlyDeletedRepository.heldFileNames()?.let { it + editorSessionImages }
        val goneCount = unnamed.sortedBy { held == null || it in held }.count { name ->
            environment.logger.recovering(describe = { "Could not take \"$name\" out of the library: ${it::class.simpleName}" }, fallback = { false }) {
                if (held == null || name in held) moveToDraftShelf(name) else imageLocalSource.deleteImage(ImageShelf.LIBRARY, name)
                true
            }
        }
        if (goneCount > 0) {
            environment.logger.log("Took $goneCount files no song names out of the library.")
            _changes.update { it + 1 }
        }
        return goneCount == unnamed.size
    }

    /**
     * The library holds only what a saved song names, so what an Undo or a paste into another song may bring back waits on
     * the draft shelf, which the next Save takes it from: an editor's until the process ends, a deleted song's for as long
     * as it can be brought back.
     */
    private suspend fun moveToDraftShelf(name: String) {
        // Before the move, which can fail with the file already on the shelf, whose tidying would then delete the only copy.
        if (name in editorSessionImages) prunedToDraft += name
        if (imageLocalSource.imageSize(ImageShelf.DRAFT, name) == null) {
            imageLocalSource.moveImage(from = ImageShelf.LIBRARY, name = name, to = ImageShelf.DRAFT)
        } else {
            imageLocalSource.deleteImage(ImageShelf.LIBRARY, name)
        }
    }
}
