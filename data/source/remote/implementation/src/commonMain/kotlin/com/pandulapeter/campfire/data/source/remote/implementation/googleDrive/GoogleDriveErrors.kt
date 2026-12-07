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

import com.pandulapeter.campfire.data.source.remote.implementation.network.SyncHttpErrorMapper
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

/** What Drive says beyond plain HTTP, read from the `reason` of the first entry of its error's `errors`. */
internal object GoogleDriveErrors : SyncHttpErrorMapper {

    override val serviceName = "Google Drive"

    /** One scope covers everything the app does, so no refusal is beyond a renewal: a 401 is an expired token or a gone grant. */
    override suspend fun refusalBeyondRenewal(response: HttpResponse): Exception? = null

    /**
     * Drive limits a user's and a project's rate with a 403 as often as with a 429, and documents both as "back off and
     * retry": a first sync of a large library is limited, and must not fail for it.
     */
    override suspend fun asksToSlowDown(response: HttpResponse) =
        response.status == HttpStatusCode.Forbidden && response.driveErrorReason() in RATE_LIMIT_REASONS

    override suspend fun requestedWaitSeconds(response: HttpResponse): Long? = null

    override suspend fun summaryOf(response: HttpResponse) = response.driveErrorReason()

    private val RATE_LIMIT_REASONS = setOf("userRateLimitExceeded", "rateLimitExceeded")
}

/** The `reason` of Drive's error answer, or empty where the body is not one. */
internal suspend fun HttpResponse.driveErrorReason() = try {
    driveErrorJson.decodeFromString<DriveErrorResponse>(bodyAsText()).error.errors.firstOrNull()?.reason.orEmpty()
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    ""
}

private val driveErrorJson = Json { ignoreUnknownKeys = true }
