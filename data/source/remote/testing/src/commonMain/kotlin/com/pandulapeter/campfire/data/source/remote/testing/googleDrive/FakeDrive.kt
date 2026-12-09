/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.testing.googleDrive

import com.pandulapeter.campfire.data.model.hashing.Sha256
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration

/**
 * Google Drive in memory, as the provider sees it through [handle]: files with ids, parents, and names that repeat,
 * head revisions that move with content only, SHA-256 checksums, a trash, `appProperties`, generated ids whose second
 * use is a 409, a change feed, and public permissions. One instance is one account's Drive, shared by every device a
 * test connects to it, each through a client of its own.
 *
 * The knobs are what Drive may do, as measured (S6) or documented, and what the network may do on top:
 * [listingLag] and [hiddenFromListings] for a listing that is older than the folder or leaves a file out,
 * [trashListingLag] for one that still shows a file trashed moments ago,
 * [missedBySearch] for a folder search that lags, [landsThenTimesOut] for a request that went through and whose answer
 * never came, [answerInstead] for an error, and [beforeRequest] for another device's write between any two requests of
 * one call. The direct operations ([create], [update], [delete], [emptyTrash]) are that other device, or the user in
 * Drive's own app, or Drive itself.
 */
class FakeDrive {

    private val mutex = Mutex()
    private val files = LinkedHashMap<String, FakeDriveFile>()

    /**
     * The last [MAXIMUM_LAG] writes, each as the file it changed was before it (null for one it made), so that a lagging
     * listing rebuilds the folder as it was by undoing them rather than every write keeping a copy of the whole folder.
     */
    private val undo = ArrayDeque<Pair<String, FakeDriveFile?>>()
    private val changes = mutableListOf<String>()
    private var clock = 0L
    private var nextId = 0
    private val generatedIds = mutableSetOf<String>()
    private val spentIds = mutableSetOf<String>()

    /**
     * Per file trashed within the last [MAXIMUM_LAG] writes and not taken back out, oldest first: how many writes there
     * were once its trash was made, and the file before it.
     */
    private val trashes = LinkedHashMap<String, Pair<Int, FakeDriveFile>>()

    /** Listings answer the folder as it was this many writes ago, at most [MAXIMUM_LAG]. */
    var listingLag = 0

    /**
     * A file trashed within this many writes (at most [MAXIMUM_LAG]) is still listed by `trashed = false` listings, as S6
     * measured after 149 of 200 trashes, showing what [staleTrashShows] says. On top of [listingLag], whose whole-folder snapshot it does not
     * need: the rest of the listing is current.
     */
    var trashListingLag = 0

    /** What a listing shows of a file it still lists after its trash, see [trashListingLag]. */
    var staleTrashShows = StaleTrash.CURRENT

    /**
     * How far Drive's clock is past its start, one millisecond a write aside: a test advances it to make what is created
     * next a day newer than what is there. At most three weeks.
     */
    var elapsed: Duration = Duration.ZERO

    /** The scopes the token endpoint says a code was granted, space separated: the user may untick the one asked for. */
    var grantedScope = "https://www.googleapis.com/auth/drive.file"

    /** Access tokens Drive answers 401 to, as it does an expired one. */
    val refusedTokens = mutableSetOf<String>()

    /** The forms sent to the token endpoint, decoded, in order: an exchange's or a renewal's parameters. */
    val tokenRequests = mutableListOf<Map<String, String>>()

    /** Files no listing shows, however current. */
    val hiddenFromListings = mutableSetOf<String>()

    /** Folders the `appProperties` search does not find. */
    val missedBySearch = mutableSetOf<String>()

    /** Files Drive has no checksum for. */
    val withoutChecksum = mutableSetOf<String>()

    /** Listing pages flagged `incompleteSearch`. */
    var isListingIncomplete = false

    /** Requests applied, and then answered by a timeout rather than their answer. */
    var landsThenTimesOut: (FakeDriveRequest) -> Boolean = { false }

    /** An error answered instead of applying the request, or null to apply it. */
    var answerInstead: (FakeDriveRequest) -> FakeDriveError? = { null }

    /** Runs before every request is applied, outside the lock, so that it may change the Drive itself. */
    var beforeRequest: suspend (FakeDriveRequest) -> Unit = {}

    /** Resumable uploads started, by session id. */
    val uploadSessions = mutableMapOf<String, FakeDriveUploadSession>()

    /** Every request handled, in order. */
    val requests = mutableListOf<FakeDriveRequest>()

