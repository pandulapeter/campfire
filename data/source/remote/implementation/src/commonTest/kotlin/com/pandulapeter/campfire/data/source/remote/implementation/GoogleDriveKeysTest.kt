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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The encoded literals are what the build script writes (Base64 of the reversed UTF-8 bytes), so a change to either side
 * of the encoding fails here rather than in a published build that cannot sign in.
 */
class GoogleDriveKeysTest {

    @Test
    fun `a key the build encoded decodes to the value in local properties`() =
        assertEquals(expected = "AIza-test_key", actual = decodeBuildKey("eWVrX3RzZXQtYXpJQQ=="))

    @Test
    fun `an empty value decodes to an empty one`() = assertEquals(expected = "", actual = decodeBuildKey(""))

    @Test
    fun `a desktop client with its id and secret and key is complete`() {
        val keys = GoogleDriveKeys(clientId = "id", encodedClientSecret = "dGVyY2Vz", encodedApiKey = "eWVr")
        assertEquals(expected = "secret", actual = keys.clientSecret)
        assertEquals(expected = "key", actual = keys.apiKey)
        assertTrue(keys.isComplete)
    }

    @Test
    fun `android needs only the key`() {
        val keys = GoogleDriveKeys(clientId = null, encodedClientSecret = null, encodedApiKey = "eWVr")
        assertNull(keys.clientSecret)
        assertTrue(keys.isComplete)
    }

    @Test
    fun `a platform missing any of its values is incomplete`() {
        assertFalse(GoogleDriveKeys(clientId = "id", encodedClientSecret = "", encodedApiKey = "eWVr").isComplete)
        assertFalse(GoogleDriveKeys(clientId = "", encodedClientSecret = null, encodedApiKey = "eWVr").isComplete)
        assertFalse(GoogleDriveKeys(clientId = null, encodedClientSecret = null, encodedApiKey = "").isComplete)
    }
}
