/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import com.pandulapeter.campfire.presentation.ui.components.fadingWithPresence
import com.pandulapeter.campfire.presentation.ui.components.rememberItemPresence
import com.pandulapeter.campfire.presentation.ui.navigation.SettingsTab
import kotlin.math.roundToInt

/**
 * A tab the settings screen's row or pane draws.
 *
 * @param isShown False while the tab is only on its way out, when it has no page left to open.
 * @param presence How much of the tab is there, from 0 to 1.
 */
internal class SettingsTabPresence(
    val tab: SettingsTab,
    val isShown: Boolean,
    val presence: () -> Float,
)

/** The [tabs] and the ones still leaving after their feature was switched off, in the order they are drawn in. */
@Composable
internal fun rememberSettingsTabPresences(tabs: List<SettingsTab>): List<SettingsTabPresence> = SettingsTab.entries.mapNotNull { tab ->
    key(tab) {
        val isShown = tab in tabs
        rememberItemPresence(isShown)?.let { SettingsTabPresence(tab = tab, isShown = isShown, presence = it) }
    }
}

/** Shrinks a tab of the tab row into nothing as its [presence] goes, fading it on the way. At rest it is at least [minWidth] wide. */
internal fun Modifier.collapsingTab(presence: () -> Float, minWidth: Dp) = this
    .fadingWithPresence(presence)
    .then(CollapsingTabModifier(presence = presence, minWidth = minWidth))

/**
 * The row sizes the indicator by the tab's intrinsic width, which has to stay that of its name: [minWidth] counted into
 * it, as `widthIn` would, stretches the indicator under a short name.
 */
private data class CollapsingTabModifier(
    private val presence: () -> Float,
    private val minWidth: Dp,
) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints) =
        measurable.measure(constraints.copy(minWidth = constraints.constrainWidth(minWidth.roundToPx()))).let { placeable ->
            val width = (placeable.width * presence()).roundToInt()
            layout(width, placeable.height) { placeable.place((width - placeable.width) / 2, 0) }
        }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = measurable.maxIntrinsicWidth(height)
}
