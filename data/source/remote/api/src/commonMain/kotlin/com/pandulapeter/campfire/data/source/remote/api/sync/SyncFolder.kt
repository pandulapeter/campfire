/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.api.sync

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteChanges
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDocument
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteListing
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.api.sync.model.SharedLinkResult

/**
 * The files half of a [SyncProvider]: one cloud folder, flat, addressed by (collection, name) - exactly the shape the
 * library itself has, and everything a run reads and writes. A provider is built with the library's collections, a
 * folder each named by its id, and the size limit of the folder's own documents.
 *
 * The rules that keep a second provider cheap, all of them load bearing:
 * - Revisions and cursors are opaque strings. The engine stores them and hands them back, and never parses one.
 * - Names are unique. A service that allows two files with the same name in a folder (Drive does) has to resolve
 *   that inside its own [list], before the engine ever sees it.
 * - Names are resolved ignoring case and Unicode form, by `LibraryFiles.identityKey`: a request for `song.cho` reaches
 *   the file listed as `Song.cho`, and leaves it under that spelling. The engine addresses a remote file by the local
 *   spelling of its name wherever the two differ only so, since two keys to its planner would be one file to a service
 *   like Dropbox. A service with exact names does this through its own name to id map, built in [list].
 * - [delete] may be a move to a trash rather than a destruction, and the engine does not care which.
 * - Nothing here throws for an expired token: refreshing is the provider's own business, and only an authorization
 *   that cannot be repaired surfaces, as [SyncAuthorizationException].
 * - An account that is out of space says so with [SyncRemoteStorageFullException], from the uploads only. It ends the
 *   run; any other refusal is one file's problem.
 */
interface SyncFolder {

    val id: SyncProviderId

    /**
     * Everything in the remote library folder.
     *
     * Every run lists the whole folder rather than asking what changed. For a library of songs that is one request,
     * and it is right even when a previous run was interrupted half way - which a delta would not be. The cursor the
     * listing carries is only for [awaitChanges] and [changesSince]. Whatever else the user
     * keeps in the folder may be listed too. The engine leaves out what [SyncCollection.matches] does not recognise
     * and refuses to download what is over its collection's limit, so a provider does neither.
     *
     * A listing is whole, and never older than what this device last read or wrote through the folder: the engine
     * reads a file missing from it as a deletion, and one it still names as there. A service that cannot promise the
     * first answers [stillHolds], which the engine asks before acting on an absence here.
     */
    suspend fun list(): RemoteListing

    /**
     * Waits until something in the folder changes after [cursor] (a [RemoteListing.cursor] or a [RemoteChanges.cursor])
     * and answers true, or answers false once the service has waited for a few minutes without one, for the caller to
     * ask again. Made while the app is in front only, so that another device's change reaches this one without a
     * request every few seconds: the service holds the one request open, and nothing is sent while nothing changes.
     *
     * A wait the service asks for before the next one is waited here, before answering. A cursor the service no longer
     * accepts answers true: what changed since is unknown, and [changesSince] says so by throwing. Throws
     * [SyncNetworkException] for a service that cannot be reached, or a wait that ended without an answer (a connection
     * closed or timed out while the service held it). Only called with a cursor the provider handed out.
     */
    suspend fun awaitChanges(cursor: String): Boolean

    /**
     * What changed in the folder after [cursor], this device's own writes included, and the cursor to carry on from.
     * Only library files and the folder's own documents are reported, by the same rules as [list] and
     * [downloadDocument]. Throws [SyncNetworkException] for a service that cannot be reached, and anything else for a
     * cursor it no longer accepts, after which only a new [list] gives a cursor to go on with.
     */
    suspend fun changesSince(cursor: String): RemoteChanges

    /**
     * The file as it is now, with the revision of what was fetched rather than the one [list] named: another device may
     * have written the file again in between, and the engine records the revision of the content it actually holds.
     * The bytes are the whole file as the service holds it: a transfer that cannot be shown to be whole is a failure
     * of this download, thrown, never a shorter file. A file over [maxSize], whatever [list] said of its size, is that
     * file's failure too, refused before its body is read where the service says its size first and never held whole
     * where it does not: the caller holds the file in memory, and its limit depends on what the file is.
     */
    suspend fun download(kind: SyncCollection, name: String, maxSize: Long): RemoteDocument

