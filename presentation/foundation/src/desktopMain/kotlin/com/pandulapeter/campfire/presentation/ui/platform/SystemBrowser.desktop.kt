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

import com.pandulapeter.campfire.data.model.library.isMicrosoftStorePackage
import com.pandulapeter.campfire.data.model.sync.SystemBrowser
import org.koin.core.annotation.Single
import java.awt.Desktop
import java.net.URI
import kotlin.concurrent.thread

/**
 * The desktop [SystemBrowser]: the same opener the links in Settings use, offered to the sync authorizer, which is
 * in a module that cannot see this one. A `@Single` found by `PresentationFoundationModule`'s component scan, the way
 * `AndroidFilePicker` is.
 */
@Single
internal class DesktopSystemBrowser : SystemBrowser {

    override fun open(url: String) = openUrl(url)
}

/**
 * Opens [url] in the system's browser and answers whether anything took it. `java.awt.Desktop` goes first, and the
 * operating system's own command is what is left - both where AWT has no desktop to speak of, which is a Linux
 * session without the GNOME libraries it looks for, and where it has one that fails, as `browse` does on a machine
 * with no default browser registered. On macOS and Windows an address that is not a web page (the system's settings)
 * skips `browse`, which hands every address to the default browser: on a Mac one that cannot open it shows an error of
 * its own before `browse` fails, and on Windows it opens an empty page, while `open` and the shell's protocol handler
 * pass it to the app that claims its scheme.
 *
 * A store's listing (the app's own, for an update or a rating) opens in the store's app instead ([openStoreListing]): on
 * macOS always, on Windows in the Microsoft Store build only; a Windows build installed from the website keeps the web
 * page, as every other address does.
 */
fun openUrl(url: String): Boolean {
    val storeAppUri = when {
        isMacOs -> macAppStoreAppUri(url)
        isWindows && isMicrosoftStorePackage -> microsoftStoreAppUri(url)
        else -> null
    } ?: return openInBrowser(url)
    // Asking for the store's scheme and waiting for the launch to be taken costs up to a second, which a click must
    // not hold the window for; the fallback, the browser, practically never answers false on macOS and Windows anyway.
    thread(name = "Store listing", isDaemon = true) {
        openStoreListing(
            url = url,
            storeAppUri = storeAppUri,
            isStoreSchemeRegistered = { isMacOs || isMicrosoftStoreSchemeRegistered() },
            launchInStoreApp = if (isMacOs) ::launchInMacAppStoreApp else ::launchInMicrosoftStoreApp,
            openInBrowser = ::openInBrowser,
        )
    }
    return true
}

private fun openInBrowser(url: String) = (!isSystemAddress(url) && openWithAwt(url)) || openWithSystemCommand(url)

private fun isSystemAddress(url: String) = (isMacOs || isWindows) && !url.startsWith("http://") && !url.startsWith("https://")

/** `getDesktop` throws where `isDesktopSupported` says no, so it is only asked for after that has said yes. */
private fun openWithAwt(url: String) = try {
    val desktop = if (Desktop.isDesktopSupported()) Desktop.getDesktop().takeIf { it.isSupported(Desktop.Action.BROWSE) } else null
    desktop?.browse(URI(url))
    desktop != null
} catch (exception: Exception) {
    println("Could not open $url through java.awt.Desktop: ${exception.message}")
    false
} catch (error: LinkageError) {
    // The desktop peer loads native libraries the first time it is asked for, and one that does not link is an
    // Error rather than an Exception. This runs inside a click handler, where either would close the window.
    println("Could not open $url through java.awt.Desktop: ${error.message}")
    false
}

private fun openWithSystemCommand(url: String) = try {
    val command = when {
        isMacOs -> arrayOf("open", url)
        isWindows -> arrayOf("rundll32", "url.dll,FileProtocolHandler", url)
        else -> arrayOf("xdg-open", url)
    }
    // Discarded rather than piped: xdg-open may become the browser itself, which then writes its log into a pipe
    // nobody reads and stops once that is full.
    ProcessBuilder(*command)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)
        .start()
    true
} catch (exception: Exception) {
    println("Could not open $url: ${exception.message}")
    false
}
