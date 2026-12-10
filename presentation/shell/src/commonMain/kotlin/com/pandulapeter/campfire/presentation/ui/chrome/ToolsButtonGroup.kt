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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.controls.connectedButtonShapes
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.screenShortcutOf
import com.pandulapeter.campfire.presentation.ui.settingsPage.SETTINGS_TAB_ROW_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.navigation.label

/**
 * The switch between the tools behind the Tools item of the navigation bar or of a rail too short for every item (see
 * [areToolsGrouped]): a connected button group rather than a row of tabs, so that it does not read as the pages of one
 * screen that a swipe would turn, as the settings screen's tabs are. The selected button fills and morphs in place
 * instead of an indicator travelling across the row, matching the tool screens fading through under it rather than
 * sliding. It is capped at the settings tabs' width and starts where the lists start, at the bottom of the tool screens.
 *
 * Each button carries its tool's icon, the one its navigation item would have ([DestinationIcon]), since the chrome's
 * own item shows only the wrench; only the selected one also shows its name, widening as it does, since five names
 * side by side would cut each short on a 360dp phone. It takes what its name needs ([selectedToolSizing]), the others
 * narrowing to a square for it. The others are named for accessibility services and by a
 * tooltip instead, which also names the keys that select it, as the chrome's items do ([destinations] number them).
 * Each button is a top level screen of its own, selected as its item would be, so the one already open scrolls its
 * screen to the top.
 *
 * The group is laid on the background color rather than left transparent: the tool screens fade through under it, and
 * a transparent row would show both of them at once for the length of the fade.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ToolsButtonGroup(
    modifier: Modifier = Modifier,
    tools: List<CampfireDestination.TopLevel>,
    destinations: List<CampfireDestination.TopLevel>,
    selected: CampfireDestination.TopLevel?,
    metronomeBeat: MetronomeIconBeat,
    isKeyboard: Boolean,
    onSelected: (CampfireDestination.TopLevel) -> Unit,
): Unit = BoxWithConstraints(
    modifier = modifier
        .widthIn(max = SETTINGS_TAB_ROW_MAX_WIDTH)
        .height(TOOLS_BUTTON_GROUP_HEIGHT)
        .background(MaterialTheme.colorScheme.background)
        // The tabs carried the gutter in their own padding; the buttons' containers reach their edges, so the group
        // keeps the one every list of the app keeps.
        .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center,
) {
    val labelStyle = MaterialTheme.typography.labelLarge
    val selectedLabel = selected?.takeIf { it in tools }?.let { stringResource(it.label) }.orEmpty()
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = remember(selectedLabel, labelStyle, density) {
        with(density) { textMeasurer.measure(selectedLabel, labelStyle, softWrap = false, maxLines = 1).size.width.toDp() }
    }
    val sizing = selectedToolSizing(
        rowWidth = maxWidth - ButtonGroupDefaults.ConnectedSpaceBetween * (tools.size - 1).coerceAtLeast(0),
        others = tools.size - 1,
        labelWidth = labelWidth,
    )
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tools.forEachIndexed { index, tool ->
            val isSelected = tool == selected
            val label = stringResource(tool.label)
            val weight by animateFloatAsState(
                targetValue = if (isSelected) sizing.weight else 1f,
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            )
            // The tooltip's anchor stands between the row and the button, so it takes the weight and the button fills it.
            // The selected button shows its name, so its tooltip is its keys alone.
            CampfireTooltip(modifier = Modifier.weight(weight), label = label.takeUnless { isSelected }, shortcut = screenShortcutOf(tool, destinations)) {
                ToggleButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ToggleButtonDefaults.MinHeight)
                        // One choice of several, as Material's single-select group reads, not a checkbox each.
                        .semantics {
                            role = Role.RadioButton
                            if (!isSelected) contentDescription = label
                        },
                    checked = isSelected,
                    onCheckedChange = { onSelected(tool) },
                    shapes = connectedButtonShapes(index = index, count = tools.size, isSelected = isSelected),
                    contentPadding = PaddingValues(horizontal = if (isSelected) SELECTED_BUTTON_PADDING else UNSELECTED_BUTTON_PADDING),
                ) {
                    DestinationIcon(destination = tool, metronomeBeat = metronomeBeat, isKeyboard = isKeyboard)
                    AnimatedVisibility(
                        visible = isSelected,
                        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                            expandHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()),
                        exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                            shrinkHorizontally(MaterialTheme.motionScheme.defaultSpatialSpec()),
                    ) {
                        // Sized once for the width the button is headed for, never refitted to the width it passes
                        // through, which would grow the name as the button widens.
                        Text(
                            modifier = Modifier.padding(start = ToggleButtonDefaults.IconSpacing),
                            text = label,
                            style = labelStyle.copy(fontSize = labelStyle.fontSize * sizing.labelScale),
                            softWrap = false,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The height of [ToolsButtonGroup], held fixed so that the room each tool screen keeps for it is always exactly what the
 * group takes, whatever the text size.
 */
internal val TOOLS_BUTTON_GROUP_HEIGHT = 56.dp