    /**
     * The hash of [bytes] in the same format as [RemoteFile.contentHash], or null where the provider offers none.
     *
     * Every service hashes differently - Dropbox over 4 MB blocks, Drive with plain SHA-256 - so the comparison has to happen
     * inside the provider. It only ever saves a transfer: two sides that hash the same are already in step, and a
     * provider that answers null simply transfers the file.
     */
    fun contentHashOf(bytes: ByteArray): String?

    /**
     * Creates or replaces a remote file. [expectedRevision] is the revision the caller last saw: the write must not
     * go through if the remote file has moved on since, and must report [RemoteWriteResult.Conflict] instead. Null
     * means the caller believes there is no such file yet, and a file that does exist is likewise a conflict.
     *
     * Throws [SyncNetworkException] whenever it cannot tell whether the write went through. Any other exception means
     * it did not: the engine takes back work it did in preparation for the write on the strength of that.
     */
    suspend fun upload(
        kind: SyncCollection,
        name: String,
        bytes: ByteArray,
        expectedRevision: String?,
    ): RemoteWriteResult

    /**
     * Deletes every file in [deletions], as one operation where the service has one, and answers the ones it could not
     * delete, each with the reason. A file that is already gone counts as deleted, since that is the outcome the caller
     * wanted, and so does one whose revision is no longer the expected one: it is left where it is, and the next run
     * sees it as a file that changed rather than one to destroy.
     *
     * An edit that lands just before the deletion must outlive it: a service that may delete a newer version than the one
     * expected looks for it once this device's own deletions are made, and puts it back.
     *
     * All of a run's deletions come in one call on purpose. Another device that lists the folder while they are
     * under way sees some of the files gone and some still there, and the share it sees gone is what decides whether
     * it asks before following - so the shorter that stretch is, the less of a large deletion can reach a device
     * without its question. Use the service's bulk call where it has one, even one that is not atomic; without one,
     * delete one file after the other as fast as the service allows.
     *
     * Throws what the other calls throw for a run that cannot go on; one file's refusal is an entry in the answer.
     *
     * [onFinished] is told, as they finish, how many more of [deletions] are settled (deleted, counted as deleted, or
     * refused), each once, all of them by the time the answer comes: a large deletion takes minutes, and the person
     * watching sees its count move with it. A service whose bulk call answers only when it ends tells it per part it
     * sends. It reports progress only; what happened to each file is the answer's.
     */
    suspend fun delete(
        deletions: List<RemoteDeletion>,
        onFinished: suspend (count: Int) -> Unit = {},
    ): Map<RemoteDeletion, String>

    /**
     * Brings back, from the service's own history of deleted files, the last content the folder held under this name,
     * and answers whether the folder holds the name now. False where it holds no such content: a name never written,
     * a history past what the service keeps, a service that keeps none, or one the connection may not read. A refusal is
     * an answer, never a failure; only what ends a run elsewhere ([SyncNetworkException], [SyncAuthorizationException])
     * is thrown.
     *
     * The content may be any earlier version: the caller checks what it downloads afterwards, as it checks any file.
     * Called for library files a song names that no side holds and the last run did not know: deleted by a device once
     * none of its songs named them, then named again by a song that a version knowing nothing of them edited back.
     */
    suspend fun restoreDeleted(kind: SyncCollection, name: String): Boolean

