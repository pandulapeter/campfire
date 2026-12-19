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
 * The Store app's own address of the Microsoft Store listing [url] names (`ms-windows-store://pdp/?ProductId=…`, the
 * form Microsoft documents for a product page), or null for any other address. A browser given the https listing
 * shows a web page that can only send the user on to the Store app with one more press.
 */
internal fun microsoftStoreAppUri(url: String): String? = MICROSOFT_STORE_LISTING.matchEntire(url)
    ?.groupValues
    ?.get(1)
    ?.let { productId -> "ms-windows-store://pdp/?ProductId=$productId" }

/**
 * Opens a Microsoft Store listing in the Store app under [storeAppUri], or, where the Store app cannot take it, [url] in
 * the browser as before. The https page stays the fallback because the Store app can be missing (removed, or never
 * there, as on LTSC editions), and a launch of a scheme nothing claims shows Windows' "Pick an app" dialog rather than
 * failing: so the scheme's registration is asked first, and only a launch that reports success is trusted.
 */
internal fun openStoreListing(
    url: String,
    storeAppUri: String,
    isStoreSchemeRegistered: () -> Boolean,
    launchInStoreApp: (String) -> Boolean,
    openInBrowser: (String) -> Boolean,
): Boolean {
    when {
        !isStoreSchemeRegistered() -> println("Microsoft Store listing: no app claims the Store's scheme, opening the web page")
        launchInStoreApp(storeAppUri) -> {
            println("Microsoft Store listing: opened in the Store app")
            return true
        }
        else -> println("Microsoft Store listing: the Store app did not take it, opening the web page")
    }
    return openInBrowser(url)
}

/**
 * Whether the Store's scheme has a handler. The Store package registers it per user when it is installed for them and
 * takes it away with itself, so its key is the question; Java has no registry API, and `reg` answers 1 for a missing key.
 */
internal fun isMicrosoftStoreSchemeRegistered() = runAndWait("reg", "query", "HKCR\\ms-windows-store", "/v", "URL Protocol")

/**
 * Hands [uri] to the scheme's handler and answers whether the shell reported it taken: the protocol handler exits with
 * 0 at once when it passed the address on, while for a scheme nothing claims it stays open behind the "Pick an app"
 * dialog, so one still running after the bound is a failure.
 */
internal fun launchInMicrosoftStoreApp(uri: String) = runAndWait("rundll32", "url.dll,FileProtocolHandler", uri)

private fun runAndWait(vararg command: String) = try {
    val process = ProcessBuilder(*command)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
    process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0
} catch (exception: Exception) {
    println("Microsoft Store listing: ${command.first()} could not run: ${exception.message}")
    false
}

private val MICROSOFT_STORE_LISTING = Regex("https://apps\\.microsoft\\.com/detail/([A-Za-z0-9]+)/?(?:\\?.*)?")

private const val COMMAND_TIMEOUT_SECONDS = 10L
