/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.testing.dropbox

import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.hashing.Sha256.toHex
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * An app folder of Dropbox in memory, as the provider sees it through its HTTP calls: files and folders by path, two
 * paths that differ only by case or Unicode form being one, a revision per write, the history of each path, a log of
 * changes that listings and cursors are positions in, batch deletions that go on by themselves, and public links. One
 * instance is one account's folder, shared by every device a test connects to it, each through a client of its own.
 *
 * What it answers was recorded from the service (2026-12-28), but for an expired cursor, an expired token, and a history
 * that has run out, which are as Dropbox documents them.
 *
 * The knobs are what Dropbox may do, and what the network may do on top: [answerInstead] for an error (a rate limit is
 * [FakeDropboxError.rateLimit]), [landsThenTimesOut] for a request that went through and whose answer never came,
 * [expireTokens], [expireCursors], [pageSize], [tellsFoldersWhole], [unrestorableRevisions], [refusedDeletions], [overlooksWrite],
 * [filesPerCheck], and [beforeRequest] for another device's write between any two requests of one call. The direct operations ([write],
 * [delete], [forgetDeletedFiles]) are that other device, or the user in Dropbox's own app, or Dropbox itself.
 */
class FakeDropbox {

    private val mutex = Mutex()

    /** What the folder holds, by [lowerPath]. */
    private val entries = mutableMapOf<String, FakeDropboxEntry>()

    /** What is gone from the folder, as it was when it went, by [lowerPath]. */
    private val deleted = mutableMapOf<String, FakeDropboxEntry>()

    /** Every version of each file, oldest first, by [lowerPath]. */
    private val revisions = mutableMapOf<String, MutableList<FakeDropboxEntry>>()

    /**
     * The number of each path's last change, in the order of those: Dropbox's cursors tell what became of a path, once,
     * however often it changed since.
     */
    private val changedAt = LinkedHashMap<String, Int>()
    private val lastChange = MutableStateFlow(0)
    private val links = mutableMapOf<String, FakeDropboxLink>()
    private var linksMade = 0

    /** The access tokens good now, each with the refresh token of its grant. */
    private val grants = mutableMapOf(FakeDropboxCredentials.ACCESS_TOKEN to FakeDropboxCredentials.REFRESH_TOKEN)
    private val refreshTokens = mutableSetOf(FakeDropboxCredentials.REFRESH_TOKEN)
    private val expiredTokens = mutableSetOf<String>()
    private var tokensIssued = 0
    private var oldestCursorEpoch = 0

    private val jobs = mutableMapOf<String, FakeDropboxDeletionJob>()

    /** The deletions of every job not carried out yet, oldest first: Dropbox writes to a folder one at a time. */
    private val pendingDeletions = ArrayDeque<Pair<FakeDropboxDeletionJob, Int>>()

    /** The most entries a listing's page holds. */
    var pageSize = Int.MAX_VALUE

    /** Whether a folder's deletion is told as one change, what it held left unsaid, as Dropbox's documentation allows. */
    var tellsFoldersWhole = false

    /** How many files are deleted from one look at a deletion job to the next, a second later (4–7 a second measured). */
    var filesPerCheck = 7

    /** Whether Dropbox refuses to delete the file at a path, in a batch. */
    var refusedDeletions: (path: String) -> Boolean = { false }

    /**
     * Whether a batch overlooks that the file at a path was written over once since the revision its deletion names, and
     * takes the newer version with it, its answer a success like any other. Dropbox does not check the revision and delete
     * as one step: a write a few tenths of a second before the deletion was lost so in up to half of the tries. The version
     * stays in the file's history.
     */
    var overlooksWrite: (path: String) -> Boolean = { false }

    /** Told of every file a batch deletion removed, with the request that started the batch. */
    var onBatchDeleted: (FakeDropboxRequest, FakeDropboxEntry) -> Unit = { _, _ -> }

    /** Revisions `files/restore` refuses, as it was seen to refuse the newest one of a deleted file now and then. */
    val unrestorableRevisions = mutableSetOf<String>()

    /** Requests applied, and then answered by a timeout rather than their answer. */
    var landsThenTimesOut: (FakeDropboxRequest) -> Boolean = { false }

    /** An error answered instead of applying the request, or null to apply it. */
    var answerInstead: (FakeDropboxRequest) -> FakeDropboxError? = { null }

