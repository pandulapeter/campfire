/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.dropbox

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteAuthorizationRequest
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteAuthorizationResponse
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteListing
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.source.remote.implementation.auth.OAuthTokens
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsDocument
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsStore
import com.pandulapeter.campfire.data.source.remote.implementation.crypto.Pkce
import com.pandulapeter.campfire.data.source.remote.implementation.network.BrowserCallTimeout
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import com.pandulapeter.campfire.data.source.remote.implementation.network.SyncHttpTransport
import com.pandulapeter.campfire.data.source.remote.implementation.network.exponentialBackoffSeconds
import com.pandulapeter.campfire.data.source.remote.implementation.network.toAsciiJsonString
import com.pandulapeter.campfire.data.source.remote.implementation.network.urlEncode
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Dropbox, seen through [SyncProvider].
 *
 * The app is registered for the "app folder" permission, so everything here addresses paths inside
 * `Apps/Campfire Sync` and the rest of the user's Dropbox is not merely off limits - it is invisible. That folder is
 * a real one the user can open, which is the same promise the local library makes: plain files, in a place they can
 * look at, in a format that is not Campfire's to own.
 *
 * Authorization is OAuth 2.0 with PKCE and no client secret, which is what lets this work with no server of
 * Campfire's own anywhere in the picture.
 */
