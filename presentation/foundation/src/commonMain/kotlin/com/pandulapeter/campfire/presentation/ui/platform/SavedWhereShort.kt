/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver

/**
 * What [saver] saves, for a value as long as the library or a setlist. All an app saves goes to Android in one transaction,
 * which it closes the app for where that is too large, so past [MAX_SAVED_VALUE_LENGTH] such a value stays in the process:
 * it outlives a recreated activity and another screen over its own as any does, and a process that was ended starts it
 * anew. Only for what the library gives back, or what is no loss.
 */
fun <T : Any> savedWhereShort(saver: Saver<T, out Any>): Saver<T, Any> = Saver(
    save = { value -> with(saver) { save(value) }?.let(::heldWhereShort) },
    restore = { saved -> valueHeldIn(saved)?.let(saver::restoreAny) },
)

/** [savedWhereShort] for a state, taken as the saver of the state itself: a `stateSaver` cannot start one anew. */
fun <T : Any> stateSavedWhereShort(saver: Saver<T, out Any>): Saver<MutableState<T>, Any> = savedWhereShort(saver).let { valueSaver ->
    Saver(
        save = { state -> with(valueSaver) { save(state.value) } },
        restore = { saved -> valueSaver.restore(saved)?.let(::mutableStateOf) },
    )
}

@Suppress("UNCHECKED_CAST")
private fun <T : Any> Saver<T, out Any>.restoreAny(value: Any) = (this as Saver<T, Any>).restore(value)

/** [value] as it is saved, which leaves the process empty where it is longer than [MAX_SAVED_VALUE_LENGTH]. */
internal expect fun heldWhereShort(value: Any): Any

/** What [heldWhereShort] was given, null once it has left the process empty. */
internal expect fun valueHeldIn(saved: Any): Any?

/** In bytes, about 500 names: the few such values that can be there at once leave room for all else the screens save. */
internal const val MAX_SAVED_VALUE_LENGTH = 40_000
