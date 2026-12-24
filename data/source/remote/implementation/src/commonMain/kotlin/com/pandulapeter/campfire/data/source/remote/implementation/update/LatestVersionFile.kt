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

import com.pandulapeter.campfire.data.model.JsonBounds
import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.source.remote.implementation.network.urlEncode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The address of the update check: the platform and the running version in the path, and nothing else, since the
 * website's counts read the path alone and a query string would be something more the request carries.
 */
internal fun latestVersionUrl(platform: UpdatePlatform, versionName: String) =
    "$LATEST_VERSIONS_URL/${platform.id}/${versionName.urlEncode()}.json"

/**
 * The version an answer names and the oldest operating system it installs on, or null for one that is not the small object the website writes: the file may gain
 * other keys later, which are ignored, but an answer without a version, or one too large or nested to be that file
 * (a captive portal's page answering in its place), is no answer.
 */
internal fun latestVersionOf(body: String): LatestVersionAnswer.Version? {
    if (body.length > MAX_ANSWER_LENGTH || !JsonBounds.isWithin(body, maxTokens = MAX_ANSWER_TOKENS)) return null
    return try {
        val file = json.decodeFromString<LatestVersionFile>(body)
        file.version.trim().takeIf { it.isNotEmpty() }?.let { version ->
            LatestVersionAnswer.Version(version = version, minimumOs = file.minimumOs?.trim()?.takeIf { it.isNotEmpty() })
        }
    } catch (exception: IllegalArgumentException) {
        null
    }
}

@Serializable
private class LatestVersionFile(
    val version: String,
    val minimumOs: String? = null,
)

private val json = Json { ignoreUnknownKeys = true }

private const val LATEST_VERSIONS_URL = "https://campfire-songbook.com/latest"
private const val MAX_ANSWER_LENGTH = 16 * 1024
private const val MAX_ANSWER_TOKENS = 256