    /** Runs before every request is applied, outside the lock, so that it may change the folder itself. */
    var beforeRequest: suspend (FakeDropboxRequest) -> Unit = {}

    /** Every request handled, in order. */
    val requests = mutableListOf<FakeDropboxRequest>()

    /** How many changes the folder has taken. */
    val changeCount get() = lastChange.value

    internal suspend fun <T> locked(block: FakeDropbox.() -> T) = mutex.withLock { block() }

    // Reading

    fun entry(path: String) = entries[lowerPath(path)]

    fun files() = entries.values.filter { !it.isFolder }

    /** The newest version of every file deleted since and not forgotten, which `files/restore` can bring back. */
    fun deletedFiles() = revisions.filterKeys { it !in entries }.values.map { it.last() }

    /** The versions of the file at [path], newest first. */
    fun revisionsOf(path: String) = revisions[lowerPath(path)].orEmpty().asReversed()

    /** The version [revision] of whatever file it is one of, deleted since or not. */
    internal fun version(revision: String) = revisions.values.firstNotNullOfOrNull { versions -> versions.firstOrNull { it.revision == revision } }

    fun linkOf(path: String) = links[lowerPath(path)]

    // Writing

    /**
     * An upload: the file as it is now, or null for a conflict. Bytes the file already has are never one and write
     * nothing, whatever [expectedRevision] is. Otherwise a file there is a conflict for an `add` ([expectedRevision]
     * null) and for another revision than its own, while one that is gone is written again whatever revision is expected.
     */
    fun upload(path: String, bytes: ByteArray, expectedRevision: String?): FakeDropboxEntry? {
        val current = entry(path)
        return when {
            current == null -> write(path, bytes)
            current.isFolder -> null
            current.bytes.contentEquals(bytes) -> current
            current.revision != expectedRevision -> null
            else -> write(path, bytes)
        }
    }

    /**
     * Writes the file at [path], and the folders above it where they are missing. The file takes the spelling of its name
     * in [path], composed, whatever it had before, while a folder keeps its own.
     */
    fun write(path: String, bytes: ByteArray): FakeDropboxEntry {
        val parent = path.substringBeforeLast('/')
        val file = FakeDropboxEntry(
            path = folder(parent) + "/" + path.substringAfterLast('/').normalizedToNfc(),
            revision = (REVISIONS_START + changeCount).toString(16).padStart(REVISION_LENGTH, '0'),
            bytes = bytes,
        )
        store(file)
        revisions.getOrPut(file.lowerPath) { mutableListOf() } += file
        return file
    }

    /** Deletes the file at [path], or the folder with everything in it, and the links with them: false where there is none. */
    fun delete(path: String): Boolean {
        val target = entry(path) ?: return false
        val held = entries.values.filter { it.lowerPath.startsWith(target.lowerPath + "/") }.sortedByDescending { it.lowerPath.length }
        (held + target).forEach { gone ->
            entries -= gone.lowerPath
            links -= gone.lowerPath
            deleted[gone.lowerPath] = gone
            if (gone === target || !tellsFoldersWhole) noteChange(gone.lowerPath)
        }
        return true
    }

    /** Puts the version [revision] of the file at [path] back as its newest one: null where it is none of that path's. */
    internal fun restore(path: String, revision: String): FakeDropboxEntry? =
        revisionsOf(path).firstOrNull { it.revision == revision && revision !in unrestorableRevisions }?.let { write(path, it.bytes!!) }

    /** Drops the history of every deleted file, as Dropbox does after 30 days. */
    fun forgetDeletedFiles() {
        revisions.keys.retainAll(entries.keys)
    }

    /** The public link of the file at [path], made now: null where it has one already, which it keeps while it exists. */
    internal fun createLink(path: String): FakeDropboxLink? {
        val lowerPath = lowerPath(path)
        if (lowerPath in links) return null
        return FakeDropboxLink(fileId = "file$linksMade", key = "key${linksMade++}").also { links[lowerPath] = it }
    }

    /** The spelling of the folder [path], made with those above it where it is missing. */
    private fun folder(path: String): String {
        if (path.isEmpty()) return ""
        entry(path)?.let { return it.path }
        val folder = FakeDropboxEntry(path = folder(path.substringBeforeLast('/')) + "/" + path.substringAfterLast('/').normalizedToNfc(), revision = null, bytes = null)
        return folder.also(::store).path
    }

