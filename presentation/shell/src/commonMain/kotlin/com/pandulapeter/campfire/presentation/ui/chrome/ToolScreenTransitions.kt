/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.animation.core.Transition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * The navigation transitions of the tool screens composed right now, each registered by its [ToolScreenFrame], so that
 * [SharedToolsButtonGroup] knows whether the screens are swapping two tools, under which its selection morphs, or a tool
 * and a screen of no tool, with which the group has to come and go as part of the tool's page: on the page's own curves,
 * and along a back gesture as far as the finger takes it.
 */
@Stable
internal class ToolScreenTransitions {
    private val transitions = mutableStateListOf<Transition<*>>()

    /**
     * Whether the group is out of the window, so that the tool screens draw its recording in their room instead, set by
     * the group as it composes: every frame it is away, a tool screen still composed shows it, whatever the reason.
     */
    var isGroupDrawnByScreens: () -> Boolean by mutableStateOf({ false })

    /** Whether a tool screen is composed at all, entering, leaving, or settled. */
    val isAnyComposed: Boolean
        get() = transitions.isNotEmpty()

    /**
     * Whether exactly one tool screen is moving: one swapped with a screen of no tool, or covered or uncovered by a card.
     * Two tools swapped both move. Snapshot state, read while placing and drawing.
     */
    val isSwappingWithOtherScreen: Boolean
        get() = transitions.count { it.currentState != it.targetState } == 1

    /** Registers the navigation transition of the tool screen this is composed in for as long as it is composed. */
    @Composable
    fun Register() {
        val transition = LocalNavAnimatedContentScope.current.transition
        DisposableEffect(transition) {
            transitions.add(transition)
            onDispose { transitions.remove(transition) }
        }
    }
}
