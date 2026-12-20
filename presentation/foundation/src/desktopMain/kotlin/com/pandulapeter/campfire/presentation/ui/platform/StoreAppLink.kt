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

import java.util.concurrent.TimeUnit

/**
 * The web page and the store app's address [url] opens at, the page being where the store's app cannot take it
 * ([openStoreListing]), or null where [url] is not a store's address on this system. On macOS the App Store listing. On
 * Windows the Store's own `ms-windows-store:` addresses (the request for a rating) on any build, since nothing but the
 * Store app opens them and an unclaimed scheme shows "Pick an app", and the https listing in the Store's build only: a
 * build installed from the website keeps the web page, as every other address does.
 */
internal fun storeLaunchOf(url: String, isMacOs: Boolean, isWindows: Boolean, isMicrosoftStorePackage: Boolean): Pair<String, String>? = when {
    isMacOs -> macAppStoreAppUri(url)?.let { url to it }
    !isWindows -> null
    url.startsWith(MICROSOFT_STORE_SCHEME) -> Distribution.MICROSOFT_STORE.listingUrl?.let { it to url }
    isMicrosoftStorePackage -> microsoftStoreAppUri(url)?.let { url to it }
    else -> null
}

/**
 * The Store app's own address of the Microsoft Store listing [url] names (`ms-windows-store://pdp/?ProductId=…`, the
 * form Microsoft documents for a product page), or null for any other address. A browser given the https listing
 * shows a web page that can only send the user on to the Store app with one more press.
 */
internal fun microsoftStoreAppUri(url: String): String? = MICROSOFT_STORE_LISTING.matchEntire(url)
    ?.groupValues
    ?.get(1)
    ?.let { productId -> "ms-windows-store://pdp/?ProductId=$productId" }

/**
 * The App Store app's own address of the App Store listing [url] names, or null for any other address. macOS hands the
 * https listing to the default browser, and only Safari passes it on to the App Store.
 */
internal fun macAppStoreAppUri(url: String): String? =
    if (url.startsWith(APP_STORE_LISTING_PREFIX)) "macappstore://${url.removePrefix("https://")}" else null

/**
 * Opens a store's listing in the store's app under [storeAppUri], or, where that app cannot take it, [url] in the
 * browser. The https page stays the fallback because the Microsoft Store app can be missing (removed, or never there,
 * as on LTSC editions), and a launch of a scheme nothing claims shows Windows' "Pick an app" dialog while reporting
 * success: so the scheme's registration is asked first, and the launch is not trusted to tell.
 */
internal fun openStoreListing(
    url: String,
    storeAppUri: String,
    isStoreSchemeRegistered: () -> Boolean,
    launchInStoreApp: (String) -> Boolean,
    openInBrowser: (String) -> Boolean,
): Boolean {
    when {
        !isStoreSchemeRegistered() -> println("Store listing: no app claims the store's scheme, opening the web page")
        launchInStoreApp(storeAppUri) -> {
            println("Store listing: opened in the store's app")
            return true
        }
        else -> println("Store listing: the store's app did not take it, opening the web page")
    }
    return openInBrowser(url)
}

/**
 * Whether the Store's scheme has a handler. The Store package registers it per user when it is installed for them and
 * takes it away with itself, so its key is the question; Java has no registry API, and `reg` answers 1 for a missing key.
 */
internal fun isMicrosoftStoreSchemeRegistered() = runAndWait("reg", "query", "HKCR\\ms-windows-store", "/v", "URL Protocol")

/**
 * Hands [uri] to the scheme's handler and answers whether `rundll32` ran. It exits with 0 within a second even for a
 * scheme nothing claims, starting "Pick an app" as a process of its own, so only [isMicrosoftStoreSchemeRegistered]
 * keeps that dialog away; this answers false only where the command itself could not run.
 */
internal fun launchInMicrosoftStoreApp(uri: String) = runAndWait("rundll32", "url.dll,FileProtocolHandler", uri)

/** Hands [uri] to the App Store app; `open` waits for the launch, and exits with 1 for a scheme nothing claims. */
internal fun launchInMacAppStoreApp(uri: String) = runAndWait("/usr/bin/open", uri)

private fun runAndWait(vararg command: String) = try {
    val process = ProcessBuilder(*command)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
    process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0
} catch (exception: Exception) {
    println("Store listing: ${command.first()} could not run: ${exception.message}")
    false
}

private val MICROSOFT_STORE_LISTING = Regex("https://apps\\.microsoft\\.com/detail/([A-Za-z0-9]+)/?(?:\\?.*)?")

private const val MICROSOFT_STORE_SCHEME = "ms-windows-store:"

private const val APP_STORE_LISTING_PREFIX = "https://apps.apple.com/"

private const val COMMAND_TIMEOUT_SECONDS = 10L
