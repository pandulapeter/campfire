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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class BeatsOutOfSightTest {

    @Test
    fun `the beat row follows no beat while the app is out of sight`() = assertFollowsBeatsOnlyInSight { beats ->
        BeatRow(
            beatLevels = List(4) { BeatLevel.NORMAL },
            beats = beats,
            isPlaying = true,
            isFlashEnabled = true,
            blockHeight = 48.dp,
            blockGap = 4.dp,
            onBeatLevelsChanged = null,
        )
    }

    @Test
    fun `the metronome icon follows no beat while the app is out of sight`() = assertFollowsBeatsOnlyInSight { beats ->
        rememberMetronomeIconBeat(playback = MutableStateFlow(MetronomePlayback.Stopped()), beats = beats, isEnabled = true)
    }

    private fun assertFollowsBeatsOnlyInSight(content: @Composable (Flow<MetronomeBeat>) -> Unit) = runComposeUiTest {
        val beats = MutableSharedFlow<MetronomeBeat>()
        val owner = StartedOwner()
        setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { content(beats) } }
        assertFollowers(expected = 1, beats = beats)

        runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        assertFollowers(expected = 0, beats = beats)

        runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        assertFollowers(expected = 1, beats = beats)
    }

    private fun ComposeUiTest.assertFollowers(expected: Int, beats: MutableSharedFlow<MetronomeBeat>) {
        waitForIdle()
        assertEquals(expected, beats.subscriptionCount.value)
    }

    private class StartedOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.STARTED }
        override val lifecycle: Lifecycle get() = registry
    }
}
