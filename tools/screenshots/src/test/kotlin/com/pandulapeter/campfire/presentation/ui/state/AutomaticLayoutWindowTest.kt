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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class AutomaticLayoutWindowTest {

    /** A 560 dp window is a phone's width, and wide enough for the rail where the desktop draws its interface smaller. */
    @Test
    fun `an automatic layout turns to pages where the interface as it is drawn has the width`() = runComposeUiTest {
        var density by mutableStateOf(Density(1f))
        var layout: SongLayout? = null
        setContent {
            CompositionLocalProvider(LocalDensity provides density, LocalWindowInfo provides Window) {
                layout = rememberShownSongLayout(testPreferences().copy(songLayout = SongLayout.AUTOMATIC))
            }
        }
        waitForIdle()
        assertEquals(SongLayout.CONTINUOUS, layout)
        density = Density(0.85f)
        waitForIdle()
        assertEquals(SongLayout.PAGES, layout)
    }

    private object Window : WindowInfo {
        override val isWindowFocused = true
        override val containerSize = IntSize(560, 800)
        override val containerDpSize = DpSize(560.dp, 800.dp)
    }
}