    private fun store(entry: FakeDropboxEntry) {
        entries[entry.lowerPath] = entry
        deleted -= entry.lowerPath
        noteChange(entry.lowerPath)
    }

    private fun noteChange(lowerPath: String) {
        changedAt -= lowerPath
        changedAt[lowerPath] = changeCount + 1
        lastChange.value++
    }

    /** Whether [revision] is one Dropbox gave out: it answers any other as a malformed request, not as a conflict. */
    internal fun isRevision(revision: String) = revision.length == REVISION_LENGTH && revision.toLongOrNull(16)?.let { it - REVISIONS_START in 0..changeCount } == true

    // Batch deletions

    internal fun startDeletion(request: FakeDropboxRequest, deletions: List<FakeDropboxDeletion>): String {
        val job = FakeDropboxDeletionJob(request, deletions)
        val id = "job${jobs.size}"
        jobs[id] = job
        deletions.indices.forEach { pendingDeletions += job to it }
        return id
    }

    /**
     * What each of the job's deletions came to, once [filesPerCheck] more of all jobs' were carried out: null while it
     * is not done, or a refusal of [FakeDropboxError]'s form, "" for a file deleted.
     */
    internal fun checkDeletion(id: String): List<String>? {
        carryOutDeletions(filesPerCheck)
        return jobs.getValue(id).outcomes.takeIf { outcomes -> outcomes.none { it == null } }?.filterNotNull()
    }

    /** Carries out every deletion a batch still has to do, as Dropbox does whatever becomes of the device that asked. */
    fun finishDeletions() = carryOutDeletions(Int.MAX_VALUE)

    private fun carryOutDeletions(count: Int) = repeat(minOf(count, pendingDeletions.size)) {
        val (job, position) = pendingDeletions.removeFirst()
        val (path, expectedRevision) = job.deletions[position]
        val current = entry(path)
        job.outcomes[position] = when {
            current == null -> "path_lookup/not_found"
            refusedDeletions(path) -> "path_write/no_write_permission"
            expectedRevision != null && current.revision != expectedRevision && !(isWrittenOverOnce(path, expectedRevision) && overlooksWrite(path)) ->
                "path_write/conflict/file"
            else -> {
                delete(path)
                onBatchDeleted(job.request, current)
                ""
            }
        }
    }

    private fun isWrittenOverOnce(path: String, revision: String) = revisionsOf(path).getOrNull(1)?.revision == revision

    // The log of changes

    /**
     * The page after [cursor], or the first page of a listing where it is null. A listing is the log read from its start,
     * so what changes while its pages are read is on a later one, deletions of what the listing never named left out.
     */
    internal fun page(cursor: String?): FakeDropboxPage? {
        val (start, position) = if (cursor == null) changeCount to 0 else positionOf(cursor) ?: return null
        val changes = changedAt.filter { (path, change) -> change > position && (path in entries || change > start) }.entries.toList()
        val page = changes.take(pageSize)
        val hasMore = page.size < changes.size
        return FakeDropboxPage(
            entries = page.map { (path, _) -> entries[path]?.let { it to false } ?: (deleted.getValue(path) to true) },
            cursor = "cursor-$oldestCursorEpoch-$start-${if (hasMore) page.last().value else changeCount}",
            hasMore = hasMore,
        )
    }

    /** Makes every cursor given out so far one Dropbox no longer takes. */
    fun expireCursors() {
        oldestCursorEpoch++
    }

    /** Waits for a change after [cursor] for at most [timeoutMillis]: whether there was one, null for an expired cursor. */
    internal suspend fun awaitChange(cursor: String, timeoutMillis: Long): Boolean? {
        val (_, position) = positionOf(cursor) ?: return null
        return withTimeoutOrNull(timeoutMillis) { lastChange.first { it > position } } != null
    }

    /** Where the listing [cursor] is of began, and the last change it has seen: null once it has expired. */
    private fun positionOf(cursor: String): Pair<Int, Int>? {
        val (epoch, start, position) = requireNotNull(CURSOR.matchEntire(cursor)) { "Not a cursor of this folder: $cursor" }.destructured
        return if (epoch.toInt() < oldestCursorEpoch) null else start.toInt() to position.toInt()
    }

    // Tokens

