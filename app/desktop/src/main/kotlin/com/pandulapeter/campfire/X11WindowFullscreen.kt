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

import java.awt.Component
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.lang.reflect.Method

/**
 * The full screen an X11 window manager gives a window (`_NET_WM_STATE_FULLSCREEN`), a Wayland desktop's too, where the app
 * is an X11 one. AWT's own is exclusive, and throws as it is left on a screen unplugged; this one takes the window as it is,
 * and back to where it was, maximized or not. The JDK asks for the window's other states by the same call, but offers none
 * for this one, so it is reached by reflection, `java.desktop`'s packages opened to it by the build. With no window manager
 * there is none.
 */
internal class X11WindowFullscreen private constructor(private val window: Window, private val protocol: Any) : WindowFullscreen {

    private val atomClass = Class.forName("$X11_PACKAGE.XAtom")
    private val fullscreenAtom = protocol.javaClass.getDeclaredField("XA_NET_WM_STATE_FULLSCREEN").apply { isAccessible = true }.get(protocol)
    private val requestState = accessible(protocol.javaClass.getMethod("requestState", Class.forName("$X11_PACKAGE.XWindow"), atomClass, Boolean::class.java))
    private val getStates = accessible(Class.forName("$X11_PACKAGE.XWindowPeer").getMethod("getNETWMState"))
    private val contains = accessible(getStates.returnType.getMethod("contains", atomClass))
    private val componentAccessor = Class.forName("sun.awt.AWTAccessor").getMethod("getComponentAccessor").invoke(null)
    private val getPeer = Class.forName("sun.awt.AWTAccessor\$ComponentAccessor").getMethod("getPeer", Component::class.java)

    override val isFilled get() = peer()?.let { contains.invoke(getStates.invoke(it), fullscreenAtom) } == true

    override fun fill(isFilled: Boolean) {
        peer()?.let { requestState.invoke(protocol, it, fullscreenAtom, isFilled) }
    }

    /** The window manager resizes the window with either change, and has set its state by then. */
    override fun listen(onChanged: (Boolean) -> Unit): () -> Unit {
        val listener = object : ComponentAdapter() {
            override fun componentResized(event: ComponentEvent) = onChanged(isFilled)
        }
        window.addComponentListener(listener)
        return { window.removeComponentListener(listener) }
    }

    private fun peer(): Any? = getPeer.invoke(componentAccessor, window)

    companion object {

        /** Null where no window manager runs, and in a JDK that has none of it, or keeps it to itself. */
        fun of(window: Window) = try {
            val protocol = Class.forName("$X11_PACKAGE.XWM").run {
                val windowManager = accessible(getDeclaredMethod("getWM")).invoke(null)
                accessible(getDeclaredMethod("getNETProtocol")).invoke(windowManager)
            }
            if (protocol == null) println("No window manager runs, so a song does not fill the screen")
            protocol?.let { X11WindowFullscreen(window, it) }
        } catch (exception: Exception) {
            println("The window manager's full screen is not available: $exception")
            null
        }

        private fun accessible(method: Method) = method.apply { isAccessible = true }

        private const val X11_PACKAGE = "sun.awt.X11"
    }
}
