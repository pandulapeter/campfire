/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Where a call to the click's engine that depends on what the engine plays is chosen: a start or a stop of the click,
 * a backing starting from silence or joining a playing click. The engine takes calls on a thread of its own, so its
 * playback read at once may not show the last calls yet (a start whose output is still opening, a stop not yet made), and
 * a press soon after another would be chosen for the state before it. Each decision waits until the engine has settled
 * ([Metronome.settled]) and is made one at a time, in the order they were asked for, so that every one follows the calls
 * before it, a decision's own included. Calls that depend on nothing (a stop, an update) need no decision.
 */
class ClickDecisions(
    scope: CoroutineScope,
    private val metronome: Metronome,
) {
    private val mutex = Mutex()

    /** Where the presses ([press], [toggle]) not yet decided wait, so that [cancelToggles] reaches every one of them. */
    private val toggles = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext.job))

    /** Runs [decide] with the playback every call made before it has left, and answers what it does. */
    suspend fun <T> decide(decide: (MetronomePlayback) -> T): T = mutex.withLock {
        metronome.settled()
        decide(metronome.playback.value)
    }

    /** Makes [choose] a decision of a press, dropped by [cancelToggles] while it waits. */
    fun press(choose: (MetronomePlayback) -> Unit) {
        toggles.launch { decide(choose) }
    }

    /**
     * Stops the click where it plays by the time the calls before have taken effect, else starts it with [pattern], read
     * then: two presses in a row are a start and a stop, however soon the second one comes.
     */
    fun toggle(pattern: () -> MetronomePattern) =
        press { playback -> if (playback is MetronomePlayback.Playing) metronome.stop() else metronome.start(pattern()) }

    /** Drops every [press] and [toggle] not yet decided, for a screen that stops its click as it goes, which none may start again. */
    fun cancelToggles() = toggles.coroutineContext.cancelChildren()
}
