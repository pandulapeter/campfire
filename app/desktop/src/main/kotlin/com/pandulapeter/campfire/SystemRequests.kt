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

import java.awt.Desktop
import java.awt.desktop.AppReopenedListener

/**
 * Hears what macOS asks of the app through events rather than arguments: the files ([OpenedFiles]) and `campfire://` links
 * ([openLink]) to open, and the click on its Dock icon. The click has nothing to do where the
 * window is there, since macOS brings a minimized one back by itself.
 *
 * Only macOS sends these events, and only there is this worth the price: asking `Desktop` anything starts the AWT toolkit,
 * which on Linux reads the display scale before Compose has had the chance to set it.
 *
 * The handlers are never taken away again. The JDK holds on to the files and links that arrive before the first handler is
 * registered - those the app was started for - but drops every one that finds the handler gone after that.
 */
internal fun listenForSystemRequests(desktopExit: DesktopExit) {
    if ("mac" !in System.getProperty("os.name").lowercase()) return
    val desktop = if (Desktop.isDesktopSupported()) Desktop.getDesktop() else return
    if (desktop.isSupported(Desktop.Action.APP_OPEN_FILE)) {
        desktop.setOpenFileHandler { event -> desktopExit.open { OpenedFiles.open(event.files.map { it.absolutePath }) } }
    }
    if (desktop.isSupported(Desktop.Action.APP_OPEN_URI)) {
        desktop.setOpenURIHandler { event -> desktopExit.open { openLink(event.uri.toString()) } }
    }
    if (desktop.isSupported(Desktop.Action.APP_EVENT_REOPENED)) {
        desktop.addAppEventListener(AppReopenedListener { desktopExit.show { } })
    }
}
