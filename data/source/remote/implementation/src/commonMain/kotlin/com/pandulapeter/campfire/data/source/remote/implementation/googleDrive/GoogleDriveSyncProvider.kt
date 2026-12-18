/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.hashing.Sha256
import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.local.api.SyncCredentialsLocalSource
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncProvider
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteAuthorizationRequest
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteAuthorizationResponse
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteDeletion
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteFile
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteListing
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteSharedFile
import com.pandulapeter.campfire.data.source.remote.implementation.auth.OAuthTokens
import com.pandulapeter.campfire.data.source.remote.implementation.auth.PlatformAuthorization
import com.pandulapeter.campfire.data.source.remote.implementation.auth.PlatformTokens
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsDocument
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsStore
import com.pandulapeter.campfire.data.source.remote.implementation.crypto.Pkce
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import com.pandulapeter.campfire.data.source.remote.implementation.network.SyncHttpTransport
import com.pandulapeter.campfire.data.source.remote.implementation.network.urlEncode
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.time.TimeSource

/**
 * Google Drive, seen through [SyncProvider]: a visible `Campfire Sync` folder in the user's My Drive, under the `drive.file`
 * scope alone, so the app sees nothing of Drive but what it made (and a file put into the folder by hand is invisible to
 * it). Drive differs from Dropbox in four ways, all absorbed here so that the engine's rules hold unchanged: names
 * repeat ([DriveListing]), nothing can be written on a condition (versions are files, [DriveUploads]), listings make no
 * promise (the overlay, [DriveFolderView], and [stillHolds]), and there is no long poll ([DriveChangeFeed]).
 *
 * Authorization is OAuth 2.0 with PKCE and no server of Campfire's own, or, on Android, where Google allows no redirect,
 * the platform's own accounts ([platformAuthorization]), which hand out every token for the account the connection pins:
 * no refresh token is stored there, and the connection is the stored account. A disconnect only forgets: Google ends the
 * grant of every client of the project when one token is revoked, which would disconnect the user's other devices.
 *
 * @param platformAuthorization Android's Identity Services, where [GoogleDriveConfiguration.redirect] is null; asked for
 *   nothing otherwise.
 */
