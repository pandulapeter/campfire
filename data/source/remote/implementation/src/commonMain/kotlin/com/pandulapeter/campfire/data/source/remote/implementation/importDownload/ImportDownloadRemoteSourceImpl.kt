/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.importDownload

import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.api.ImportDownloadRemoteSource
import com.pandulapeter.campfire.data.source.remote.implementation.GOOGLE_DRIVE_KEYS
import com.pandulapeter.campfire.data.source.remote.implementation.googleDrive.driveErrorReason
import com.pandulapeter.campfire.data.source.remote.implementation.network.BoundedDownload
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import com.pandulapeter.campfire.data.source.remote.implementation.network.boundedFailureOf
import com.pandulapeter.campfire.data.source.remote.implementation.network.boundedPublicGet
import com.pandulapeter.campfire.data.source.remote.implementation.network.refusal
import com.pandulapeter.campfire.data.source.remote.implementation.network.withStallLimit
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.http.parseUrl
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single

/**
 * Downloads a file to import from an address the user opened, once. Whatever the host says the file is, it is read as
 * bytes and handed to the import, which triages it by its name or, for a name it does not know, by its content; that is
 * what makes a share link with no extension work. An answer larger than the ceiling is never read to its end. A picture a
 * song names by its address comes the same way, from public `https` hosts only and within [PICTURE_TIMEOUT_MILLIS].
 *
 * A file streamed into the caller's sink has no bound on how long it takes as a whole, only [STALL_LIMIT_MILLIS] of silence: the
 * browser's total bound of every other call would end a large archive however well it arrives.
 */
