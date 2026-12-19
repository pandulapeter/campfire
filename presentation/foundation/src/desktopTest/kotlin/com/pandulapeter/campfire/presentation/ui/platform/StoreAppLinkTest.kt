/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StoreAppLinkTest {

    private val listing = Distribution.MICROSOFT_STORE.listingUrl!!
    private val storeAppUri = "ms-windows-store://pdp/?ProductId=9MSR62F288M1"

    @Test
    fun `the Microsoft Store listing becomes the Store app’s product page`() {
        assertEquals(storeAppUri, microsoftStoreAppUri(listing))
        assertEquals(storeAppUri, microsoftStoreAppUri("$listing?hl=en-us&gl=US"))
    }

    @Test
    fun `the Mac App Store listing becomes the App Store app’s product page`() {
        assertEquals("macappstore://apps.apple.com/app/id6815160850", macAppStoreAppUri(Distribution.MAC_APP_STORE.listingUrl!!))
    }

    @Test
    fun `no other address has an App Store app address`() {
        assertNull(macAppStoreAppUri("https://campfire-songbook.com"))
        assertNull(macAppStoreAppUri(listing))
        assertNull(macAppStoreAppUri("http://apps.apple.com/app/id6815160850"))
        assertNull(macAppStoreAppUri("https://apps.apple.com.example.com/app/id6815160850"))
    }

    @Test
    fun `no other address has a Store app address`() {
        assertNull(microsoftStoreAppUri("https://github.com/pandulapeter/campfire/releases/latest"))
        assertNull(microsoftStoreAppUri(Distribution.MAC_APP_STORE.listingUrl!!))
        assertNull(microsoftStoreAppUri("http://apps.microsoft.com/detail/9MSR62F288M1"))
        assertNull(microsoftStoreAppUri("https://apps.microsoft.com.example.com/detail/9MSR62F288M1"))
    }

    @Test
    fun `the request for a rating goes to the Store app on any Windows, with the listing as the fallback`() {
        val review = Distribution.MICROSOFT_STORE.reviewUrl!!

        assertEquals(listing to review, storeLaunchOf(review, isMacOs = false, isWindows = true, isMicrosoftStorePackage = false))
        assertEquals(listing to review, storeLaunchOf(review, isMacOs = false, isWindows = true, isMicrosoftStorePackage = true))
        assertNull(storeLaunchOf(review, isMacOs = false, isWindows = false, isMicrosoftStorePackage = false))
    }

    @Test
    fun `the listing opens in the Store app only from the Store’s own build`() {
        assertEquals(listing to storeAppUri, storeLaunchOf(listing, isMacOs = false, isWindows = true, isMicrosoftStorePackage = true))
        assertNull(storeLaunchOf(listing, isMacOs = false, isWindows = true, isMicrosoftStorePackage = false))
    }

    @Test
    fun `a launch the Store app takes opens no web page`() {
        val opened = mutableListOf<String>()

        assertTrue(open(isRegistered = true, launch = { opened += it; true }, opened = opened))
        assertEquals(listOf(storeAppUri), opened)
    }

    @Test
    fun `a launch the Store app does not take opens the web page`() {
        val opened = mutableListOf<String>()

        open(isRegistered = true, launch = { opened += it; false }, opened = opened)
        assertEquals(listOf(storeAppUri, listing), opened)
    }

    @Test
    fun `without a handler for the Store’s scheme nothing is launched and the web page opens`() {
        val opened = mutableListOf<String>()

        open(isRegistered = false, launch = { opened += it; true }, opened = opened)
        assertEquals(listOf(listing), opened)
    }

    private fun open(isRegistered: Boolean, launch: (String) -> Boolean, opened: MutableList<String>) = openStoreListing(
        url = listing,
        storeAppUri = storeAppUri,
        isStoreSchemeRegistered = { isRegistered },
        launchInStoreApp = launch,
        openInBrowser = { opened += it; true },
    )
}
