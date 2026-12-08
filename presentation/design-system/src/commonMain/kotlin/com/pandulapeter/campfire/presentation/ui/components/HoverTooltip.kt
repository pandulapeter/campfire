/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/**
 * A tooltip over [modifier]'s bounds for something a mouse rests on that is not a control of its own, such as a stretch
 * of text, whose caller tracks the pointer and composes this only while it rests there: shown after the same delay as
 * [CampfireTooltip]'s hover, and for as long as it stays composed with the same [label], however long that is to read.
 * The anchor takes no input, so whatever lies under it is pressed, selected, and hovered as it would be without it.
 * Nothing while the user has switched tooltips off ([LocalAreTooltipsEnabled]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoverTooltip(
    modifier: Modifier = Modifier,
    label: String,
) {
    if (!LocalAreTooltipsEnabled.current) return
    // Persistent, since Material dismisses any other tooltip after a second and a half, too soon for a sentence.
    val state = rememberTooltipState(isPersistent = true)
    LaunchedEffect(state, label) {
        delay(HOVER_DELAY_MILLIS)
        state.show(MutatePriority.UserInput)
    }
    Box(modifier = modifier) {
        TooltipBox(
            positionProvider = rememberTooltipPositionProvider(),
            tooltip = { TooltipBubble(label = label, hint = null, shape = MaterialTheme.shapes.medium) },
            state = state,
            enableUserInput = false,
        ) { Spacer(Modifier.fillMaxSize()) }
    }
}
