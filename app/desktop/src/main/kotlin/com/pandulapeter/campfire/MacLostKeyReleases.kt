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

import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.KeyEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.SwingUtilities
import javax.swing.Timer

/**
 * Tells the window of the keys let go of while macOS takes it into its full screen or out of it, whose releases never
 * arrive: the Escape or F that asked for the change is let go of during its animation, and taken for held from then on, its
 * next press would be swallowed as a repeat.
 *
 * @return What stops it, or null where the window has no such full screen.
 */
internal fun Window.releaseKeysLostToMacFullScreen(): (() -> Unit)? {
    val keysDown = KeysDown()
    val stopListening = listenForMacFullScreen(
        onSettled = {
            val settledAt = System.currentTimeMillis()
            val release = Timer(REPEAT_WAIT_MILLIS) {
                val target = mostRecentFocusOwner ?: this
                keysDown.takeUnheardSince(settledAt).forEach { code ->
                    val event = KeyEvent(target, KeyEvent.KEY_RELEASED, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED)
                    Toolkit.getDefaultToolkit().systemEventQueue.postEvent(event)
                }
            }
            release.isRepeats = false
            release.start()
        },
    ) ?: return null
    val dispatcher = KeyEventDispatcher { event ->
        if (SwingUtilities.getWindowAncestor(event.component) == this || event.component == this) keysDown.hear(event, at = System.currentTimeMillis())
        false
    }
    // Whatever takes keys for held forgets them with the window's focus by itself.
    val focusListener = object : WindowFocusListener {
        override fun windowGainedFocus(event: WindowEvent) = Unit
        override fun windowLostFocus(event: WindowEvent) = keysDown.clear()
    }
    val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    focusManager.addKeyEventDispatcher(dispatcher)
    addWindowFocusListener(focusListener)
    return {
        stopListening()
        focusManager.removeKeyEventDispatcher(dispatcher)
        removeWindowFocusListener(focusListener)
    }
}

/** The keys pressed and not heard being let go of, each with when it was last heard, a held key's repeats included. */
internal class KeysDown {

    private val heardAt = mutableMapOf<Int, Long>()

    fun hear(event: KeyEvent, at: Long) {
        // A modifier held down repeats nothing, so its silence does not say that it was let go of.
        if (event.keyCode in MODIFIERS) return
        when (event.id) {
            KeyEvent.KEY_PRESSED -> heardAt[event.keyCode] = at
            KeyEvent.KEY_RELEASED -> heardAt -= event.keyCode
        }
    }

    /** Forgets and returns the keys that have not repeated since [time], as one still held would have. */
    fun takeUnheardSince(time: Long): Set<Int> {
        val unheard = heardAt.filterValues { it < time }.keys.toSet()
        heardAt -= unheard
        return unheard
    }

    fun clear() = heardAt.clear()

    private companion object {
        val MODIFIERS = setOf(KeyEvent.VK_SHIFT, KeyEvent.VK_CONTROL, KeyEvent.VK_ALT, KeyEvent.VK_ALT_GRAPH, KeyEvent.VK_META, KeyEvent.VK_CAPS_LOCK)
    }
}

/** Longer than a held key waits between two repeats at the system's usual settings. */
private const val REPEAT_WAIT_MILLIS = 250
