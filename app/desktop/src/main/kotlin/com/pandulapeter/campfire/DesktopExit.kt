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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Every way out of the app, and the one way in for whatever asks for it from outside: a file, a link, or the Dock icon on
 * macOS, and another process handing over ([claimSingleInstance]). They meet here because an exit takes a while: a save is
 * waited for and a question may be asked, then the window goes, and the process only once everything has settled. Whoever
 * asks for Campfire meanwhile is sent to this process, no other being started. So what there is to open is held from the
 * moment an exit is asked for, and opened, in its order, once no exit is under way: never by cutting the settling short,
 * but by having the app come back where the process would have ended.
 *
 * Created before anything is listened to, and touched on the main thread but for [open] and [show].
 *
 * @param comeForward Brings the window in front of the others.
 * @param confirm Waits for what an exit has to wait for with the window still there, and asks what it has to ask. Answers
 *   whether to leave.
 * @param settle Lets everything finish that must before the process ends, and then asks `isCalledOff` once: a no is final,
 *   nothing being taken from then on. Answers whether the process is to end.
 */
internal class DesktopExit(
    private val comeForward: () -> Unit,
    private val confirm: suspend () -> Boolean,
    private val settle: suspend (isCalledOff: () -> Boolean) -> Boolean,
) {

    private enum class Stage { SHOWN, LEAVING, ENDING }

    /** Guarded by [held], as that and [exitCount] are, since another process's hand-over arrives on a thread of its own. */
    private var stage = Stage.SHOWN

    /** The exits asked for and neither cancelled nor called off yet, those still to be confirmed included. */
    private var exitCount = 0

    /** What was asked for since an exit was, to be done once none is under way. */
    private val held = mutableListOf<() -> Unit>()

    /** What tells those who asked for the confirmed exits that they were called off. */
    private val stays = mutableListOf<() -> Unit>()

    /** Whether the app is on its way out, its window hidden. */
    var isLeaving by mutableStateOf(false)
        private set

    /**
     * Does [action], which opens a file or a link, at once, or once no exit is under way: opened behind a question, it would
     * be dropped without a word by the exit that follows. It must not block, since others wait for it.
     *
     * @return False where the process is already ending and takes nothing any more.
     */
    fun open(action: () -> Unit) = take(isHeld = { stage == Stage.LEAVING || exitCount > 0 }, action = action)

    /**
     * [open] for being asked for with nothing to open, whose [action] only shows the window. One that is still there needs no
     * more, and looking for the question it asks does not answer it: only once it is gone is the app kept open.
     */
    fun show(action: () -> Unit) = take(isHeld = { stage == Stage.LEAVING }, action = action)

    private inline fun take(isHeld: () -> Boolean, noinline action: () -> Unit): Boolean = synchronized(held) {
        if (stage == Stage.ENDING) return false
        if (isHeld()) held += action else action()
        true
    }

    /**
     * Leaves the app: ends the process with [end], or calls [stay] where the user chose to stay, by the answer to a question
     * or by asking for the app meanwhile. An exit confirmed while one is under way (Cmd+Q after the window was closed) joins
     * it, and goes with it or stays with it.
     */
    suspend fun leave(end: () -> Unit, stay: () -> Unit) {
        synchronized(held) { exitCount++ }
        if (!confirm()) {
            stay()
            synchronized(held) { exitOver(count = 1) }
            return
        }
        stays += stay
        if (isLeaving) return
        isLeaving = true
        synchronized(held) { stage = Stage.LEAVING }
        if (settle(::isCalledOff)) end() else comeBack()
    }

    /** Decided under the lock, so that nothing is taken between the answer and the process ending. */
    private fun isCalledOff() = synchronized(held) {
        if (held.isEmpty()) stage = Stage.ENDING
        held.isNotEmpty()
    }

    private fun comeBack() {
        println("Exit called off: Campfire was asked for while leaving.")
        val count = stays.size
        stays.forEach { it() }
        stays.clear()
        isLeaving = false
        comeForward()
        synchronized(held) {
            stage = Stage.SHOWN
            exitOver(count)
        }
    }

    /** Called under the lock, so that nothing asked for from now on overtakes what was held. */
    private fun exitOver(count: Int) {
        exitCount -= count
        if (exitCount > 0 || stage != Stage.SHOWN) return
        held.forEach { it() }
        held.clear()
    }
}
