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

import java.awt.Window
import java.lang.reflect.Proxy
import javax.swing.RootPaneContainer

/**
 * Hears the window entering and leaving macOS full screen through `com.apple.eawt`, which, like the trackpad's gestures
 * (see `TouchpadMagnification.kt`), exists only in a JDK built for macOS and is not exported by `java.desktop`, so it is
 * reached through reflection and the macOS build starts with the `--add-exports` that opens it. The change is reported to
 * [onChanged] as the animation starts rather than once it is over, so that the content moves with the window instead of
 * jumping after it; its end is [onSettled]'s, before which macOS ignores being asked for another.
 *
 * The JDK tells a change to the first listener of a window alone, so a window has one of its own, for all of the app's.
 *
 * @return What unregisters the listener, or null where none was registered.
 */
internal fun Window.listenForMacFullScreen(onChanged: (Boolean) -> Unit = {}, onSettled: (Boolean) -> Unit = {}): (() -> Unit)? {
    val rootPane = (this as? RootPaneContainer)?.rootPane?.takeIf { isMacOs } ?: return null
    val listeners = rootPane.getClientProperty(LISTENERS_PROPERTY) as? MacFullScreenListeners
        ?: MacFullScreenListeners.of(this)?.also { rootPane.putClientProperty(LISTENERS_PROPERTY, it) }
        ?: return null
    val listener = MacFullScreenListener(onChanged = onChanged, onSettled = onSettled)
    listeners.all += listener
    return { listeners.all -= listener }
}

/** Has macOS take the window into its full screen or out of it, as the green button does. */
internal fun Window.toggleMacFullScreen() {
    try {
        val application = Class.forName("$EAWT_PACKAGE.Application")
        application.getMethod("requestToggleFullScreen", Window::class.java).invoke(application.getMethod("getApplication").invoke(null), this)
    } catch (exception: Exception) {
        println("The full screen is not available: $exception")
    }
}

private class MacFullScreenListener(val onChanged: (Boolean) -> Unit, val onSettled: (Boolean) -> Unit)

/** What the one listener the JDK knows of a window passes its notifications on to. */
private class MacFullScreenListeners {

    var all = emptyList<MacFullScreenListener>()

    private fun hear(notification: String) = when (notification) {
        "windowEnteringFullScreen" -> all.forEach { it.onChanged(true) }
        "windowExitingFullScreen" -> all.forEach { it.onChanged(false) }
        "windowEnteredFullScreen" -> all.forEach { it.onSettled(true) }
        "windowExitedFullScreen" -> all.forEach { it.onSettled(false) }
        else -> Unit
    }

    companion object {

        fun of(window: Window) = try {
            val listeners = MacFullScreenListeners()
            val listenerClass = Class.forName("$EAWT_PACKAGE.FullScreenListener")
            val listener = Proxy.newProxyInstance(listenerClass.classLoader, arrayOf(listenerClass)) { _, method, _ ->
                listeners.hear(method.name)
                null
            }
            Class.forName("$EAWT_PACKAGE.FullScreenUtilities")
                .getMethod("addFullScreenListenerTo", Window::class.java, listenerClass)
                .invoke(null, window, listener)
            listeners
        } catch (exception: Exception) {
            println("Full screen notifications are not available: $exception")
            null
        }
    }
}

private const val EAWT_PACKAGE = "com.apple.eawt"
private const val LISTENERS_PROPERTY = "campfire.fullScreenListeners"
