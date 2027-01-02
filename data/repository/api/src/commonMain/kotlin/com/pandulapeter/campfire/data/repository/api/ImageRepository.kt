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

import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageSize
import com.pandulapeter.campfire.data.model.importing.IncomingContent
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import kotlinx.coroutines.flow.StateFlow

/**
 * The pictures songs show (`{image: src=…}`) and the files attached to them (`{meta: attachment …}`): files of the
 * library named by their content, kept while a song names them (`libraryFilesNamedBy`), plus the ones the editor's
 * unsaved text names, which wait outside the library until Save. Named for pictures, which it held first; everything it
 * says of a picture's keeping holds for an attachment too.
 *
 * **A picture's name is its content**: the lowercase hex of its SHA-256 (16 digits, more where a different picture took
 * the shorter name) and its format's extension, so a picture is never edited, only added or deleted, and the same
 * picture in two songs or on two devices is one file. **The library holds only what a saved song names**: a picture no
 * song names is deleted once the library has been read whole, as long as nothing holds it (the editor's text,
 * [withImagesKept], [withPruningHeld]) and every song file of the folder was read, since a song that could not be read may name it.
 */
interface ImageRepository {

    /**
     * Changes whenever a picture of either shelf is written or deleted, by sync too, and whenever sync writes or deletes one of the
     * private notes': whoever shows one that was missing asks again.
     */
    val changes: StateFlow<Long>

    /**
     * What the library's files take up on disk, listed again after every [changes]; null until first listed. The totals
     * are never the draft's, which are not the library's until Save; `LibraryFileSizes.fileSizes` names both shelves'.
     */
    val librarySizes: StateFlow<LibraryFileSizes?>

    /**
     * The picture called [name], from the library or else the editor's draft, or null where neither holds it or it
     * cannot be read.
     */
    suspend fun loadImage(name: String): ByteArray?

    /**
     * The size [loadImage]'s picture is shown at before scaling, read from its header; null as for [loadImage], and for one
     * cut off inside its data, which would draw as an empty box.
     */
    suspend fun loadImageSize(name: String): ImageSize?

    /**
     * The size the picture [bytes] holds is shown at before scaling, read from its header as [loadImageSize] reads a kept
     * one's, or null where it is not a picture every platform can show: what a picture not kept anywhere yet (one an
     * import under review brings) is laid out by.
     */
    suspend fun readImageSize(bytes: ByteArray): ImageSize?

    /**
     * The picture an import staged as [file] (`IncomingContent.Staged`), read whole from the staging folder, or null where
     * it is gone, cannot be read, or is larger than `ImportLimits.MAX_IMAGE_FILE_SIZE`, which no staged picture a plan
     * brings is: what the preview of an import under review shows it from, as [loadImage] answers for a kept one.
     */
    suspend fun loadStagedImage(file: StagedFile): ByteArray?

    /**
     * [file], received into the staging folder with no hash, with its content's, which a file a song shows or attaches is
     * named by; null where it is gone.
     */
    suspend fun hashedStagedFile(file: StagedFile): StagedFile?

    /** The names of the library's files, pictures and attachments (never the draft's), sorted: what an export may carry. */
    suspend fun loadLibraryImageNames(): List<String>

    /** The size of each of the library's files, by name, from a listing that reads none of them. */
    suspend fun loadLibraryFileSizes(): Map<String, Long>

    /**
     * What [LibraryImageWriter.addImage] would answer for [content] now, with nothing written: the name the library would
     * keep it under, or why it would refuse it. What an import plans with before anything is written; the write may
     * still come out under a longer name, should a different picture have taken this one in between.
     *
     * A picture is judged by its first `ImageInfo.MAX_HEADER_BYTES` and its size alone, so a staged one
     * (`IncomingContent.Staged`) is never read whole, and named by the hash its staging took. Comparing it with a library
     * file under the same name reads both a slice at a time. A staged file that is gone throws
     * `StagedFileMissingException`.
     */
    suspend fun libraryNameOf(content: IncomingContent): ImageIntake

    /** [libraryNameOf] of a picture in memory. */
    suspend fun libraryNameOf(bytes: ByteArray): ImageIntake = libraryNameOf(IncomingContent.Bytes(bytes))

    /**
     * What [LibraryImageWriter.addAttachment] would answer for [content] arriving with [extension] now, with nothing
     * written, as [libraryNameOf] answers for a picture: judged by its size and [extension] alone.
     */
    suspend fun libraryNameOfAttachment(content: IncomingContent, extension: String): ImageIntake

    /** [libraryNameOfAttachment] of a file in memory. */
    suspend fun libraryNameOfAttachment(bytes: ByteArray, extension: String): ImageIntake =
        libraryNameOfAttachment(IncomingContent.Bytes(bytes), extension)

    /**
     * Keeps [bytes] for the editor's unsaved text, outside the library, under the name its `{image}` directive is to
     * name it by. Refused when it is too large or not a picture every platform can show.
     */
    suspend fun addDraftImage(bytes: ByteArray): ImageIntake