    suspend fun <T> locked(block: FakeDrive.() -> T) = mutex.withLock { block() }

    // Reading

    fun file(id: String) = files[id]

    fun allFiles() = files.values.toList()

    /** The live children of [parentId], as a listing answers them now or with its knobs, see [listingLag]. */
    fun listedChildren(parentId: String, trashed: Boolean): List<FakeDriveFile> {
        val state = if (listingLag > 0) stateBefore(listingLag) else files
        val listed = state.values.filter { parentId in it.parents && it.trashed == trashed && it.id !in hiddenFromListings }
        if (trashed || trashListingLag == 0) return listed
        val listedIds = listed.mapTo(hashSetOf()) { it.id }
        val stale = trashes.filter { (id, trash) -> changes.size - trash.first < trashListingLag && id !in listedIds && id !in hiddenFromListings }
            .mapNotNull { (id, trash) ->
                when (staleTrashShows) {
                    StaleTrash.CURRENT -> files[id]
                    StaleTrash.BEFORE_TRASH -> trash.second
                }?.takeIf { parentId in it.parents }
            }
        return listed + stale
    }

    fun foldersMarked(value: String) = files.values.filter {
        it.isFolder && !it.trashed && it.appProperties[CAMPFIRE_MARK] == value && it.id !in missedBySearch
    }

    /** The live files named [name] under [parentId], whatever any knob says. */
    fun liveNamed(parentId: String, name: String) = files.values.filter { parentId in it.parents && !it.trashed && it.name == name }

    fun changesFrom(token: Int) = changes.drop(token).map { id -> id to files[id] }

    val startPageToken get() = changes.size

    fun generateIds(count: Int) = List(count) { "gen" + (nextId++).toString().padStart(25, '0') }.also(generatedIds::addAll)

    // Writing

    /** A new file, or null where [id] is in use (Drive's 409). Its own trash flag is false, whatever its parent's. */
    fun create(
        name: String,
        parentId: String?,
        bytes: ByteArray?,
        mimeType: String = if (bytes == null) FOLDER_MIME_TYPE else "text/plain",
        appProperties: Map<String, String> = emptyMap(),
        id: String? = null,
    ): FakeDriveFile? {
        val fileId = id ?: ("file" + (nextId++).toString().padStart(24, '0'))
        if (fileId in files) return null
        clock++
        val file = FakeDriveFile(
            id = fileId,
            name = name,
            mimeType = mimeType,
            parents = listOfNotNull(parentId),
            trashed = false,
            bytes = bytes,
            headRevisionId = bytes?.let { "head$clock" },
            createdTime = timeOf(clock + elapsed.inWholeMilliseconds),
            appProperties = appProperties,
        )
        write(file)
        return file
    }

    /**
     * Changes a file: its name, trash flag, `appProperties` (merged, a null value removing the key), parent, or content.
     * Trashing a folder trashes what it holds, and taking it back out takes back everything it holds, also what was
     * trashed on its own before the folder was, as Drive does (measured 2026-12-08). A file has one parent: [addParents]
     * moves it, whatever [removeParents] names (measured 2026-12-09), so it is never in two folders at once.
     */
    fun update(
        id: String,
        name: String? = null,
        trashed: Boolean? = null,
        appProperties: Map<String, String?> = emptyMap(),
        addParents: List<String> = emptyList(),
        removeParents: List<String> = emptyList(),
        bytes: ByteArray? = null,
    ): FakeDriveFile? {
        val current = files[id] ?: return null
        clock++
        val updated = current.copy(
            name = name ?: current.name,
            trashed = trashed ?: current.trashed,
            appProperties = (current.appProperties + appProperties).mapNotNull { (key, value) -> value?.let { key to it } }.toMap(),
            parents = addParents.ifEmpty { current.parents - removeParents.toSet() }.also { check(it.size <= 1) { "A Drive file has one parent." } },
            bytes = bytes ?: current.bytes,
            headRevisionId = if (bytes != null) "head$clock" else current.headRevisionId,
        )
        write(updated)
        if (updated.isFolder && trashed != null && trashed != current.trashed) {
            descendantsOf(id).forEach { child ->
                when {
                    trashed && !child.trashed -> write(child.copy(trashed = true))
                    !trashed && child.trashed -> write(child.copy(trashed = false))
                }
            }
        }
        return updated
    }