    /** Makes every access token given out so far an expired one, which its refresh token renews. */
    fun expireTokens() {
        expiredTokens += grants.keys
        grants.clear()
    }

    /** What is wrong with the access token [token], or null where it is good. */
    internal fun refusalOf(token: String?) = when (token) {
        in grants -> null
        in expiredTokens -> "expired_access_token"
        else -> "invalid_access_token"
    }

    /** A new access token of [refreshToken]'s grant, or null for one that is not good, or no longer. */
    internal fun renew(refreshToken: String?) = refreshToken?.takeIf { it in refreshTokens }?.let { "access${++tokensIssued}".also { token -> grants[token] = refreshToken } }

    internal fun grant() = "refresh${++tokensIssued}".also { refreshTokens += it }

    /** Ends the grant behind [token], the other access tokens of it included. */
    internal fun revoke(token: String) {
        val refreshToken = grants.getValue(token)
        refreshTokens -= refreshToken
        grants.entries.removeAll { it.value == refreshToken }
    }

    private companion object {
        val CURSOR = Regex("""cursor-(\d+)-(\d+)-(\d+)""")

        /** Dropbox's revisions are hexadecimal, and growing. */
        const val REVISIONS_START = 0x1663b2d00000000L
        const val REVISION_LENGTH = 31
    }
}

/** How Dropbox compares paths: `path_lower`, composed. */
private fun lowerPath(path: String) = path.normalizedToNfc().lowercase()

/** A file of a [FakeDropbox], or a folder where [bytes] and [revision] are null, at [path] as it is spelled there. */
class FakeDropboxEntry(val path: String, val revision: String?, val bytes: ByteArray?) {

    val name = path.substringAfterLast('/')
    val lowerPath = lowerPath(path)
    val isFolder get() = bytes == null

    /** SHA-256 of the SHA-256 of every 4 MB block, computed once per version: every listing answers it for every file. */
    val contentHash by lazy {
        val blocks = bytes!!.indices.step(BLOCK_SIZE).map { start -> Sha256.hash(bytes.copyOfRange(start, minOf(start + BLOCK_SIZE, bytes.size))) }
        Sha256.hash(blocks.fold(ByteArray(0)) { hashes, hash -> hashes + hash }).toHex()
    }

    private companion object {
        const val BLOCK_SIZE = 4 * 1024 * 1024
    }
}

/** A public link to a file: the two parts its address, and a download through it, go by. */
class FakeDropboxLink(val fileId: String, val key: String)

/** A request as [FakeDropbox] read it, what its knobs are asked about: the [call] (`files/upload`) and its [argument]. */
class FakeDropboxRequest(val call: String, val argument: JsonObject, val parameters: Map<String, String>) {

    val path get() = text("path")

    /** Whether it changes the folder, a look at a batch deletion included, which goes on until the next one. */
    val isWrite get() = call in WRITES

    internal fun text(name: String) = (argument[name] as? JsonPrimitive)?.contentOrNull

    private companion object {
        val WRITES = setOf("files/upload", "files/delete_v2", "files/delete_batch", "files/delete_batch/check", "files/restore", "sharing/create_shared_link_with_settings")
    }
}

/**
 * An error answer in Dropbox's shape, whose [summary] (`path/not_found`) spells out the tags of its tagged union.
 * [retryAfterSeconds] is the wait a 429 asks for.
 */
class FakeDropboxError(val status: Int, val summary: String, val retryAfterSeconds: Int? = null) {

    companion object {
        /** What most of a burst of uploads into one folder is answered: 21 of 32 sent sixteen at a time. */
        fun rateLimit(seconds: Int = 1) = FakeDropboxError(status = 429, summary = "too_many_write_operations", retryAfterSeconds = seconds)
    }
}

internal data class FakeDropboxDeletion(val path: String, val expectedRevision: String?)

/** A `delete_batch` job: what each deletion came to, null until it is carried out. */
internal class FakeDropboxDeletionJob(val request: FakeDropboxRequest, val deletions: List<FakeDropboxDeletion>) {
    val outcomes = arrayOfNulls<String>(deletions.size).toMutableList()
}

/** A page of a listing or of the changes since a cursor: each entry, and whether it is the deletion of it. */
internal class FakeDropboxPage(val entries: List<Pair<FakeDropboxEntry, Boolean>>, val cursor: String, val hasMore: Boolean)
