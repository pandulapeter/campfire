/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.ui.ImageComposeScene
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ExportStateTest {

    init {
        registerComposeUiRuntime()
    }

    @Test
    fun `the songs stay those of the last player once another is picked until they are read again`() = runBlocking {
        val ukulele = PrintPlayer(instrument = UserPreferences.Instrument.UKULELE)
        val dialog = DialogType.Export()
        lateinit var state: ExportState
        var shown: Pair<PrintPlayer, PrintPlayer>? = null
        val scene = ImageComposeScene(width = 100, height = 100, coroutineContext = coroutineContext) {
            state = rememberExportState(dialog, stored = PrintSettings(), pendingSettings = { null }) { PrintSettings() }
            shown = state.player to state.analysedPlayer
        }
        try {
            scene.render(0)
            val reading = state
            state.player = ukulele
            scene.render(1_000_000)
            assertEquals(ukulele to PrintPlayer(), shown)

            reading.analysedPlayer = ukulele
            scene.render(2_000_000)
            assertEquals(ukulele to ukulele, shown)
        } finally {
            scene.close()
        }
    }
}
