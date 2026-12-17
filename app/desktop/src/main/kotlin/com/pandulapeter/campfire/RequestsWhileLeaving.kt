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

/**
 * The files and links macOS sends this process while it is on its way out, its window already hidden: the system opens
 * them in the process that still runs rather than starting another, and the import takes no batch of a leaving app. They
 * are held from the moment the app decides to go, and any of them calls the exit off once it has settled, when they are
 * opened as if they had arrived then. An exit nothing calls off ends the process, and this with it.
 */
internal object RequestsWhileLeaving {

    private var held: MutableList<() -> Unit>? = null

    /** Runs [open] at once, or once the exit under way has been called off for it. Safe to call from any thread. */
    fun deliver(open: () -> Unit) {
        val isHeld = synchronized(this) { held?.add(open) == true }
        if (!isHeld) open()
    }

    fun startHolding() = synchronized(this) { held = mutableListOf() }

    fun hasAny() = synchronized(this) { !held.isNullOrEmpty() }

    /** Opens what was held, in order, and holds nothing from then on. */
    fun release() {
        val requests = synchronized(this) { held.also { held = null } }
        requests?.forEach { it() }
    }
}