internal class GoogleDriveSyncProvider(
    httpClientHolder: HttpClientHolder,
    private val credentialsStore: SyncCredentialsStore,
    private val configuration: GoogleDriveConfiguration,
    private val logger: Logger,
    timeSource: TimeSource.WithComparableMarks,
    platformAuthorization: PlatformAuthorization?,
) : SyncProvider {

    override val id = SyncProviderId.GOOGLE_DRIVE

    override val redirect = configuration.redirect

    override val confirmsAbsences = true

    private val isNative = configuration.redirect == null

    override val nativeScopes = if (isNative) listOf(SCOPE) else emptyList()

    private val platformTokens = if (isNative) {
        PlatformTokens(
            platform = requireNotNull(platformAuthorization) { "Google Drive without a redirect signs in through the platform's accounts." },
            scopes = nativeScopes,
            serviceName = GoogleDriveErrors.serviceName,
            timeSource = timeSource,
            account = { credentialsStore.load()?.takeIf { it.providerId == id.id }?.email?.ifEmpty { null } },
        )
    } else {
        null
    }

    private val tokens = OAuthTokens(
        httpClientHolder = httpClientHolder,
        credentialsStore = credentialsStore,
        providerId = id,
        tokenUrl = TOKEN_URL,
        clientId = configuration.clientId,
        clientSecret = configuration.clientSecret,
        errors = GoogleDriveErrors,
    )

    private val requests = DriveRequests(httpClientHolder = httpClientHolder, http = SyncHttpTransport(tokens = platformTokens ?: tokens, errors = GoogleDriveErrors))

    private val ids = DriveIds(requests)

    private val merger = DriveDocumentMerger(requests = requests, ids = ids, merges = configuration.documentMerges, maxDocumentSize = configuration.maxDocumentSize)

    private val view = DriveFolderView(
        requests = requests,
        folders = DriveFolders(requests = requests, ids = ids, credentialsStore = credentialsStore, providerId = id, collections = configuration.collections, logger = logger),
        overlay = DriveOverlay(timeSource),
        merger = merger,
        logger = logger,
    )

    private val uploads = DriveUploads(requests = requests, ids = ids, view = view, logger = logger)

    private val downloads = DriveDownloads(requests = requests, view = view, merger = merger, maxDocumentSize = configuration.maxDocumentSize)

    private val deletions = DriveDeletions(requests = requests, ids = ids, view = view, logger = logger)

    private val changeFeed = DriveChangeFeed(requests = requests, view = view)

    private val sharing = DriveSharing(requests = requests, ids = ids, view = view)

    override suspend fun isConnected() = credentialsStore.load()?.takeIf { it.providerId == id.id }?.holdsConnection() == true

    /** A refresh token, or for a connection the platform's accounts hold, the account it pins (by email) and its id. */
    private fun SyncCredentialsDocument.holdsConnection() = if (isNative) email.isNotEmpty() && accountId.isNotEmpty() else refreshToken.isNotEmpty()

    // Authorization

    override fun buildAuthorizationRequest(redirectUri: String?): RemoteAuthorizationRequest {
        val verifier = Pkce.createVerifier()
        val state = Pkce.createState()
        val url = buildString {
            append("$AUTHORIZE_URL?client_id=${configuration.clientId.urlEncode()}")
            append("&response_type=code")
            append("&scope=${SCOPE.urlEncode()}")
            // Without both, a second consent (another device, or after a disconnect) brings no refresh token.
            append("&access_type=offline&prompt=consent")
            append("&code_challenge=${Pkce.createChallenge(verifier).urlEncode()}")
            append("&code_challenge_method=S256")
            append("&state=${state.urlEncode()}")
            if (redirectUri != null) append("&redirect_uri=${redirectUri.urlEncode()}")
        }
        return RemoteAuthorizationRequest(authorizationUrl = url, redirectUri = redirectUri, state = state, verifier = verifier)
    }

    /**
     * The consent page lets the user untick the one permission asked for, and a token without it can do nothing: the
     * connection then fails with a message and nothing is stored. The account is asked with the new token before
     * anything is stored, and stored with the tokens: its id keys the sync index, which an id missing now and read later
     * would reset, and so nothing is kept of a sign-in whose account cannot be read.
     */
    override suspend fun completeAuthorization(
        response: RemoteAuthorizationResponse,
        verifier: String,
        redirectUri: String?,
    ): SyncAccount {
        val token = tokens.exchange(
            buildString {
                append("grant_type=authorization_code")
                append("&code=${response.code.urlEncode()}")
                append("&client_id=${configuration.clientId.urlEncode()}")
                configuration.clientSecret?.let { append("&client_secret=${it.urlEncode()}") }
                append("&code_verifier=${verifier.urlEncode()}")
                if (redirectUri != null) append("&redirect_uri=${redirectUri.urlEncode()}")
            },
        )
        if (SCOPE !in token.scope.split(' ')) throw SyncAuthorizationException("Google Drive was not given access to the app's files.")
        val refreshToken = token.refreshToken ?: throw SyncAuthorizationException("Google Drive did not return a refresh token.")
        val user = accountWith(token.accessToken)
        forgetSession()
        credentialsStore.save(
            SyncCredentialsDocument(
                providerId = id.id,
                accessToken = token.accessToken,
                refreshToken = refreshToken,
                expiresAt = tokens.expiryOf(token.expiresInSeconds),
                accountId = user.permissionId,
                displayName = user.displayName,
                email = user.emailAddress,
            ),
        )
        return accountOf(user)
    }

    /**
     * Android's sign-in: Identity Services' grant, checked for the one scope (the consent may leave it out) and asked whose
     * account it is before anything is stored, as [completeAuthorization] does. Stores the account alone: every token is
     * the platform's to give, asked for this account, pinned by its email.
     */
    override suspend fun completeNativeAuthorization(accessToken: String, grantedScopes: List<String>): SyncAccount {
        if (!isNative) throw UnsupportedOperationException("Google Drive signs in through a consent page on this platform.")
        if (SCOPE !in grantedScopes) throw SyncAuthorizationException("Google Drive was not given access to the app's files.")
        val user = accountWith(accessToken)
        if (user.emailAddress.isEmpty()) throw SyncAuthorizationException("Google Drive did not name the account's address.")
        forgetSession()
        credentialsStore.save(
            SyncCredentialsDocument(
                providerId = id.id,
                accountId = user.permissionId,
                displayName = user.displayName,
                email = user.emailAddress,
            ),
        )
        return accountOf(user)
    }

    private suspend fun accountWith(accessToken: String) = try {
        requests.aboutWith(accessToken)
    } catch (exception: DriveApiException) {
        throw SyncAuthorizationException("Google Drive did not say whose account it is: ${exception.message}")
    }

    /**
     * Forgets what this process keeps of the connected account's Drive: the generated ids, the folders, the names, the
     * overlay, and the platform's token (cleared from its cache, never revoked). Kept across a connection made or ended,
     * a call before the next listing would use the previous account's.
     */
    private suspend fun forgetSession() {
        ids.forget()
        view.forget()
        platformTokens?.forget()
    }

    override suspend fun forgetStoredCredentials() {
        credentialsStore.forget(id)
        forgetSession()
    }

    /** Forgets, and never revokes: see the class. Ending the grant everywhere is the user's, in their Google account. */
    override suspend fun disconnect(): (suspend () -> Unit)? {
        credentialsStore.forget(id)
        forgetSession()
        return null
    }

    override suspend fun loadAccount(): SyncAccount? {
        val credentials = credentialsStore.load()?.takeIf { it.providerId == id.id } ?: return null
        return try {
            val user = requests.about()
            // Credentials that are no longer this provider's by now are another connection's, and stay as they are.
            credentialsStore.update { current ->
                (current?.takeIf { it.providerId == id.id }?.copy(accountId = user.permissionId, displayName = user.displayName, email = user.emailAddress) ?: current) to Unit
            }
            accountOf(user)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: SyncAuthorizationException) {
            logger.log("Google Drive no longer accepts the stored credentials: ${exception.message}")
            null
        } catch (exception: Exception) {
            logger.log("Could not read the Google Drive account: ${exception.message}")
            storedAccountOf(credentials)
        }
    }

    private fun accountOf(user: DriveUser) =
        SyncAccount(providerId = id, id = user.permissionId, displayName = user.displayName.ifEmpty { user.emailAddress }, email = user.emailAddress.ifEmpty { null })

    override suspend fun storedAccount() = credentialsStore.load()?.takeIf { it.providerId == id.id && it.holdsConnection() }?.let(::storedAccountOf)

    private fun storedAccountOf(credentials: SyncCredentialsDocument): SyncAccount? {
        val name = credentials.displayName.ifEmpty { credentials.email }.ifEmpty { return null }
        return SyncAccount(providerId = id, id = credentials.accountId, displayName = name, email = credentials.email.ifEmpty { null })
    }

    // Files

    override suspend fun list(): RemoteListing {
        val cursor = requests.startPageToken()
        val listed = view.list()
        return RemoteListing(
            files = listed.files.flatMap { (role, files) ->
                if (role !is DriveRole.Collection) return@flatMap emptyList()
                files.map { RemoteFile(kind = role.collection, name = it.name, revision = it.revision, contentHash = it.sha256Checksum, size = it.size) }
            },
            cursor = cursor,
            documentRevisions = listed.files[DriveRole.Documents].orEmpty().associate { it.name to it.revision },
            sharedFiles = listed.files[DriveRole.Shared].orEmpty().filter { it.name.endsWith(SHARED_FILE_EXTENSION) }.map {
                RemoteSharedFile(shareId = it.name.removeSuffix(SHARED_FILE_EXTENSION), revision = it.revision, contentHash = it.sha256Checksum, size = it.size)
            },
        )
    }

    override suspend fun awaitChanges(cursor: String) = changeFeed.awaitChanges(cursor)

    override suspend fun changesSince(cursor: String) = changeFeed.changesSince(cursor)

    override suspend fun download(kind: SyncCollection, name: String, maxSize: Long) = downloads.download(DriveRole.Collection(kind), name, maxSize)

    override suspend fun downloadDocument(name: String) = downloads.downloadDocument(name)

    /** Plain SHA-256, the format of Drive's `sha256Checksum`. */
    override fun contentHashOf(bytes: ByteArray) = Sha256.hashToHex(bytes)

    override suspend fun upload(kind: SyncCollection, name: String, bytes: ByteArray, expectedRevision: String?) =
        uploads.upload(DriveRole.Collection(kind), name, bytes, expectedRevision)

    override suspend fun uploadDocument(name: String, bytes: ByteArray, expectedRevision: String?) = uploads.uploadDocument(name, bytes, expectedRevision)

    override suspend fun delete(deletions: List<RemoteDeletion>, onFinished: suspend (count: Int) -> Unit) = this.deletions.delete(deletions, onFinished)

    override suspend fun stillHolds(files: List<RemoteDeletion>, onAnswered: suspend (count: Int) -> Unit) = deletions.stillHolds(files, onAnswered)

    override suspend fun restoreDeleted(kind: SyncCollection, name: String) = deletions.restoreDeleted(kind, name)

    // Shared copies

    override suspend fun uploadSharedFile(shareId: String, bytes: ByteArray, expectedRevision: String?) = sharing.upload(shareId, bytes, expectedRevision)

    override suspend fun createSharedLink(shareId: String) = sharing.createLink(shareId)

    override suspend fun deleteSharedFile(shareId: String, linkParts: List<String>) = sharing.delete(shareId, linkParts)

    override suspend fun hasSharedFile(shareId: String, linkParts: List<String>) = sharing.exists(shareId, linkParts)

    internal companion object {
        const val AUTHORIZE_URL = "https://accounts.google.com/o/oauth2/v2/auth"
        const val TOKEN_URL = "https://oauth2.googleapis.com/token"
        const val SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val SHARED_FILE_EXTENSION = ".zip"
    }
}