internal class DropboxSyncProvider(
    private val httpClientHolder: HttpClientHolder,
    private val credentialsStore: SyncCredentialsStore,
    configuration: DropboxConfiguration,
    private val logger: Logger,
) : SyncProvider {

    private val appKey = configuration.appKey

    private val collections = configuration.collections

    override val id = SyncProviderId.DROPBOX

    override val redirect = configuration.redirect

    private val tokens = OAuthTokens(
        httpClientHolder = httpClientHolder,
        credentialsStore = credentialsStore,
        providerId = id,
        tokenUrl = TOKEN_URL,
        clientId = appKey,
        clientSecret = null,
        errors = DropboxErrors,
    )

    private val requests = DropboxTransport(
        httpClientHolder = httpClientHolder,
        http = SyncHttpTransport(tokens = tokens, errors = DropboxErrors),
    )

    private val changeFeed = DropboxChangeFeed(httpClientHolder = httpClientHolder, requests = requests, collections = collections, logger = logger)

    private val sharing = DropboxSharing(requests = requests, logger = logger)

    private val downloads = DropboxDownloads(httpClientHolder = httpClientHolder, requests = requests, maxDocumentSize = configuration.maxDocumentSize)

    private val deletedFiles = DropboxDeletedFiles(requests = requests, downloads = downloads, logger = logger)

    override suspend fun isConnected() = credentialsStore.load()?.takeIf { it.providerId == id.id }?.refreshToken?.isNotEmpty() == true

    // Authorization

    override fun buildAuthorizationRequest(redirectUri: String?): RemoteAuthorizationRequest {
        val verifier = Pkce.createVerifier()
        val state = Pkce.createState()
        val url = buildString {
            append("$AUTHORIZE_URL?client_id=${appKey.urlEncode()}")
            append("&response_type=code")
            append("&code_challenge=${Pkce.createChallenge(verifier).urlEncode()}")
            append("&code_challenge_method=S256")
            // Without this the token expires in four hours and there is no way to renew it without asking again.
            append("&token_access_type=offline")
            append("&state=${state.urlEncode()}")
            if (redirectUri != null) {
                append("&redirect_uri=${redirectUri.urlEncode()}")
            }
        }
        return RemoteAuthorizationRequest(authorizationUrl = url, redirectUri = redirectUri, state = state, verifier = verifier)
    }

    override suspend fun completeAuthorization(
        response: RemoteAuthorizationResponse,
        verifier: String,
        redirectUri: String?,
    ): SyncAccount {
        val token = tokens.exchange(
            buildString {
                append("grant_type=authorization_code")
                append("&code=${response.code.urlEncode()}")
                append("&client_id=${appKey.urlEncode()}")
                append("&code_verifier=${verifier.urlEncode()}")
                if (redirectUri != null) {
                    append("&redirect_uri=${redirectUri.urlEncode()}")
                }
            }
        )
        val refreshToken = token.refreshToken
            ?: throw SyncAuthorizationException("Dropbox did not return a refresh token.")
        credentialsStore.save(
            SyncCredentialsDocument(
                providerId = id.id,
                accessToken = token.accessToken,
                refreshToken = refreshToken,
                expiresAt = tokens.expiryOf(token.expiresInSeconds),
                accountId = token.accountId,
            )
        )
        // Written a second time with the name on it, so that a failure to read the account still leaves a usable
        // connection rather than tokens nobody can put a face to.
        return loadAccount() ?: SyncAccount(providerId = id, id = token.accountId, displayName = token.accountId, email = null)
    }

    override suspend fun forgetStoredCredentials() {
        credentialsStore.forget(id)
    }

    override suspend fun disconnect(): (suspend () -> Unit)? {
        // Captured and forgotten in one step, so that no renewal can land between the read and the forget and store
        // the connection again.
        val credentials = credentialsStore.forget(id) ?: return null
        return { revoke(credentials) }
    }

    /**
     * Tells Dropbox to drop the grant behind [credentials], which are no longer stored. Dropbox revokes it through a
     * valid access token, and a stored one is expired after four idle hours, so it is renewed first if needed - from
     * the captured refresh token, and never written back: a renewal stored now would bring the connection back, or
     * overwrite the credentials of an account connected in the meantime. Best effort: a token that cannot be revoked
     * simply expires.
     */
    private suspend fun revoke(credentials: SyncCredentialsDocument) {
        try {
            val accessToken = if (tokens.hasUsableAccessToken(credentials)) {
                credentials.accessToken
            } else {
                withTimeoutOrNull(REVOKE_TIMEOUT_MILLIS) { tokens.renew(credentials.refreshToken).accessToken }
            } ?: return
            withTimeoutOrNull(REVOKE_TIMEOUT_MILLIS) {
                transport { httpClientHolder.client().post(REVOKE_URL) { header("Authorization", "Bearer $accessToken") } }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not revoke the Dropbox token: ${exception.message}")
        }
    }

    override suspend fun loadAccount(): SyncAccount? {
        val credentials = credentialsStore.load()?.takeIf { it.providerId == id.id } ?: return null
        return try {
            val account = requests.rpc(ACCOUNT_URL, body = null, deserializer = DropboxAccountResponse.serializer())
            // Credentials that are no longer this provider's by now are another connection's, and stay as they are.
            credentialsStore.update { current ->
                val named = current?.takeIf { it.providerId == id.id }?.copy(
                    accountId = account.accountId,
                    displayName = account.name.displayName,
                    email = account.email,
                )
                (named ?: current) to Unit
            }
            SyncAccount(
                providerId = id,
                id = account.accountId,
                displayName = account.name.displayName.ifEmpty { account.email },
                email = account.email.takeIf { it.isNotEmpty() },
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: SyncAuthorizationException) {
            // Refused or revoked, which is the one answer that means the credentials are no longer good for anything.
            logger.log("Dropbox no longer accepts the stored credentials: ${exception.message}")
            null
        } catch (exception: Exception) {
            // Offline, or an answer that could not be read, is not "not connected": the stored name is what the app
            // knew last time, and it is still true.
            logger.log("Could not read the Dropbox account: ${exception.message}")
            storedAccountOf(credentials)
        }
    }

    override suspend fun storedAccount() = credentialsStore.load()
        ?.takeIf { it.providerId == id.id && it.refreshToken.isNotEmpty() }
        ?.let(::storedAccountOf)

    /**
     * An account whose name was never read - the first read after the authorization failed too - is still a working
     * connection, so it goes by its id until a read succeeds, which is also the name the authorization gave it.
     */
    private fun storedAccountOf(credentials: SyncCredentialsDocument): SyncAccount? {
        val name = credentials.displayName.ifEmpty { credentials.email }.ifEmpty { credentials.accountId }.ifEmpty { return null }
        return SyncAccount(
            providerId = id,
            id = credentials.accountId,
            displayName = name,
            email = credentials.email.takeIf(String::isNotEmpty),
        )
    }

    // Files

    override suspend fun list(): RemoteListing {
        val entries = mutableMapOf<String, DropboxEntry>()
        var response = requests.rpc(
            url = LIST_FOLDER_URL,
            body = """{"path":"","recursive":true,"include_deleted":false}""",
            deserializer = DropboxListFolderResponse.serializer(),
            browserTimeoutMillis = DropboxTransport.LISTING_BROWSER_TIMEOUT_MILLIS,
        )
        entries.applyListingPage(response.entries)
        while (response.hasMore) {
            // Without a cursor the next page would be asked for as page "", which Dropbox would not have sent.
            if (response.cursor.isEmpty()) throw SyncNetworkException("Dropbox's listing named no next page.")
            response = requests.rpc(
                url = LIST_FOLDER_CONTINUE_URL,
                body = """{"cursor":${response.cursor.toAsciiJsonString()}}""",
                deserializer = DropboxListFolderResponse.serializer(),
                browserTimeoutMillis = DropboxTransport.LISTING_BROWSER_TIMEOUT_MILLIS,
            )
            entries.applyListingPage(response.entries)
        }
        val listed = entries.values.toList()
        return RemoteListing(
            files = listed.toRemoteFiles(collections),
            cursor = response.cursor.ifEmpty { null },
            documentRevisions = listed.toDocumentRevisions(),
            sharedFiles = listed.toSharedFiles(),
        )
    }

    override suspend fun awaitChanges(cursor: String) = changeFeed.awaitChanges(cursor)

    override suspend fun changesSince(cursor: String) = changeFeed.changesSince(cursor)

    override suspend fun download(kind: SyncCollection, name: String, maxSize: Long) = downloads.download(remotePath(kind, name), maxSize)

    override suspend fun downloadDocument(name: String) = downloads.downloadDocument(documentPath(name))

    override fun contentHashOf(bytes: ByteArray) = dropboxContentHash(bytes)

    override suspend fun upload(
        kind: SyncCollection,
        name: String,
        bytes: ByteArray,
        expectedRevision: String?,
    ) = upload(path = remotePath(kind, name), bytes = bytes, expectedRevision = expectedRevision)

    override suspend fun uploadDocument(
        name: String,
        bytes: ByteArray,
        expectedRevision: String?,
    ) = upload(path = documentPath(name), bytes = bytes, expectedRevision = expectedRevision)

    override suspend fun uploadSharedFile(
        shareId: String,
        bytes: ByteArray,
        expectedRevision: String?,
    ) = upload(path = sharedFilePath(shareId), bytes = bytes, expectedRevision = expectedRevision)

    override suspend fun restoreDeleted(kind: SyncCollection, name: String) = deletedFiles.restore(remotePath(kind, name))

    override suspend fun createSharedLink(shareId: String) = sharing.createLink(sharedFilePath(shareId))

    override suspend fun deleteSharedFile(shareId: String, linkParts: List<String>) = sharing.delete(sharedFilePath(shareId))

    override suspend fun hasSharedFile(shareId: String, linkParts: List<String>) = sharing.exists(sharedFilePath(shareId))

    private suspend fun upload(
        path: String,
        bytes: ByteArray,
        expectedRevision: String?,
    ): RemoteWriteResult {
        // "update" refuses the write if the file has moved on since the caller last saw it, and "add" refuses it if
        // the file exists at all. Autorename is off: a name Dropbox invented would be a song nobody asked for.
        val mode = if (expectedRevision == null) {
            """{".tag":"add"}"""
        } else {
            """{".tag":"update","update":${expectedRevision.toAsciiJsonString()}}"""
        }
        val response = requests.request { accessToken ->
            httpClientHolder.client().post(UPLOAD_URL) {
                attributes.put(
                    BrowserCallTimeout,
                    DropboxTransport.UPLOAD_BROWSER_TIMEOUT_MILLIS + bytes.size * 1000L / DropboxTransport.UPLOAD_BROWSER_BYTES_PER_SECOND,
                )
                header("Authorization", "Bearer $accessToken")
                header(
                    "Dropbox-API-Arg",
                    """{"path":${path.toAsciiJsonString()},"mode":$mode,"autorename":false,"mute":true}""",
                )
                contentType(ContentType.Application.OctetStream)
                setBody(bytes)
            }
        }
        if (response.status == HttpStatusCode.Conflict) {
            val summary = response.errorSummary()
            if (summary.startsWith("path/conflict")) return RemoteWriteResult.Conflict
        }
        response.ensureSuccessful()
        val metadata = try {
            json.decodeFromString<DropboxFileMetadata>(response.bodyAsText())
        } catch (exception: SerializationException) {
            // The write went through and only its receipt is unreadable, which the contract files under "cannot tell".
            throw SyncNetworkException("Dropbox's answer to an upload could not be read.", exception)
        }
        return RemoteWriteResult.Written(metadata.rev.ifEmpty { throw SyncNetworkException("Dropbox's answer named no revision.") })
    }

    /** What the jobs took with them is looked for after the last one, so that the folder is half deleted as briefly as possible. */
    override suspend fun delete(deletions: List<RemoteDeletion>, onFinished: suspend (count: Int) -> Unit): Map<RemoteDeletion, String> {
        val gone = mutableListOf<RemoteDeletion>()
        val failures = deletions.chunked(DELETE_BATCH_LIMIT).fold(emptyMap<RemoteDeletion, String>()) { failures, batch -> failures + deleteBatch(batch, gone, onFinished) }
        putBackTakenEdits(gone, onFinished)
        return failures
    }

    /**
     * One request for each of the files [gone], six at once until Dropbox asks for less, which it does within a few hundred
     * (about four a second then). A look refused is only logged: the deletion was made, and no later run could tell an edit it
     * took from one another device deleted on purpose.
     */
    private suspend fun putBackTakenEdits(gone: List<RemoteDeletion>, onFinished: suspend (count: Int) -> Unit) = coroutineScope {
        val permits = Semaphore(PARALLEL_LOOKS)
        gone.forEach { deletion ->
            launch {
                permits.withPermit {
                    val path = remotePath(deletion.kind, deletion.name)
                    try {
                        deletedFiles.putBackEdit(path, deletion.expectedRevision!!, deletion.kind.maxSize) { upload(path, it, expectedRevision = null) }
                    } catch (exception: DropboxApiException) {
                        logger.log("Dropbox did not say whether a deletion of \"$path\" took an edit: ${exception.errorSummary}")
                    } catch (exception: SyncRemoteStorageFullException) {
                        logger.log("Dropbox deleted a newer version of \"$path\" than it was asked to, and the account is too full to put it back.")
                    }
                    onFinished(1)
                }
            }
        }
    }

    /**
     * One `delete_batch` job. Dropbox takes a lock on the whole app folder for every write, so single deletions sent
     * side by side are mostly answered with `too_many_write_operations` and crawl through the back-off at about one
     * file a second; a job takes the lock once and removes about seven a second. It is not atomic - the files go one
     * after another while it runs - so it shortens the time the folder spends half deleted rather than removing it.
     * Its entries can still be turned away as busy, and those go again in a job of their own after the same wait
     * [DropboxTransport.request] would give a single write. A job names its outcomes only once it has ended, so that is
     * when they count as finished, but for those it deleted at a revision, which join [gone] to be looked at first.
     */
    private suspend fun deleteBatch(deletions: List<RemoteDeletion>, gone: MutableList<RemoteDeletion>, onFinished: suspend (count: Int) -> Unit): Map<RemoteDeletion, String> {
        val failures = mutableMapOf<RemoteDeletion, String>()
        var pending = deletions
        var attempt = 0
        while (pending.isNotEmpty()) {
            val entries = awaitDeleteBatch(pending)
            val busy = mutableListOf<RemoteDeletion>()
            val goneBefore = gone.size
            pending.forEachIndexed { position, deletion ->
                val entry = entries.getOrNull(position)
                val reason = when {
                    entry == null -> "no answer for this entry"
                    entry.tag == "success" -> {
                        if (deletion.expectedRevision != null) gone += deletion
                        return@forEachIndexed
                    }
                    else -> entry.failure?.tagPath().orEmpty()
                }
                when {
                    // Already gone is the outcome that was asked for, and a file that changed since is one the next
                    // run will see and bring back rather than destroy.
                    reason.startsWith("path_lookup/not_found") || reason.startsWith("path_write/conflict") -> Unit
                    BUSY in reason && attempt < SyncHttpTransport.MAXIMUM_RETRIES -> busy += deletion
                    else -> failures[deletion] = reason
                }
            }
            onFinished(pending.size - busy.size - (gone.size - goneBefore))
            if (busy.isNotEmpty()) {
                delay(exponentialBackoffSeconds(attempt) * 1000L + Random.nextLong(SyncHttpTransport.RETRY_JITTER_MILLIS))
                attempt++
            }
            pending = busy
        }
        return failures
    }

    /**
     * Starts a job and waits for it to finish. The entries of the answer are in the order the files were sent. A job
     * refused as a whole is answered as every one of its entries refused for the same reason, which lets the caller
     * treat a busy folder the same way whichever of the two Dropbox chose to say it with.
     */
    private suspend fun awaitDeleteBatch(deletions: List<RemoteDeletion>): List<DropboxDeleteBatchEntry> {
        val body = deletions.joinToString(prefix = """{"entries":[""", postfix = "]}") { deletion ->
            buildString {
                append("""{"path":${remotePath(deletion.kind, deletion.name).toAsciiJsonString()}""")
                deletion.expectedRevision?.let { revision -> append(""","parent_rev":${revision.toAsciiJsonString()}""") }
                append("}")
            }
        }
        var response = requests.rpc(DELETE_BATCH_URL, body = body, deserializer = DropboxDeleteBatchResponse.serializer())
        val jobId = response.asyncJobId
        var checks = 0
        while (response.tag == "async_job_id" || response.tag == "in_progress") {
            if (checks++ >= DELETE_BATCH_MAXIMUM_CHECKS) throw SyncNetworkException("Dropbox's deletion job did not end.")
            delay(DELETE_BATCH_POLL_MILLIS)
            response = requests.rpc(
                url = DELETE_BATCH_CHECK_URL,
                body = """{"async_job_id":${jobId.toAsciiJsonString()}}""",
                deserializer = DropboxDeleteBatchResponse.serializer(),
            )
        }
        if (response.tag == "complete") return response.entries
        val reason = JsonPrimitive(response.failed?.tagPath() ?: response.tag)
        return deletions.map { DropboxDeleteBatchEntry(tag = "failure", failure = JsonObject(mapOf(".tag" to reason))) }
    }

    private fun remotePath(kind: SyncCollection, name: String) = "/${kind.id}/$name"

    /** At the top of the app folder, where [toRemoteFiles] never looks, beside the collections' folders. */
    private fun documentPath(name: String) = "/$name"

    internal companion object {
        const val AUTHORIZE_URL = "https://www.dropbox.com/oauth2/authorize"
        const val TOKEN_URL = "https://api.dropboxapi.com/oauth2/token"
        const val REVOKE_URL = "https://api.dropboxapi.com/2/auth/token/revoke"
        const val ACCOUNT_URL = "https://api.dropboxapi.com/2/users/get_current_account"
        const val LIST_FOLDER_URL = "https://api.dropboxapi.com/2/files/list_folder"
        const val LIST_FOLDER_CONTINUE_URL = "https://api.dropboxapi.com/2/files/list_folder/continue"
        const val DELETE_BATCH_URL = "https://api.dropboxapi.com/2/files/delete_batch"
        const val DELETE_BATCH_CHECK_URL = "https://api.dropboxapi.com/2/files/delete_batch/check"
        const val DOWNLOAD_URL = "https://content.dropboxapi.com/2/files/download"
        const val UPLOAD_URL = "https://content.dropboxapi.com/2/files/upload"
        const val DOWNLOAD_RESULT_HEADER = "Dropbox-API-Result"

        /** How long the revocation a disconnect answers waits for Dropbox, first to renew the token and then to revoke it. */
        const val REVOKE_TIMEOUT_MILLIS = 10_000L

        /** A deletion refused only for now, named by itself or as what stopped the write (`path_write/…`). */
        const val BUSY = "too_many_write_operations"

        /** The most entries Dropbox takes in one `delete_batch`. */
        const val DELETE_BATCH_LIMIT = 1000

        /** How many deleted files' histories are read at once. */
        const val PARALLEL_LOOKS = 6

        /** How often a running `delete_batch` job is asked about. It removes about seven files a second. */
        const val DELETE_BATCH_POLL_MILLIS = 1_000L

        /**
         * How often a job is asked about before the run gives up on it, as the network failing: over eight minutes, twice
         * what a job of [DELETE_BATCH_LIMIT] files takes at its slowest measured pace, so only a job that never ends is
         * given up on, which would otherwise hold the run until the app is closed.
         */
        const val DELETE_BATCH_MAXIMUM_CHECKS = 500
    }
}
