/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.update

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.source.remote.api.LatestVersionRemoteSource
import com.pandulapeter.campfire.data.source.remote.implementation.network.HttpClientHolder
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import org.koin.core.annotation.Single

/**
 * Asks `campfire-songbook.com/latest/<platform>/<versionName>.json`, the file the website's `live-versions.yml` writes for
 * every platform and released version, once, with the client's defaults only and a short bound on the whole exchange: a
 * check nobody waits for has no reason to hold a connection open. Any `Throwable` but a cancellation is no answer
 * having arrived, since the browser reports a failed `fetch` as a `kotlin.Error`.
 */
@Single
internal class LatestVersionRemoteSourceImpl(
    private val httpClientHolder: HttpClientHolder,
    private val logger: Logger,
) : LatestVersionRemoteSource {

    override suspend fun loadLatestVersion(platform: UpdatePlatform, versionName: String): LatestVersionAnswer = try {
        val response = httpClientHolder.client().get(latestVersionUrl(platform, versionName)) {
            timeout { requestTimeoutMillis = TIMEOUT_MILLIS }
        }
        val version = if (response.status.isSuccess()) {
            latestVersionOf(response.bodyAsText()).also { if (it == null) logger.log("Update check: the answer did not parse") }
        } else {
            logger.log("Update check: answered ${response.status.value}")
            null
        }
        if (version == null) LatestVersionAnswer.NoVersion else LatestVersionAnswer.Version(version)
    } catch (exception: CancellationException) {
        throw exception
    } catch (throwable: Throwable) {
        logger.log("Update check: no answer (${throwable::class.simpleName})")
        LatestVersionAnswer.Unreachable
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
