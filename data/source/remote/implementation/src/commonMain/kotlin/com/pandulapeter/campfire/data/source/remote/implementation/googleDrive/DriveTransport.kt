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
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncRemoteStorageFullException
import com.pandulapeter.campfire.data.source.remote.implementation.network.SyncApiException
import com.pandulapeter.campfire.data.source.remote.implementation.network.decodeSyncAnswer
import com.pandulapeter.campfire.data.source.remote.implementation.network.syncTransport
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.DeserializationStrategy

/** A successful answer of Drive's, decoded, see [decodeSyncAnswer]. */
internal fun <T> decodeDriveAnswer(deserializer: DeserializationStrategy<T>, text: String): T =
    decodeSyncAnswer(GoogleDriveErrors.serviceName, deserializer, text)

/** One call to Drive, whose failure without an answer is the network's, see [syncTransport]. */
internal suspend fun <T> driveTransport(block: suspend () -> T): T = syncTransport(GoogleDriveErrors.serviceName, block)

/**
 * Throws what an answer other than a success means for the run: a refusal of the credentials or of the domain ends it as
 * an authorization failure, a service that stayed busy through every retry as the network, and a full account (which
 * Drive reports from uploads) as storage; anything else fails the one call, as a [DriveApiException] whose [DriveApiException.reason]
 * the caller may read.
 */
internal suspend fun HttpResponse.ensureDriveSuccess() {
    if (status.isSuccess()) return
    val reason = driveErrorReason()
    throw when {
        status == HttpStatusCode.Unauthorized -> SyncAuthorizationException("Google Drive refused the token: $reason")
        // A Workspace administrator who does not allow Drive apps: only the administrator, or another account, helps.
        status == HttpStatusCode.Forbidden && reason == "domainPolicy" -> SyncAuthorizationException("Google Drive refused the app: $reason")
        status == HttpStatusCode.Forbidden && reason == "storageQuotaExceeded" -> SyncRemoteStorageFullException("Google Drive is full.")
        status == HttpStatusCode.TooManyRequests || status == HttpStatusCode.RequestTimeout || status.value >= 500 ||
            status == HttpStatusCode.Forbidden && (reason == "userRateLimitExceeded" || reason == "rateLimitExceeded") ->
            SyncNetworkException("Google Drive is busy: ${status.value} $reason")
        else -> DriveApiException(status.value, reason)
    }
}

/** A call Drive answered with something other than success, failing that call alone. */
internal class DriveApiException(val statusCode: Int, val reason: String) : SyncApiException("Google Drive answered $statusCode: $reason") {

    val isNotFound get() = statusCode == HttpStatusCode.NotFound.value
}
