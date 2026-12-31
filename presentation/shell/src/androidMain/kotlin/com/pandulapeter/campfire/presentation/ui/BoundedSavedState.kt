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

import android.os.Bundle
import android.os.Parcel
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.uuid.Uuid

/**
 * `setContent`, with what every `rememberSaveable` of [content] and of the dialogs over it saves held to
 * [MAX_SAVED_SCREENS_LENGTH]. Called in `onCreate`, once the activity has its saved state back.
 *
 * Android closes an app whose saved state is too large for one transaction, as the app is left. This is the last resort: past
 * the limit all of it stays behind, the keys an answer of another app is delivered by among them, so what is as long as the
 * library or a setlist is saved with `savedWhereShort`, which leaves the rest its room. What the view model saves (the back
 * stack, the sheet that is up) has its own beside it.
 */
fun ComponentActivity.setContentWithBoundedSavedState(content: @Composable BoundedSavedStateScope.() -> Unit) {
    val view = ComposeView(this)
    // On the view before it is the activity's: a recreated activity's window is attached already, so that the content is
    // composed as it is set, and takes its saved state from the owner it finds then.
    view.setViewTreeSavedStateRegistryOwner(BoundedSavedState(this))
    view.setContent { BoundedSavedStateScope.content() }
    setContentView(view)
}

/** What the app is composed in: not in a plain `setContent`, whose saved state nothing bounds. */
object BoundedSavedStateScope

/**
 * The registry the screens save into, itself saved as one entry of [activity]'s. An entry past the limit stays in this
 * process, and only its name leaves, so an activity recreated in the same process has everything back, and one whose
 * process was ended starts its screens anew, on the back stack and the sheet the view model has restored.
 */
private class BoundedSavedState(activity: ComponentActivity) : SavedStateRegistryOwner {

    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle = activity.lifecycle
    override val savedStateRegistry get() = controller.savedStateRegistry

    init {
        val saved = activity.savedStateRegistry.consumeRestoredStateForKey(SCREENS_KEY)
        val keptName = saved?.getString(KEPT_NAME_KEY)
        controller.performRestore(if (keptName == null) saved else kept?.takeIf { it.name == keptName }?.state)
        activity.savedStateRegistry.registerSavedStateProvider(SCREENS_KEY) { save() }
    }

    private fun save(): Bundle {
        val state = Bundle().also(controller::performSave)
        val length = state.parcelledLength()
        if (length <= MAX_SAVED_SCREENS_LENGTH) {
            kept = null
            return state
        }
        println("Saved state: the screens' $length bytes are more than Android takes, and are kept in this process alone")
        val name = Uuid.random().toString()
        kept = KeptState(name = name, state = state)
        return Bundle().apply { putString(KEPT_NAME_KEY, name) }
    }

    private class KeptState(val name: String, val state: Bundle)

    private companion object {
        const val SCREENS_KEY = "campfire_screens"
        const val KEPT_NAME_KEY = "campfire_kept_name"

        /** The last state that was too large, of whichever activity: a name of another one, or of another process, finds nothing. */
        var kept: KeptState? = null
    }
}

private fun Bundle.parcelledLength(): Int {
    val parcel = Parcel.obtain()
    return try {
        parcel.writeBundle(this)
        parcel.dataSize()
    } finally {
        parcel.recycle()
    }
}

/**
 * In bytes, of the about 500,000 a transaction takes from an app in the background: beside it goes the back stack
 * (`Navigator.MAX_SAVED_BACK_STACK_LENGTH`, about as much again), and the longest text the editor saves takes half of it.
 */
private const val MAX_SAVED_SCREENS_LENGTH = 200_000
