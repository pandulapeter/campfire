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

import com.pandulapeter.campfire.data.source.remote.api.sync.SyncAuthorizationException
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncNetworkException
import com.pandulapeter.campfire.data.source.remote.implementation.network.BrowserCallTimeout
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import com.pandulapeter.campfire.data.source.remote.implementation.network.SyncHttpTransport
import com.pandulapeter.campfire.data.source.remote.implementation.network.boundedBody
import io.ktor.client.HttpClient
import io.ktor.client.call.save
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.random.Random

/**
 * Drive's REST calls, each through [SyncHttpTransport], which retries and renews, and each safe to send again: a create
 * carries an id from [generateIds], so a resent one that had landed answers 409 and is read as made; metadata changes
 * and deletions land the same however often they are sent. A query never names a file, only a folder's id or the
 * library's mark, so no name ever needs escaping in one.
 */
internal class DriveRequests(
    private val httpClientHolder: HttpClientHolder,
    private val http: SyncHttpTransport,
) {

    /** The file, trashed or not, or null where Drive has no such file (deleted for good, or never the app's). */
    suspend fun get(id: String): DriveFileResource? {
        val response = call { get("$API_URL/files/$id") { parameter("fields", FILE_FIELDS) } }
        if (response.status == HttpStatusCode.NotFound) return null
        return response.decoded(DriveFileResource.serializer())
    }

    /**
     * Every child of [parentId] with the trash flag asked for, all pages; never a partial answer. Drive's answer may
     * still hold a file trashed seconds ago (S6), carrying its trash flag; so the flag asked for is checked again here,
     * once for every caller: a stale trashed version read as live keeps a name its replacement should have.
     */
    suspend fun children(parentId: String, trashed: Boolean) = search("'$parentId' in parents and trashed = $trashed")
        .filter { it.trashed == trashed }

    /** The live folders marked as [value], see [CAMPFIRE_MARK]. */
    suspend fun foldersMarked(value: String) = search("appProperties has { key='$CAMPFIRE_MARK' and value='$value' } and trashed = false")
        .filter { it.isFolder && !it.trashed }

    /**
     * A page that fails, or one Drive flags as an incomplete search, fails the whole listing as the network: an answer
     * missing a file would read to the engine as that file deleted.
     */
    private suspend fun search(query: String): List<DriveFileResource> {
        val files = mutableListOf<DriveFileResource>()
        var pageToken: String? = null
        do {
            val page = call(LISTING_BROWSER_TIMEOUT_MILLIS) {
                get("$API_URL/files") {
                    parameter("q", query)
                    parameter("pageSize", PAGE_SIZE)
                    parameter("spaces", "drive")
                    parameter("fields", "nextPageToken,incompleteSearch,files($FILE_FIELDS)")
                    pageToken?.let { parameter("pageToken", it) }
                }
            }.decoded(DriveFileList.serializer())
            if (page.incompleteSearch) throw SyncNetworkException("Google Drive's listing was incomplete.")
            files += page.files
            pageToken = page.nextPageToken?.takeIf { it.isNotEmpty() }
        } while (pageToken != null)
        return files
    }

    suspend fun createFolder(id: String, name: String, parentId: String?, mark: String) = create(id) {
        post("$API_URL/files") {
            parameter("fields", FILE_FIELDS)
            contentType(ContentType.Application.Json)
            setBody(metadataOf(id = id, name = name, parentId = parentId, mimeType = FOLDER_MIME_TYPE, appProperties = mapOf(CAMPFIRE_MARK to mark)).toString())
        }
    }

    /**
     * A new file under the generated [id], in one request up to [MULTIPART_LIMIT] and in a resumable upload above it, both
     * inside one retried call: a resent start of an upload whose file landed meets the 409 too. An answer naming no head
     * or checksum is completed by reading the file by its id: the bytes have landed, and failing would leave their
     * outcome unknown.
     */
    suspend fun createFile(
        id: String,
        name: String,
        parentId: String,
        bytes: ByteArray,
        appProperties: Map<String, String> = emptyMap(),
    ): DriveFileResource {
        val metadata = metadataOf(id = id, name = name, parentId = parentId, mimeType = mimeTypeOf(name), appProperties = appProperties)
        return create(id, browserTimeoutMillis = uploadBrowserTimeoutMillis(bytes.size)) {
            if (bytes.size <= MULTIPART_LIMIT) multipart("$UPLOAD_URL/files", metadata, bytes, post = true) else resumable("$UPLOAD_URL/files", metadata, bytes, post = true)
        }.completed()
    }

    /** Replaces a file's content in place, keeping its id (and so a shared copy's link); its answer completed as a create's. */
    suspend fun updateContent(id: String, bytes: ByteArray): DriveFileResource {
        val metadata = buildJsonObject { }
        return call(uploadBrowserTimeoutMillis(bytes.size)) {
            if (bytes.size <= MULTIPART_LIMIT) multipart("$UPLOAD_URL/files/$id", metadata, bytes, post = false) else resumable("$UPLOAD_URL/files/$id", metadata, bytes, post = false)
        }.decoded(DriveFileResource.serializer()).completed()
    }

    private suspend fun DriveFileResource.completed() = if (headRevisionId == null || sha256Checksum == null) get(id) ?: this else this

    /**
     * Changes a file's metadata: its name, its trash flag, and its `appProperties` (merged into the ones it has, a null value
     * removing the key), and moves it between folders. Null where the file is gone.
     */
    suspend fun update(
        id: String,
        name: String? = null,
        trashed: Boolean? = null,
        appProperties: Map<String, String?> = emptyMap(),
        addParent: String? = null,
        removeParent: String? = null,
    ): DriveFileResource? {
        val body = buildJsonObject {
            name?.let { put("name", it) }
            trashed?.let { put("trashed", it) }
            if (appProperties.isNotEmpty()) putJsonObject("appProperties") { appProperties.forEach { (key, value) -> put(key, value) } }
        }
        val response = call {
            patch("$API_URL/files/$id") {
                parameter("fields", FILE_FIELDS)
                addParent?.let { parameter("addParents", it) }
                removeParent?.let { parameter("removeParents", it) }
                contentType(ContentType.Application.Json)
                setBody(body.toString())
            }
        }
        if (response.status == HttpStatusCode.NotFound) return null
        return response.decoded(DriveFileResource.serializer())
    }

    /** Deletes for good, which ends a shared copy's link at once. False where it was already gone. */
    suspend fun delete(id: String): Boolean {
        val response = call { delete("$API_URL/files/$id") }
        if (response.status == HttpStatusCode.NotFound) return false
        response.ensureDriveSuccess()
        return true
    }

    suspend fun generateIds(count: Int) = call {
        get("$API_URL/files/generateIds") {
            parameter("count", count)
            parameter("space", "drive")
            parameter("type", "files")
        }
    }.decoded(DriveGeneratedIds.serializer()).ids.also { if (it.isEmpty()) throw SyncNetworkException("Google Drive generated no ids.") }

    suspend fun startPageToken() = call { get("$API_URL/changes/startPageToken") }
        .decoded(DriveStartPageToken.serializer()).startPageToken

    suspend fun changes(pageToken: String) = call(LISTING_BROWSER_TIMEOUT_MILLIS) {
        get("$API_URL/changes") {
            parameter("pageToken", pageToken)
            parameter("pageSize", PAGE_SIZE)
            parameter("spaces", "drive")
            parameter("includeRemoved", true)
            parameter("fields", "nextPageToken,newStartPageToken,changes(fileId,removed,file($FILE_FIELDS))")
        }
    }.decoded(DriveChangeList.serializer())

    /** Lets anyone with the file's id read it. Asked again, Drive answers the permission it already has. */
    suspend fun createPublicPermission(id: String): HttpResponse = call {
        post("$API_URL/files/$id/permissions") {
            contentType(ContentType.Application.Json)
            setBody(
                buildJsonObject {
                    put("type", "anyone")
                    put("role", "reader")
                }.toString(),
            )
        }
    }

    suspend fun about() = call { get("$API_URL/about") { parameter("fields", ABOUT_FIELDS) } }
        .decoded(DriveAbout.serializer()).user

    /**
     * [about], asked with a token not stored yet: a sign-in's, before anything of it is kept. Retried like any call, so a
     * rate limit or a moment of Drive's trouble is waited out rather than failing the sign-in; a refusal of the token is
     * final, there being nothing to renew it from.
     */
    suspend fun aboutWith(accessToken: String) = SyncHttpTransport(
        tokens = { refused -> if (refused == null) accessToken else throw SyncAuthorizationException("Google Drive refused the new token.") },
        errors = GoogleDriveErrors,
    ).request { token ->
        HttpClientScope(httpClientHolder.client(), token, RPC_BROWSER_TIMEOUT_MILLIS).get("$API_URL/about") { parameter("fields", ABOUT_FIELDS) }
    }.decoded(DriveAbout.serializer()).user

    /**
     * The file's content, streamed inside the retried call and read no further than [declaredSize] allows, or null where
     * more than [maxSize] arrives (see [boundedBody]). Whether it is whole is the caller's to check against the checksum.
     */
    suspend fun media(id: String, declaredSize: Long, maxSize: Long): Media {
        val (response, bytes) = mediaAnswer(id, declaredSize, maxSize, isAbuseAcknowledged = false).let { answer ->
            // Drive scans what it stores, and refuses a file it flags until the request says the risk is known, which only
            // its owner may say. The file is the user's own, uploaded by this app: refused, no other device would ever get it.
            val isFlagged = answer.first.status == HttpStatusCode.Forbidden && answer.first.driveErrorReason() == FLAGGED_FILE
            if (isFlagged) mediaAnswer(id, declaredSize, maxSize, isAbuseAcknowledged = true) else answer
        }
        if (response.status == HttpStatusCode.NotFound) return Media.Gone
        response.ensureDriveSuccess()
        return bytes?.let(Media::Read) ?: Media.TooLarge
    }

    private suspend fun mediaAnswer(id: String, declaredSize: Long, maxSize: Long, isAbuseAcknowledged: Boolean): Pair<HttpResponse, ByteArray?> {
        var bytes: ByteArray? = null
        val response = http.request { accessToken ->
            bytes = null
            httpClientHolder.client().prepareGet("$API_URL/files/$id") {
                attributes.put(BrowserCallTimeout, maxOf(DOWNLOAD_BROWSER_TIMEOUT_MILLIS, maxSize * 1000L / DOWNLOAD_BROWSER_BYTES_PER_SECOND))
                header("Authorization", "Bearer $accessToken")
                parameter("alt", "media")
                if (isAbuseAcknowledged) parameter("acknowledgeAbuse", true)
            }.execute { response ->
                if (response.status.isSuccess()) {
                    bytes = boundedBody(response, declaredSize = declaredSize, maxSize = maxSize)
                    response
                } else {
                    response.call.save().response
                }
            }
        }
        return response to bytes
    }

    sealed interface Media {
        class Read(val bytes: ByteArray) : Media
        data object TooLarge : Media
        data object Gone : Media
    }

    /** A create that met its own id already in use (409) was a resend whose first attempt landed: the file is read back. */
    private suspend fun create(id: String, browserTimeoutMillis: Long = RPC_BROWSER_TIMEOUT_MILLIS, send: suspend HttpClientScope.() -> HttpResponse): DriveFileResource {
        val response = call(browserTimeoutMillis, send)
        if (response.status == HttpStatusCode.Conflict) {
            return get(id) ?: throw SyncNetworkException("Google Drive said a new file existed, then did not find it.")
        }
        return response.decoded(DriveFileResource.serializer())
    }

    private suspend fun HttpClientScope.multipart(url: String, metadata: JsonObject, bytes: ByteArray, post: Boolean): HttpResponse {
        var boundary: String
        do {
            boundary = "campfire" + Random.nextLong().toULong().toString(radix = 16)
        } while (bytes.containsAscii(boundary))
        val body = ("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n" +
            "--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n").encodeToByteArray() + bytes + "\r\n--$boundary--".encodeToByteArray()
        val configure: HttpRequestBuilder.() -> Unit = {
            parameter("uploadType", "multipart")
            parameter("fields", FILE_FIELDS)
            contentType(ContentType.parse("multipart/related; boundary=$boundary"))
            setBody(body)
        }
        return if (post) post(url, configure) else patch(url, configure)
    }

    /**
     * Starts an upload session and sends the whole file into it; a failed start answers its own failure. The fields the
     * answer carries are asked for where Google's guide asks for them, as the session starts, and again with the bytes.
     */
    private suspend fun HttpClientScope.resumable(url: String, metadata: JsonObject, bytes: ByteArray, post: Boolean): HttpResponse {
        val configure: HttpRequestBuilder.() -> Unit = {
            parameter("uploadType", "resumable")
            parameter("fields", FILE_FIELDS)
            header("X-Upload-Content-Type", "application/octet-stream")
            header("X-Upload-Content-Length", bytes.size.toString())
            contentType(ContentType.Application.Json)
            setBody(metadata.toString())
        }
        val start = if (post) post(url, configure) else patch(url, configure)
        val session = start.headers["Location"]?.takeIf { start.status.isSuccess() } ?: return start
        return put(session) {
            parameter("fields", FILE_FIELDS)
            contentType(ContentType.Application.OctetStream)
            setBody(bytes)
        }
    }

    private suspend fun call(
        browserTimeoutMillis: Long = RPC_BROWSER_TIMEOUT_MILLIS,
        send: suspend HttpClientScope.() -> HttpResponse,
    ) = http.request { accessToken -> HttpClientScope(httpClientHolder.client(), accessToken, browserTimeoutMillis).send() }

    private suspend fun <T> HttpResponse.decoded(deserializer: DeserializationStrategy<T>): T {
        ensureDriveSuccess()
        return decodeDriveAnswer(deserializer, driveTransport { bodyAsText() })
    }

    /** What a request is sent through: the shared client, with the token and the browser's bound put on every request. */
    private class HttpClientScope(
        private val client: HttpClient,
        private val accessToken: String,
        private val browserTimeoutMillis: Long,
    ) {
        private fun HttpRequestBuilder.authorized(block: HttpRequestBuilder.() -> Unit) {
            attributes.put(BrowserCallTimeout, browserTimeoutMillis)
            header("Authorization", "Bearer $accessToken")
            block()
        }

        suspend fun get(url: String, block: HttpRequestBuilder.() -> Unit = {}) = client.get(url) { authorized(block) }

        suspend fun post(url: String, block: HttpRequestBuilder.() -> Unit) = client.post(url) { authorized(block) }

        suspend fun patch(url: String, block: HttpRequestBuilder.() -> Unit) = client.patch(url) { authorized(block) }

        suspend fun put(url: String, block: HttpRequestBuilder.() -> Unit) = client.put(url) { authorized(block) }

        suspend fun delete(url: String) = client.delete(url) { authorized {} }
    }

    companion object {
        const val API_URL = "https://www.googleapis.com/drive/v3"
        const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3"
        const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"

        /** The reason of the 403 a download of a file Drive's scan flagged is answered with, until the risk is acknowledged. */
        const val FLAGGED_FILE = "cannotDownloadAbusiveFile"

        /** The `appProperties` key a library's folders are found by: `library`, a collection's id, or `shared`. */
        const val CAMPFIRE_MARK = "campfire"

        /** The `appProperties` key naming the file an edit's new version replaces. */
        const val REPLACES = "replaces"

        /** The `appProperties` key a replaced version is marked with as it is trashed, naming its replacement. */
        const val SUPERSEDED_BY = "supersededBy"

        /**
         * The `appProperties` key a replaced version is marked with as it is taken back out of the trash, naming its
         * replacement, where a writer outside Campfire changed it between the edit's check and its trash: both stand.
         */
        const val KEPT_BESIDE = "keptBeside"

        /**
         * The `appProperties` key a deletion marks the file it trashes with (`true`), in the same call: a folder taken back
         * out of the trash brings back every file in it, and only this mark tells a deleted one from a live one then.
         */
        const val DELETED = "deleted"

        /**
         * The `appProperties` key a merged folder document's version names the versions it holds all of with
         * (comma-separated), carried on to the versions that replace it ([DriveDocumentMerger]).
         */
        const val MERGED = "merged"

        /** What Drive allows a property, its key and its value together, in UTF-8 bytes. */
        const val MAX_PROPERTY_SIZE = 124

        const val ABOUT_FIELDS = "user(permissionId,displayName,emailAddress)"

        const val FILE_FIELDS = "id,name,mimeType,parents,trashed,headRevisionId,sha256Checksum,size,createdTime,appProperties"

        /** Drive's largest page. */
        const val PAGE_SIZE = 1000

        /** Drive takes a file with its metadata in one request up to 5 MB, decimal. */
        const val MULTIPART_LIMIT = 5_000_000

        const val RPC_BROWSER_TIMEOUT_MILLIS = 60_000L
        const val LISTING_BROWSER_TIMEOUT_MILLIS = 120_000L
        const val DOWNLOAD_BROWSER_TIMEOUT_MILLIS = 120_000L
        const val DOWNLOAD_BROWSER_BYTES_PER_SECOND = 70_000L
        const val UPLOAD_BROWSER_TIMEOUT_MILLIS = 60_000L
        const val UPLOAD_BROWSER_BYTES_PER_SECOND = 16_384L

        fun uploadBrowserTimeoutMillis(size: Int) = UPLOAD_BROWSER_TIMEOUT_MILLIS + size * 1000L / UPLOAD_BROWSER_BYTES_PER_SECOND

        /**
         * Text for what a person may open in Drive's own app, bytes for everything else; never a Google Workspace type,
         * so that nothing is converted.
         */
        fun mimeTypeOf(name: String) = if (name.endsWith(".cho", ignoreCase = true) || name.endsWith(".json", ignoreCase = true)) "text/plain" else "application/octet-stream"

        private fun metadataOf(id: String, name: String, parentId: String?, mimeType: String, appProperties: Map<String, String>) = buildJsonObject {
            put("id", id)
            put("name", name)
            put("mimeType", mimeType)
            if (parentId != null) putJsonArray("parents") { add(parentId) }
            if (appProperties.isNotEmpty()) putJsonObject("appProperties") { appProperties.forEach { (key, value) -> put(key, value) } }
        }

        private fun ByteArray.containsAscii(text: String): Boolean {
            val needle = text.encodeToByteArray()
            return (0..size - needle.size).any { start -> needle.indices.all { this[start + it] == needle[it] } }
        }
    }
}
