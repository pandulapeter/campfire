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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import platform.CoreHaptics.CHHapticEngine
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

actual val areBeatHapticsFeltInBackground = false

/** UIKit's feedback generators may only be used on the main thread. */
actual val beatHapticsDispatcher: CoroutineDispatcher = Dispatchers.Main

/** Null on an iPad and an iPod touch, where UIKit's generators exist but have nothing to tap with. */
@Composable
actual fun rememberBeatHaptics(): BeatHaptics? = remember {
    if (CHHapticEngine.capabilitiesForHardware().supportsHaptics) impactBeatHaptics() else null
}

/** Prepared ahead, so that the first beat is not late by the time the engine takes to wake up. */
private fun impactBeatHaptics(): BeatHaptics {
    val heavy = UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy).apply { prepare() }
    val light = UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).apply { prepare() }
    return BeatHaptics { tap ->
        when (tap) {
            BeatTap.ACCENT -> heavy.impactOccurred()
            BeatTap.BEAT -> light.impactOccurred()
            BeatTap.SUBDIVISION -> light.impactOccurredWithIntensity(SUBDIVISION_INTENSITY)
        }
        if (tap == BeatTap.ACCENT) heavy.prepare() else light.prepare()
    }
}

/** A subdivision is the light tap at less than its full strength, still clear of the engine's weakest. */
private const val SUBDIVISION_INTENSITY = 0.5
