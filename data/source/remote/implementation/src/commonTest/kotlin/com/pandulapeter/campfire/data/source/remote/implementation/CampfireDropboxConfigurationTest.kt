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

/**
 * Dropbox matches redirect URIs character for character against the ones registered with it, so the redirect the
 * provider hands every platform's authenticator is exactly what was registered (the web's is its page, whatever this
 * names).
 */
class CampfireDropboxConfigurationTest {

    @Test
    fun `dropbox calls the store build back on campfire oauth`() =
        assertEquals(expected = "campfire://oauth", actual = redirectOf(SyncRedirectScheme.Default).uri)

    @Test
    fun `dropbox calls the android debug build back on a scheme of its own`() =
        assertEquals(expected = "campfire-debug://oauth", actual = redirectOf(SyncRedirectScheme("campfire-debug")).uri)

    @Test
    fun `dropbox calls the desktop back on its registered port in every build`() {
        assertEquals(expected = 53682, actual = redirectOf(SyncRedirectScheme.Default).desktopPort)
        assertEquals(expected = 53682, actual = redirectOf(SyncRedirectScheme("campfire-debug")).desktopPort)
    }

    private fun redirectOf(scheme: SyncRedirectScheme) = campfireDropboxConfiguration(appKey = "test-app-key", scheme = scheme).redirect
}
