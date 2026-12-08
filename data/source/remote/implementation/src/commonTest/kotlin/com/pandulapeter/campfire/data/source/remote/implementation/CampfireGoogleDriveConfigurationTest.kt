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

import com.pandulapeter.campfire.data.source.remote.api.sync.FolderDocumentMerges
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which builds offer Google Drive, and the redirect each platform's client is called back on. */
class CampfireGoogleDriveConfigurationTest {

    @Test
    fun `an iOS client is called back on its reversed id`() =
        assertEquals(
            expected = "com.googleusercontent.apps.123-abc:/oauth2redirect",
            actual = googleDriveRedirect("123-abc.apps.googleusercontent.com").uri,
        )

    @Test
    fun `a desktop client listens on any loopback port`() =
        assertEquals(expected = 0, actual = googleDriveRedirect("123-abc.apps.googleusercontent.com").desktopPort)

    @Test
    fun `android has no redirect and signs in through the platform`() =
        assertNull(campfireGoogleDriveConfiguration(ANDROID, FolderDocumentMerges.None).redirect)

    @Test
    fun `a client with a secret sends it`() =
        assertEquals(expected = "secret", actual = campfireGoogleDriveConfiguration(DESKTOP, FolderDocumentMerges.None).clientSecret)

    @Test
    fun `nothing is offered while the build does not offer google drive`() {
        assertFalse(isGoogleDriveOffered(isOffered = false, keys = DESKTOP, isPlatformAuthorizationAvailable = true))
        assertFalse(isGoogleDriveOffered(isOffered = false, keys = ANDROID, isPlatformAuthorizationAvailable = true))
    }

    @Test
    fun `a platform missing a value offers no google drive`() =
        assertFalse(isGoogleDriveOffered(isOffered = true, keys = GoogleDriveKeys("id", encodedClientSecret = "", encodedApiKey = "eWVr"), isPlatformAuthorizationAvailable = false))

    @Test
    fun `a client with every value is offered`() =
        assertTrue(isGoogleDriveOffered(isOffered = true, keys = DESKTOP, isPlatformAuthorizationAvailable = false))

    @Test
    fun `android is offered only where play services answer`() {
        assertTrue(isGoogleDriveOffered(isOffered = true, keys = ANDROID, isPlatformAuthorizationAvailable = true))
        assertFalse(isGoogleDriveOffered(isOffered = true, keys = ANDROID, isPlatformAuthorizationAvailable = false))
    }

    private companion object {
        val DESKTOP = GoogleDriveKeys(clientId = "123-abc.apps.googleusercontent.com", encodedClientSecret = "dGVyY2Vz", encodedApiKey = "eWVr")
        val ANDROID = GoogleDriveKeys(clientId = null, encodedClientSecret = null, encodedApiKey = "eWVr")
    }
}
