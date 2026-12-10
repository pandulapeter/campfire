/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The engine's one [AccompanimentRenderer], whose sounds are kept across sessions and let go [RENDERER_RELEASE_MILLIS]
 * after the output closes. Called on the engine's [confined] coroutine only.
 */
internal class RendererKeeper(
    private val scope: CoroutineScope,
    private val confined: CoroutineDispatcher,
    private val createRenderer: (sampleRate: Int) -> AccompanimentRenderer,
) {
    private var renderer: AccompanimentRenderer? = null
    private var releaseJob: Job? = null

    fun rendererFor(sampleRate: Int) = renderer?.takeIf { it.sampleRate == sampleRate } ?: createRenderer(sampleRate).also { renderer = it }

    /** Cancels a release pending, for a session that starts. */
    fun keep() {
        releaseJob?.cancel()
        releaseJob = null
    }

    /** Lets the rendered sounds go once the output has stayed closed for a while: tens of megabytes for a long backing. */
    fun releaseLater() {
        releaseJob?.cancel()
        releaseJob = scope.launch(confined) {
            delay(RENDERER_RELEASE_MILLIS)
            renderer = null
            releaseJob = null
        }
    }

    private companion object {
        const val RENDERER_RELEASE_MILLIS = 60_000L
    }
}