    /**
     * Keeps [bytes], a file to attach to a song, for the editor's unsaved text, outside the library, under the name its
     * attachment line is to name it by: its content and [extension], the one it arrived with, lowercased. Nothing is
     * read from its bytes; refused only where it is larger than `ImportLimits.MAX_ATTACHMENT_FILE_SIZE` or the extension
     * is not among `LibraryFiles.ATTACHMENT_EXTENSIONS`.
     */
    suspend fun addDraftAttachment(bytes: ByteArray, extension: String): ImageIntake

    /**
     * The names the editor's open text names, held from the library's pruning (and the draft's) until the editor
     * reports another set; an empty set when it closes.
     */
    fun holdEditorImages(names: Set<String>)

    /**
     * The draft files an open Attachments sheet picked and has not saved yet, held from every tidying of the draft shelf
     * ([clearDraftImages] included, which an editor closing elsewhere calls) until the sheet reports another set; an empty
     * set once no sheet is open. Each call replaces the last, and it returns once the hold is in place. The app's first call,
     * made as it starts, is what the launch's tidying waits for.
     */
    suspend fun holdPickedAttachments(names: Set<String>)

    /**
     * Deletes the draft's pictures, once its text is saved (what it named moved into the library) or discarded, all but
     * the ones an Attachments sheet holds ([holdPickedAttachments]), the library files an editor named that were pruned,
     * kept until the process ends for a line pasted into another song, and the ones a deleted song names
     * ([RecentlyDeletedRepository.heldFileNames]), which wait there for as long as it can be brought back: bringing it back
     * saves the song as an editor's text is saved, which takes them from there.
     */
    suspend fun clearDraftImages()

    /**
     * Holds [names], which a text brought back into the editor's keeping names, as if an editor had them open: for the deletion
     * that held them until then to be let go of, before the editor says what it holds ([holdEditorImages]).
     */
    suspend fun holdTakenBackFiles(names: Set<String>)

    /**
     * Deletes the files that waited outside the library for a deleted song alone, once it can no longer be brought back or
     * is back. What another deleted song, the editor, its draft, or an Attachments sheet names stays, and so does
     * everything while any of them cannot say.
     */
    suspend fun releaseDeletedFiles()

    /**
     * Runs [block] with the pruning held off, so that pictures it stores are not deleted before the songs naming them are
     * written: what an import, a Save, and the missing-picture placeholder's Add do.
     */
    suspend fun <T> withImagesKept(block: suspend (LibraryImageWriter) -> T): T

    /**
     * Runs [block] with the pruning held off without taking [withImagesKept]'s lock, and prunes once after it where a
     * prune was asked for meanwhile: what a sync run does, whose downloads write pictures before the songs naming them (in
     * parallel, in any order, the songs read only by refreshes that lag the files), which no lock around one write can
     * pair. The block must end with the songs it wrote read, so that the prune after it sees them.
     */
    suspend fun <T> withPruningHeld(block: suspend () -> T): T

    /** Told about pictures of the library or of the private notes sync wrote or deleted, or a rescan may find changed, which changes nothing but what is shown. */
    fun onLibraryImagesChanged()
}

/** The writes of the library's pictures, only ever made inside [ImageRepository.withImagesKept]. */
interface LibraryImageWriter {

    /**
     * Stores [content] in the library under its content name, refused as [ImageRepository.addDraftImage] refuses. A staged
     * file is moved in (`ImageLocalSource.moveStagedFile`), never written over a library file, and copied from where it
     * went by a later call naming it under another name. A staged file that is gone throws (`StagedFileMissingException`,
     * or the storage's failure where it went between the look and the move), having written nothing.
     */
    suspend fun addImage(content: IncomingContent): ImageIntake

    /** [addImage] of a picture in memory. */
    suspend fun addImage(bytes: ByteArray): ImageIntake = addImage(IncomingContent.Bytes(bytes))

    /**
     * Stores [content] in the library as an attachment, named and refused as [ImageRepository.addDraftAttachment] says,
     * a staged one moved in as [addImage] moves one.
     */
    suspend fun addAttachment(content: IncomingContent, extension: String): ImageIntake

    /** [addAttachment] of a file in memory. */
    suspend fun addAttachment(bytes: ByteArray, extension: String): ImageIntake = addAttachment(IncomingContent.Bytes(bytes), extension)

    /**
     * Moves the draft's pictures and attachments among [names] into the library, and answers the ones that had to take another name
     * there (a different picture having taken that one meanwhile), whose directives the caller rewrites before saving.
     * A name neither shelf holds is left alone: the song shows it as missing.
     */
    suspend fun moveDraftImages(names: Set<String>): Map<String, String>

    /**
     * The names the editor's open text names (or, until it reports, its stored draft's): kept by the pruning, and by sync,
     * which decides its deletions of pictures inside [ImageRepository.withImagesKept] and must keep these too.
     */
    val heldNames: Set<String>
}
