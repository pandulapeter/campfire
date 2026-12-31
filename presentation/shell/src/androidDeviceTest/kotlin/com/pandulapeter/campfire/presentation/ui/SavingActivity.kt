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

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.autoSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.window.Dialog
import com.pandulapeter.campfire.presentation.ui.platform.stateSavedWhereShort
import java.util.concurrent.CountDownLatch

/**
 * An activity whose screen, and a dialog over it, each save the names there are as they first show ([Setup]), and which
 * asks another app for a place to save a file.
 */
internal class SavingActivity : ComponentActivity() {

    /**
     * @param savesOnlyShortNames Whether the names are saved as the app saves its lists as long as the library.
     * @param savedState What the activity starts from, as one of an ended process does.
     */
    class Setup(val names: List<String>, val savesOnlyShortNames: Boolean = false, val savedState: Bundle? = null)

    @Volatile
    var onScreen: List<String>? = null

    @Volatile
    var inDialog: List<String>? = null

    @Volatile
    var savePlace: Uri? = null

    /** What the other app was asked under, which its answer comes back with; nothing is asked of a real one. */
    @Volatile
    var requestCode: Int? = null
    val drawn = CountDownLatch(2)

    lateinit var launcher: ActivityResultLauncher<String>
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(setup.savedState ?: savedInstanceState)
        val names = setup.names
        val saver: Saver<MutableState<List<String>>, out Any> = if (setup.savesOnlyShortNames) stateSavedWhereShort(autoSaver()) else autoSaver()
        setContentWithBoundedSavedState {
            launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { savePlace = it }
            val saved by rememberSaveable(saver = saver) { mutableStateOf(names) }
            SideEffect {
                onScreen = saved
                drawn.countDown()
            }
            Dialog(onDismissRequest = {}) {
                val savedInDialog by rememberSaveable(saver = saver) { mutableStateOf(names) }
                SideEffect {
                    inDialog = savedInDialog
                    drawn.countDown()
                }
            }
        }
    }

    @Deprecated("Where the activity result contracts end up.")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        this.requestCode = requestCode
    }

    companion object {
        @Volatile
        var setup = Setup(emptyList())
    }
}
