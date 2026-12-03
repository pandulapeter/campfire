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
import com.pandulapeter.campfire.presentation.ui.navigation.AppLinks
import com.pandulapeter.campfire.presentation.ui.navigation.BrowserRoutes
import java.io.File

/**
 * Whether a command line argument is an address rather than a file. Only one with a scheme is: `ShareLinks` also reads
 * a bare payload, which a relative file name such as `2.cho` would pass for (a link from a newer version).
 */
private fun isAddress(argument: String) = argument.startsWith("campfire:", ignoreCase = true) || argument.startsWith("https:", ignoreCase = true)

/**
 * The arguments as another process can take them: paths made absolute, since the two processes do not share a working
 * directory, and addresses untouched, which `File` would turn into a path under the working directory.
 */
internal fun List<String>.withAbsolutePaths() = map { argument -> if (isAddress(argument)) argument else File(argument).absolutePath }

/**
 * Sends the files among the arguments this process was started with, or another process handed over, to [OpenedFiles],
 * and the Campfire links to [openLink]. An address that is not a Campfire link is dropped, never opened as a file.
 */
internal fun openLaunchArguments(arguments: List<String>) {
    val (addresses, paths) = arguments.partition(::isAddress)
    OpenedFiles.open(paths)
    addresses.forEach(::openLink)
}

/**
 * Sends a shared link, in any of its forms, to [SharedLinks], and any other `campfire://` address, one of the app's own
 * links, to [OpenedAppLinks]. A shared link too broken to read is dropped rather than taken for an app link, which would
 * open the home screen for it. Paste a song is no link of the desktop's: any web page can open one, and none has a reason
 * to have the clipboard read.
 */
internal fun openLink(address: String) {
    if (ShareLinks.isLinkAddress(address)) {
        ShareLinks.parse(address)?.let(SharedLinks::open)
    } else if (address.startsWith(APP_LINK_PREFIX, ignoreCase = true)) {
        if (AppLinks.pathOf(address)?.let(BrowserRoutes.LinkAction::of) == BrowserRoutes.LinkAction.PASTE_SONG) {
            println("App link ignored: Paste a song.")
        } else {
            OpenedAppLinks.open(address)
        }
    } else {
        ShareLinks.parse(address)?.let(SharedLinks::open)
    }
}

private const val APP_LINK_PREFIX = "campfire://"
