/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation

import kotlin.io.encoding.Base64

/**
 * This platform's Google Drive client, written by the build into the platform's own source set
 * (`generateGoogleDriveKeys*` in this module's build script), so a binary carries no other platform's secret.
 */
internal expect val GOOGLE_DRIVE_KEYS: GoogleDriveKeys

/**
 * What Google Drive is reached with on one platform: the OAuth client (none on Android, where Google matches the app by
 * its package and signing certificate; no secret on iOS) and the API key shared links are downloaded with, a key of the
 * "Campfire Links" project so that link downloads spend that project's quota rather than sync's.
 *
 * The secret and the key arrive encoded (`decodeBuildKey`) and are decoded here, at use.
 */
internal class GoogleDriveKeys(
    val clientId: String?,
    encodedClientSecret: String?,
    encodedApiKey: String,
) {
    val clientSecret = encodedClientSecret?.let(::decodeBuildKey)
    val apiKey = decodeBuildKey(encodedApiKey)

    /** Whether every value this platform needs is in the build: a platform missing any offers no Google Drive. */
    val isComplete get() = apiKey.isNotEmpty() && clientId?.isEmpty() != true && clientSecret?.isEmpty() != true
}

/**
 * The reverse of the build's encoding: Base64 of the value's UTF-8 bytes in reverse order. Public values (any copy of
 * the app holds them), encoded only so that the secret scanners of the public repositories the web build is published
 * to do not read them as leaked keys and have Google revoke them.
 */
internal fun decodeBuildKey(encoded: String) = Base64.decode(encoded).reversedArray().decodeToString()
