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
import com.pandulapeter.campfire.data.model.library.desktopDataDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Where every way out of the app ends, once the editor's unsaved text has been dealt with. The window goes at once, and
 * the process a little later: an import that is being written, and then the sync run an edit made just before asked for,
 * or one that is going, are let finish first ([settle], bounded). From the moment the app decides to go, another process's
 * files are not accepted any more: this one would only acknowledge them and exit. The lock stays until the process is
 * gone, so a newcomer waits for it, for longer than this bounded wait ([claimSingleInstance]).
 *
 * macOS starts no newcomer for a file or a link opened meanwhile but sends it to this process, so one that arrives keeps
 * the app open after all, once everything has settled as for any exit ([RequestsWhileLeaving]).
 *
 * @param settle `CampfireViewModel.settleSynchronizationBeforeExit`, answering whether the process is to end.
 * @param onActivated See [claimSingleInstance].
 */
internal class DesktopExit(
    private val scope: CoroutineScope,
    private val settle: suspend (isCalledOff: () -> Boolean) -> Boolean,
    private val onActivated: (arguments: List<String>) -> Unit,
) {

    /** Whether the app is on its way out, its window hidden. */
    var isLeaving by mutableStateOf(false)
        private set

    /** What tells everyone who asked for the exit under way that it was called off. */
    private val stays = mutableListOf<() -> Unit>()

    /** Ends the process with [end], or calls [stay] where the exit is called off instead. */
    fun leave(end: () -> Unit, stay: () -> Unit) {
        stays += stay
        if (isLeaving) return
        isLeaving = true
        RequestsWhileLeaving.startHolding()
        stopListeningForOtherInstances()
        scope.launch { if (settle(RequestsWhileLeaving::hasAny)) end() else callOff() }
    }

    private fun callOff() {
        println("Exit called off: a file or a link was opened while leaving.")
        stays.forEach { it() }
        stays.clear()
        startListeningForOtherInstances(dataDirectory = desktopDataDirectory(), onActivated = onActivated)
        isLeaving = false
        RequestsWhileLeaving.release()
        // Brings the window forward, as another process handing over does.
        onActivated(emptyList())
    }
}
