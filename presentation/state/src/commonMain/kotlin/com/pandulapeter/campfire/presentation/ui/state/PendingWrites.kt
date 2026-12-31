/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import androidx.compose.runtime.mutableStateListOf
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.playing.PendingOverrides
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Every value of one view model that waits for its debounce before it is written, so that none can be made that the way
 * out does not write: a debounced preference exists only through [preference], a file of its own through [write], and the tempo and capo overrides register
 * themselves ([register]). [flushAll] and [takeAll] are what leaving the app writes.
 *
 * @param delayMillis How long a value has to hold still before it is written.
 * @param writePreferences The write a debounced preference saves itself with, `UpdateUserPreferencesUseCase`.
 * @param storePreferences Writes the preferences whose last write failed, `StoreUserPreferencesUseCase`: tried as the app
 *   leaves the front ([flushAll]) and comes back to it ([onAppStarted]), as nothing else would until another one changes.
 * @param awaitLaunchedWrites Waits for the writes that are past waiting, `MessageSink.awaitWrites`.
 */
class PendingWrites(
    private val scope: CoroutineScope,
    val delayMillis: Long,
    private val writePreferences: PreferencesWrite,
    private val storePreferences: suspend () -> Unit,
    private val awaitLaunchedWrites: suspend () -> Unit,
) {
    private val preferences = mutableListOf<DebouncedPreference<*>>()
    private val overrides = mutableListOf<PendingOverrides<*>>()
    private val writes = mutableListOf<DebouncedWrite<*>>()
    private val held = mutableStateListOf<HeldWrite>()

    /** Whether a screen keeps something to itself that is written nowhere yet, as the snapshots it is read in have it. */
    val isHoldingUnwritten get() = held.any { it.isUnwritten() }

    /** A debounced preference, saving itself once it holds still, and flushed by [flushAll]. */
    fun <T : Any> preference(apply: UserPreferences.(T) -> UserPreferences) = DebouncedPreference(apply).also {
        it.start(scope, delayMillis, writePreferences)
        preferences += it
    }

    /** A debounced write of a file of its own ([DebouncedWrite]), written once it holds still, and by [flushAll]. */
    fun <T : Any> write(save: suspend (T) -> Unit) = DebouncedWrite(save).also {
        it.start(scope, delayMillis)
        writes += it
    }

    /** Registers the tempo or capo overrides, whose writes [flushAll] takes too. */
    fun register(overrides: PendingOverrides<*>) {
        this.overrides += overrides
    }

    /**
     * Holds [write], which writes what a screen keeps to itself until it is left (the strokes being drawn on a song) and
     * answers for its own failure: run by [flushAll] each time, until the function returned is called. [isUnwritten], read from
     * snapshot state, says whether it would write anything: a web page is closed before a write is done, so it asks first.
     */
    fun hold(isUnwritten: () -> Boolean, write: suspend () -> Unit): () -> Unit {
        val heldWrite = HeldWrite(isUnwritten, write)
        held += heldWrite
        return { held -= heldWrite }
    }

    /**
     * Takes the overrides' waiting writes at once, cancelling their debounces, and returns what writes everything that
     * is waiting: the preferences in one read-modify-write (`DebouncedPreference.flushAll`) and whatever of them an earlier
     * write could not store, then the overrides, what screens hold, and last the overrides set by steps that waited for their
     * turn behind a write under way (`PlayingOverrides`). For a scope that is being cancelled, which has
     * to take the overrides before it goes and write them on another.
     */
    fun takeAll(): suspend () -> Unit {
        val waitingOverrides = overrides.map { it.takeWaiting() }
        val waitingWrites = writes.map { it.takeWaiting() }
        val heldWrites = held.toList()
        return {
            DebouncedPreference.flushAll(*preferences.toTypedArray(), write = writePreferences)
            storePreferences()
            waitingOverrides.forEach { it() }
            waitingWrites.forEach { it() }
            heldWrites.forEach { it.write() }
            awaitLaunchedWrites()
            overrides.forEach { it.takeWaiting()() }
        }
    }

    /** Writes everything that is waiting, see [takeAll]. */
    suspend fun flushAll() = takeAll()()

    /** Returns once no write launched before is under way, for a process about to end; what waits here is [flushAll]'s. */
    suspend fun awaitUnderWay() = awaitLaunchedWrites()

    /** Called whenever the app is in sight again (ON_START), where the storage may have the room it lacked. */
    fun onAppStarted() {
        scope.launch { storePreferences() }
    }

    private class HeldWrite(val isUnwritten: () -> Boolean, val write: suspend () -> Unit)

    companion object {

        /** How long the app's steppers and switches hold still before their value is written. */
        const val DELAY_MILLIS = 500L
    }
}