@Single
internal class ImportDownloadRemoteSourceImpl(
    private val httpClientHolder: HttpClientHolder,
) : ImportDownloadRemoteSource {

    override fun sharedLinkDownloadUrl(link: SharedLink.Readable) = link.downloadUrl(googleDriveApiKey = GOOGLE_DRIVE_KEYS.apiKey)

    override suspend fun download(
        url: String,
        maxSizeBytes: Long,
        openSink: suspend (announcedSize: Long?) -> suspend (bytes: ByteArray, offset: Int, length: Int) -> Unit,
        onProgress: (receivedBytes: Long, totalBytes: Long?) -> Unit,
    ): ImportDownload {
        val address = parseUrl(url) ?: return ImportDownload.Missing
        return try {
            withStallLimit(STALL_LIMIT_MILLIS) { heard ->
                httpClientHolder.client().prepareGet(address) {
                    timeout { requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS }
                }.execute { response ->
                    heard()
                    (response.driveRefusalForNow() ?: response.refusal(maxSizeBytes))?.toImportDownload() ?: response.streamBody(
                        maxSizeBytes = maxSizeBytes,
                        openSink = openSink,
                        onProgress = onProgress,
                        heard = heard,
                        name = { response.fileName },
                    )
                }
            }
        } catch (failure: SinkFailure) {
            throw failure.cause
        } catch (throwable: Throwable) {
            boundedFailureOf(throwable).toImportDownload()
        }
    }

    override suspend fun checkSharedCopy(link: SharedLink.CloudCopy, endSize: Int): SharedCopyCheck = try {
        when (link.provider) {
            SyncProviderId.DROPBOX -> checkByEnd(sharedLinkDownloadUrl(link), endSize)
            else -> if (GOOGLE_DRIVE_KEYS.apiKey.isEmpty()) SharedCopyCheck.Unreachable else checkByChecksum(link.fileId)
        }
    } catch (throwable: Throwable) {
        boundedFailureOf(throwable)
        SharedCopyCheck.Unreachable
    }

    private suspend fun checkByEnd(url: String, endSize: Int) = httpClientHolder.client().prepareGet(url) {
        header(HttpHeaders.Range, "bytes=-$endSize")
        timeout { requestTimeoutMillis = CHECK_TIMEOUT_MILLIS }
    }.execute { response ->
        val size = response.headers[HttpHeaders.ContentRange]?.substringAfterLast('/')?.toLongOrNull()
        when {
            response.isGone() -> SharedCopyCheck.Gone
            // The whole file, or an end of unknown whole, is not what was asked for, and says nothing about the copy.
            response.status != HttpStatusCode.PartialContent || size == null -> SharedCopyCheck.Unreachable
            else -> {
                val end = response.bodyAsChannel().readBuffer(endSize + 1L).readByteArray()
                if (end.size.toLong() == minOf(endSize.toLong(), size)) SharedCopyCheck.Version(SharedCopyCheck.versionOf(size = size, end = end)) else SharedCopyCheck.Unreachable
            }
        }
    }

    private suspend fun checkByChecksum(fileId: String) = httpClientHolder.client()
        .prepareGet("https://$DRIVE_HOST/drive/v3/files/$fileId?fields=md5Checksum,headRevisionId&key=${GOOGLE_DRIVE_KEYS.apiKey}") {
            timeout { requestTimeoutMillis = CHECK_TIMEOUT_MILLIS }
        }.execute { response ->
            if (response.isGone()) return@execute SharedCopyCheck.Gone
            if (!response.status.isSuccess()) return@execute SharedCopyCheck.Unreachable
            checkJson.decodeFromString<DriveVersion>(response.bodyAsText())
                .let { it.md5Checksum ?: it.headRevisionId }
                ?.let(SharedCopyCheck::Version)
                ?: SharedCopyCheck.Unreachable
        }

    /** Only what the services answer for a file no longer shared: a followed link is called dead by it, so any other refusal is not. */
    private suspend fun HttpResponse.isGone() = when (status) {
        HttpStatusCode.NotFound, HttpStatusCode.Gone -> true
        HttpStatusCode.Forbidden -> driveRefusalForNow() == null
        else -> false
    }

    override suspend fun downloadPicture(url: String, maxSizeBytes: Long) = httpClientHolder.client().boundedPublicGet(
        url = url,
        maxSizeBytes = maxSizeBytes,
        timeoutMillis = PICTURE_TIMEOUT_MILLIS,
        imagesOnly = false,
    ).toImportDownload()

    /**
     * Google Drive refuses a shared copy's download for a while with a 403 of its own: the copy downloaded too often in a
     * day, or the calls of every link together past their quota. The link works again later, so it is unreachable and
     * not gone, which any other 403 (a copy no longer shared) stays.
     */
    private suspend fun HttpResponse.driveRefusalForNow() = BoundedDownload.Unreachable.takeIf {
        status == HttpStatusCode.Forbidden && call.request.url.host == DRIVE_HOST && driveErrorReason() in DRIVE_REFUSALS_FOR_NOW
    }

    private fun BoundedDownload.toImportDownload() = when (this) {
        is BoundedDownload.Body -> ImportDownload.File(name = importDownloadFileName(contentDisposition = contentDisposition, url = finalUrl), bytes = bytes)
        BoundedDownload.Missing -> ImportDownload.Missing
        BoundedDownload.TooLarge -> ImportDownload.TooLarge
        BoundedDownload.Unreachable -> ImportDownload.Unreachable
    }

    /** The address the redirects ended at names the file better than the one that was asked. */
    private val HttpResponse.fileName
        get() = importDownloadFileName(contentDisposition = headers[HttpHeaders.ContentDisposition], url = call.request.url.toString())

    /** What names a Drive file's version: the checksum of its content, or, for a file Drive gives none, its revision. */
    @Serializable
    private class DriveVersion(val md5Checksum: String? = null, val headRevisionId: String? = null)

    internal companion object {

        private val checkJson = Json { ignoreUnknownKeys = true }

        /** How long asking for a shared copy's version may take: its answer is a few kilobytes. */
        const val CHECK_TIMEOUT_MILLIS = 30_000L

        const val DRIVE_HOST = "www.googleapis.com"
        val DRIVE_REFUSALS_FOR_NOW = setOf("downloadQuotaExceeded", "dailyLimitExceeded", "userRateLimitExceeded", "rateLimitExceeded")

        /**
         * How long one picture's download may take, body included: the largest picture read (40 MB) at a fair mobile
         * rate. What it is for is a host that accepts the connection and sends nothing, which must not hold an import's
         * review back, or the editor's progress bar up, for the ten minutes the browser otherwise allows.
         */
        const val PICTURE_TIMEOUT_MILLIS = 120_000L

        /**
         * How long a streamed download may go without a byte arriving, headers included, before it is unreachable: the
         * engines' own silence between packets, which the browser's `fetch` does not bound.
         */
        const val STALL_LIMIT_MILLIS = 60_000L
    }
}
