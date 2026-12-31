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
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.window.Dialog
import java.util.concurrent.CountDownLatch

/** An activity whose screen, and a dialog over it, each save the [names] there are as they first show. */
internal class SavingActivity : ComponentActivity() {

    @Volatile
    var onScreen: List<String>? = null

    @Volatile
    var inDialog: List<String>? = null
    val drawn = CountDownLatch(2)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithBoundedSavedState {
            val saved by rememberSaveable { mutableStateOf(names) }
            SideEffect {
                onScreen = saved
                drawn.countDown()
            }
            Dialog(onDismissRequest = {}) {
                val savedInDialog by rememberSaveable { mutableStateOf(names) }
                SideEffect {
                    inDialog = savedInDialog
                    drawn.countDown()
                }
            }
        }
    }

    companion object {
        @Volatile
        var names = emptyList<String>()
    }
}