/**
 * The one public way to a Google Drive provider: the tests of other modules build it here, over `FakeDrive`
 * (`:data:source:remote:testing`), so that the engine's own suites run against the real provider; the app's wiring
 * builds the class, since its providers share one client and one credentials store. The
 * class stays internal, and so does everything it is built of, so this signature is all a consumer of the provider
 * depends on: what the sync library extraction keeps public when the provider becomes a module of its own.
 *
 * @param createHttpClient Called once, on [dispatcher], for the client every request goes through.
 * @param timeSource What this process's own writes are timed by while they are laid over listings
 *   ([TimeSource.Monotonic] in the app; a test's virtual time lets them expire).
 */
fun googleDriveSyncProvider(
    configuration: GoogleDriveConfiguration,
    credentials: SyncCredentialsLocalSource,
    logger: Logger,
    dispatcher: CoroutineDispatcher,
    timeSource: TimeSource.WithComparableMarks,
    createHttpClient: () -> HttpClient,
): SyncProvider = GoogleDriveSyncProvider(
    httpClientHolder = HttpClientHolder(dispatcher = dispatcher, create = createHttpClient),
    credentialsStore = SyncCredentialsStore(credentials, logger),
    configuration = configuration,
    logger = logger,
    timeSource = timeSource,
    platformAuthorization = null,
)
