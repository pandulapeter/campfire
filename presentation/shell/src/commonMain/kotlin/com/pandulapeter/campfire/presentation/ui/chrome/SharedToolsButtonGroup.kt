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

import com.pandulapeter.campfire.presentation.ui.CampfireScreens
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination

/**
 * The one [ToolsButtonGroup] the tool screens share, laid over the room each of them keeps for it at its bottom, next to the rail's room ([railWidth]) and above the
 * navigation bar ([bottomPadding]). It fades in and out as a resized window groups the tools behind the Tools item
 * ([tools] not empty) or lets them go, and as the keyboard comes and goes, while the screens move into the room they keep
 * for it; it keeps the tools and the tool it was on through its exit so that the selection does not move away nor the
 * buttons go blank first. The background is painted across the whole width behind the group, so that nothing of the
 * screens fading through shows beside it; the screens fade out above it themselves.
 *
 * Between two tools it stays over both, so that its selection morphs while they fade through under it. Between a tool
 * and a screen of no tool ([ToolScreenTransitions.isSwappingWithOtherScreen]) it is part of the tool's page instead:
 * the tool screen draws its recording in its room, so it fades on the page's own curves and follows a back gesture,
 * which a fade of its own could do neither of. It is composed for as long as a tool screen is ([toolScreens]), so that
 * the recording is of the tool being opened, and leaves with it at once rather than fading by itself afterwards.
 *
 * While a card or the export screen covers the screens ([isCovered]), it stays composed and on the last top level
 * screen, records what it draws for the tool screen's room to draw as its own ([ToolScreenFrame], [ChromeLayers]), and
 * is put out of the window and out of reach, as it is while the tool screen draws it on a swap.
 *
 * It reads the back stack itself rather than being handed what is on top, so that a change of screens recomposes the
 * group rather than everything [CampfireScreens] lays out.
 */
@Composable
internal fun SharedToolsButtonGroup(
    modifier: Modifier = Modifier,
    backStack: List<CampfireDestination>,
    tools: List<CampfireDestination.TopLevel>,
    toolScreens: ToolScreenTransitions,
    destinations: List<CampfireDestination.TopLevel>,
    railWidth: () -> Dp,
    contentPadding: PaddingValues,
    bottomPadding: PaddingValues,
    metronomeBeat: MetronomeIconBeat,
    isKeyboard: Boolean,
    isCovered: () -> Boolean,
    recorded: RecordedLayer,
    onSelected: (CampfireDestination.TopLevel) -> Unit,
) {
    val current = backStack.lastOrNull { it is CampfireDestination.TopLevel } as? CampfireDestination.TopLevel
    val lastShownTool = remember { mutableStateOf(current?.takeIf { it in tools }) }
    val lastShownTools = remember { mutableStateOf(tools) }
    SideEffect {
        if (current in tools) lastShownTool.value = current
        if (tools.isNotEmpty()) lastShownTools.value = tools
    }
    val isKeyboardUp by rememberIsKeyboardUp()
    val shownTools = tools.ifEmpty { lastShownTools.value }
    // In the window only over a tool screen at rest: a tool just opened is composed a frame after the back stack names
    // it, and one just left stays composed for a frame after its transition has ended.
    val isDrawnByScreens = {
        isCovered() || current !in shownTools || !toolScreens.isAnyComposed || toolScreens.isSwappingWithOtherScreen
    }
    SideEffect { toolScreens.isGroupDrawnByScreens = isDrawnByScreens }
    AnimatedVisibility(
        modifier = modifier.coveredChrome(isCovered = isDrawnByScreens()).awayFromWindow(isDrawnByScreens),
        visible = tools.isNotEmpty() && !isKeyboardUp,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()),
    ) {
        if (current in shownTools || toolScreens.isAnyComposed) {
            ToolsButtonGroup(
                modifier = Modifier
                    .padding(ChromeRoomPadding(start = railWidth, bottom = NoChromeRoom))
                    .padding(bottomPadding.only(bottom = true))
                    .fillMaxWidth()
                    .recordedInto(recorded)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(contentPadding.only(start = true, end = true)),
                tools = shownTools,
                destinations = destinations,
                selected = current?.takeIf { it in tools } ?: lastShownTool.value,
                metronomeBeat = metronomeBeat,
                isKeyboard = isKeyboard,
                onSelected = onSelected,
            )
        }
    }
}