    /**
     * Deletes for good, a folder with everything it holds, as Drive does (measured 2026-12-09): false where there was no
     * such file. Its id is spent: a create naming it is refused with a 400, never a 409 (measured too).
     */
    fun delete(id: String): Boolean {
        if (id !in files) return false
        (descendantsOf(id).map { it.id } + id).forEach { gone ->
            val before = files.remove(gone) ?: return@forEach
            trashes.remove(gone)
            spentIds += gone
            changes += gone
            remember(gone, before)
        }
        return true
    }

    internal fun isSpent(id: String) = id in spentIds

    /** Spends every id generated and not used yet, which Drive refuses with a 400 from then on, as it does a deleted file's. */
    fun spendGeneratedIds() {
        spentIds += generatedIds - files.keys
    }

    /** Deletes every trashed file for good, as Drive does with what has been in the trash for 30 days. */
    fun emptyTrash() = files.values.filter { it.trashed }.forEach { delete(it.id) }

    fun share(id: String) = files[id]?.let { write(it.copy(isPublic = true)) } != null

    private fun write(file: FakeDriveFile) {
        val before = files[file.id]
        files[file.id] = file
        changes += file.id
        when {
            !file.trashed -> trashes.remove(file.id)
            before != null && !before.trashed -> trashes[file.id] = changes.size to before
        }
        remember(file.id, before)
    }

    private fun remember(id: String, before: FakeDriveFile?) {
        undo += id to before
        if (undo.size > MAXIMUM_LAG) undo.removeFirst()
        while (trashes.values.firstOrNull()?.let { changes.size - it.first >= MAXIMUM_LAG } == true) trashes.remove(trashes.keys.first())
    }

    /** The folder as it was [writes] writes ago, or as it was before the oldest write remembered where that is further. */
    private fun stateBefore(writes: Int): Map<String, FakeDriveFile> {
        val state = LinkedHashMap(files)
        undo.takeLast(writes).asReversed().forEach { (id, before) -> if (before == null) state.remove(id) else state[id] = before }
        return state
    }

    private fun descendantsOf(id: String): List<FakeDriveFile> = files.values.filter { id in it.parents }.flatMap { listOf(it) + descendantsOf(it.id) }

    /** RFC 3339 in UTC with milliseconds, as Drive writes it, [millis] after the start of 2026-12-07. */
    private fun timeOf(millis: Long): String {
        val seconds = millis / 1000
        val day = 7 + seconds / 86_400
        check(day <= 31) { "FakeDrive's clock stays in December." }
        fun Long.padded(length: Int) = toString().padStart(length, '0')
        return "2026-12-${day.padded(2)}T${(seconds / 3600 % 24).padded(2)}:${(seconds / 60 % 60).padded(2)}:${(seconds % 60).padded(2)}.${(millis % 1000).padded(3)}Z"
    }

    companion object {
        const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
        const val CAMPFIRE_MARK = "campfire"
        const val MAXIMUM_LAG = 64
    }
}

/** What a [FakeDrive] listing shows of a file trashed moments ago, see [FakeDrive.trashListingLag]. */
enum class StaleTrash {

    /** The file as it is now: `trashed`, and `supersededBy` where its trash set it. */
    CURRENT,

    /** The file as it was before its trash, indistinguishable from a live one. */
    BEFORE_TRASH,
}

/** One file of a [FakeDrive]: a folder where [bytes] is null. */
data class FakeDriveFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val parents: List<String>,
    val trashed: Boolean,
    val bytes: ByteArray?,
    val headRevisionId: String?,
    val createdTime: String,
    val appProperties: Map<String, String>,
    val isPublic: Boolean = false,
) {
    val isFolder get() = bytes == null

    /** Computed once per version: every listing answers it for every file it lists. */
    val sha256 by lazy { bytes?.let(Sha256::hashToHex) }
}

/**
 * A resumable upload as it was started: the file it updates (null for a new one), the metadata, and the `fields` its
 * answer is to carry, which Drive takes from the request that starts the session.
 */
data class FakeDriveUploadSession(
    val fileId: String?,
    val metadata: kotlinx.serialization.json.JsonObject,
    val fields: String?,
)

/** A request as [FakeDrive] read it: what its knobs are asked about. */
data class FakeDriveRequest(
    val method: String,
    val path: String,
    val parameters: Map<String, String>,
    val fileId: String?,
)

/** An error answer in Drive's shape: `{"error":{"code":…,"errors":[{"reason":…}]}}`. */
data class FakeDriveError(val status: Int, val reason: String)
