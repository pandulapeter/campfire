/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

/**
 * Has the system's full screen of a window follow what the app wants of it, where the user can leave it by the system's own
 * means and the system takes its time over a change.
 *
 * Only a full screen asked for here is ever left again: one the window was already in is the user's, and stays as it was. One
 * that ends unasked while the app wants it, whoever asked for it, was left by the user, which [onLeft] is told. Nothing is asked
 * for while the last request is still being carried out, since macOS ignores what it hears during its animation; what is wanted
 * by then is asked for once it has ended.
 *
 * @param request Asks the system to fill the screen, or to stop. Its outcome is told to [onSystemChanged], or to [onRefused].
 */
class SystemFullscreenFollower(
    isFilled: Boolean,
    private val request: (isFilled: Boolean) -> Unit,
    private val onLeft: () -> Unit,
) {
    private var isFilled = isFilled
    private var isWanted = false
    private var state = State.NOT_OWNED

    /** Whether [follow] would ask the system for a change, which the window then gets another size by. */
    fun asksFor(isWanted: Boolean) = if (isWanted) state == State.NOT_OWNED && !isFilled else state == State.OWNED

    /** Follows whether the app wants the screen filled. */
    fun follow(isWanted: Boolean) {
        this.isWanted = isWanted
        if (!asksFor(isWanted)) return
        state = if (isWanted) State.ENTERING else State.LEAVING
        request(isWanted)
    }

    /** Told that the window fills the screen now, or that it no longer does, once the change is over. */
    fun onSystemChanged(isFilled: Boolean) {
        if (this.isFilled == isFilled) return
        this.isFilled = isFilled
        val previous = state
        val isLeftByUser = !isFilled && (previous == State.OWNED || previous == State.NOT_OWNED && isWanted)
        state = if (isFilled && previous == State.ENTERING) State.OWNED else if (isFilled) previous else State.NOT_OWNED
        if (isLeftByUser) onLeft() else follow(isWanted)
    }

    /**
     * Told that the system did not do as it was last asked, or has let the time for it pass: the app goes on without, and
     * its next wish asks again. Nothing where the request was carried out.
     */
    fun onRefused() {
        if (state == State.ENTERING) state = State.NOT_OWNED else if (state == State.LEAVING) state = State.OWNED
    }

    private enum class State { NOT_OWNED, ENTERING, OWNED, LEAVING }
}
