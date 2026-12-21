/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.source.remote.implementation.SyncRedirectScheme
import kotlin.test.Test
import kotlin.test.assertEquals

class OpenedAddressTest {

    private val link = checkNotNull(ShareLinks.parse(PAYLOAD))

    private fun viewed(address: String?) = openedAddress(action = VIEW, address = address, redirectScheme = SyncRedirectScheme.Default)

    @Test
    fun `a shared link is read in every form a browser opens it in`() {
        listOf(
            "https://campfire-songbook.com/s/#$PAYLOAD",
            "campfire://s/$PAYLOAD",
            // Facebook's browser, which adds its own query: to the landing page's https form, and to the scheme's.
            "https://campfire-songbook.com/s/?fbclid=IwSU9FWAWW_abc-1#$PAYLOAD",
            "campfire://s/$PAYLOAD?fbclid=IwSU9FWAWW_abc-1",
        ).forEach { assertEquals(OpenedAddress.ShareLink(link), viewed(it), it) }
    }

    @Test
    fun `an address in a link's form that reads as none only brings the app forward`() {
        listOf(
            "https://campfire-songbook.com/s/",
            "https://campfire-songbook.com/s/?fbclid=IwSU9FWAWW_abc-1",
            "campfire://s/",
            "campfire://s/2.site.setlist.cut-short",
        ).forEach { assertEquals(OpenedAddress.UnreadableShareLink, viewed(it), it) }
    }

    @Test
    fun `the sign-in redirect is told from the app's own links by this build's scheme`() {
        assertEquals(OpenedAddress.SyncRedirect(REDIRECT), viewed(REDIRECT))
        assertEquals(
            OpenedAddress.AppLink(REDIRECT),
            openedAddress(action = VIEW, address = REDIRECT, redirectScheme = SyncRedirectScheme("campfire-debug")),
        )
    }

    @Test
    fun `any other address on the app's scheme is one of its own links`() {
        listOf("campfire://songs", "CAMPFIRE://setlists", "campfire://").forEach { assertEquals(OpenedAddress.AppLink(it), viewed(it), it) }
    }

    @Test
    fun `a file and what a share carries are content`() {
        assertEquals(OpenedAddress.Content, viewed("content://com.android.providers.downloads.documents/document/42"))
        assertEquals(OpenedAddress.Content, viewed("https://campfire-songbook.com/app/#$PAYLOAD"))
        assertEquals(OpenedAddress.Content, viewed(null))
        assertEquals(OpenedAddress.Content, openedAddress(action = "android.intent.action.SEND", address = "campfire://s/$PAYLOAD", redirectScheme = SyncRedirectScheme.Default))
        assertEquals(OpenedAddress.Content, openedAddress(action = null, address = null, redirectScheme = SyncRedirectScheme.Default))
    }

    private companion object {
        const val VIEW = "android.intent.action.VIEW"
        const val REDIRECT = "campfire://oauth?code=abc"
        const val PAYLOAD = "2.site.setlist.christmas.Christmas%20by%20the%20Campfire"
    }
}