    /**
     * Which of [files] the folder holds now, with the revision each is at now, asked of each file rather than read from
     * a listing: the engine asks before it deletes here a file the last [list] left out, each with the revision this
     * device last knew of it, and keeps any file answered until a later listing settles it. A file answered is in the
     * folder now, in that revision or a later one (for a service whose edits make new files, in the file that replaced
     * it); one not answered is gone, as far as the service can tell. The revision tells a file a listing named from an
     * older version of it, which the listing showed though it had been edited since.
     *
     * A service whose listings are whole, as [list] asks, answers none without a request, as this default does. One whose
     * listings may leave a file out (an eventually consistent search, a paging fault) must answer, or a run that lists
     * wrongly deletes the file here, and one killed before its index is saved then deletes the folder's copy too, as this
     * device's own deletion; it says so with [confirmsAbsences]. Throws what the other calls throw.
     *
     * [onAnswered] is told, as they are answered, how many more of [files] are, each once: a library folder lost asks
     * about every file of the library, minutes of requests on a service that answers one file at a time.
     */
    suspend fun stillHolds(
        files: List<RemoteDeletion>,
        onAnswered: suspend (count: Int) -> Unit = {},
    ): Map<RemoteDeletion, String> = emptyMap()

    /**
     * Whether [stillHolds] answers truthfully, which a service whose listings may be wrong must. The engine then also
     * asks it about a file a listing names, where a listing older than the folder could still show one, or a version of one,
     * another device deleted or edited; one whose listings are whole is asked about nothing it lists, since its answer
     * would be none.
     */
    val confirmsAbsences: Boolean get() = false

    // Documents

    /**
     * A document of the folder's own, outside the two library folders and so never in [list], or null where there is
     * none. Unlike a library file it is asked for by name alone and comes back with its revision, since it is read
     * once per run rather than listed and compared. Throws [SyncDocumentTooLargeException] with the document's revision
     * for one over the provider's download limit, refused before its body is read.
     */
    suspend fun downloadDocument(name: String): RemoteDocument?

    /**
     * Writes a document of the folder's own, with the same rules as [upload]: a document that has moved on from
     * [expectedRevision], or that exists although [expectedRevision] is null, is a [RemoteWriteResult.Conflict].
     */
    suspend fun uploadDocument(
        name: String,
        bytes: ByteArray,
        expectedRevision: String?,
    ): RemoteWriteResult

    // Shared copies

    /**
     * Writes the shared copy named [shareId], a zip anyone with its link can download, with the same rules as
     * [upload]. Shared copies live apart from the library and the documents: [list] reports them only in
     * [RemoteListing.sharedFiles], and [changesSince] never reports them, so that rebuilding one never starts a run
     * anywhere. [shareId] is a plain name, letters, digits, `-`, and `_` only, and anything else is refused with an
     * [IllegalArgumentException] before a request.
     */
    suspend fun uploadSharedFile(
        shareId: String,
        bytes: ByteArray,
        expectedRevision: String?,
    ): RemoteWriteResult

    /**
     * A public link to the shared copy [shareId], made now or, where the copy already has one, the one it has: a copy
     * has one link for as long as it is shared, and overwriting it with [uploadSharedFile] keeps that link. Throws
     * [SyncScopeMissingException] where the connection was made before sharing was asked for, and what the other calls
     * throw for a service that cannot be reached or refuses the credentials.
     */
    suspend fun createSharedLink(shareId: String): SharedLinkResult

    /**
     * Deletes the shared copy [shareId], which ends its link for good: a copy uploaded again under the same id is not
     * served by the old link. A copy that is already gone counts as deleted. [linkParts] are those [createSharedLink]
     * answered for it, as the caller stored them (empty where it knows none): a service that addresses a copy by an id
     * deletes by it too, as [hasSharedFile] asks by it, since a copy no listing shows yet must not keep serving its link
     * once its share is stopped.
     */
    suspend fun deleteSharedFile(shareId: String, linkParts: List<String>)

    /**
     * Whether the shared copy [shareId] is in the folder now, asked of the copy alone rather than read from a listing:
     * a copy missing from a listing marks its share dead for good, which a listing that left it out by mistake must not
     * do. [linkParts] are those [createSharedLink] answered for it, as the caller stored them (empty where it knows
     * none): a service that addresses a copy by an id may ask by it, which no listing can hide. A service whose listings
     * are always whole may answer from a fresh [list], as this default does. Throws what the other calls throw.
     */
    suspend fun hasSharedFile(shareId: String, linkParts: List<String>): Boolean = list().sharedFiles.any { it.shareId == shareId }
}
