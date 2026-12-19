/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pandulapeter.campfire.presentation.ui.components.appBar.LIST_APP_BAR_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_GAP
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The Backing screen's style title on the pinned transport's line, a list bar's height, level with its buttons and clear
 * of their [reach], as a list screen's first section header is on its bar's line. Where its words do not fit beside the
 * transport whole (a long word of a phone's narrow room), it is laid under the line instead, as a part's title is, never
 * broken inside a word; a window resized across that width slides it between the two.
 */
@Composable
internal fun TransportLineTitle(
    modifier: Modifier = Modifier,
    text: String,
    startPadding: Dp,
    endPadding: Dp,
    reach: TransportReach,
) {
    val motion = remember { TitleLineMotion() }
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val measurePolicy = remember(motion, scope, spec, reach, endPadding) {
        TransportLineTitlePolicy(motion = motion, scope = scope, spec = spec, reach = reach, endPadding = endPadding)
    }
    Layout(
        modifier = modifier,
        content = { SettingsSectionTitle(text = text, contentPadding = PaddingValues(start = startPadding)) },
        measurePolicy = measurePolicy,
    )
}

/** How far the title is on its way under the transport's line. Not a state: only the [Animatable] is read. */
private class TitleLineMotion(var progress: Animatable<Float, AnimationVector1D>? = null)

/**
 * Lays the title out beside the transport or under its line, decided by width alone (whether its longest word fits and
 * it keeps within the line's height there), never by the progress, so a change settles in one measure. The
 * [Animatable] is created at the first measure's target, so opening the screen slides nothing.
 */
private class TransportLineTitlePolicy(
    private val motion: TitleLineMotion,
    private val scope: CoroutineScope,
    private val spec: FiniteAnimationSpec<Float>,
    private val reach: TransportReach,
    private val endPadding: Dp,
) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val title = measurables.single()
        val width = constraints.maxWidth
        val lineHeight = LIST_APP_BAR_HEIGHT.roundToPx()
        val besideWidth = (width - reach.px - NEW_ITEM_BUTTON_GAP.roundToPx()).coerceAtLeast(0)
        val fitsBeside = title.minIntrinsicWidth(lineHeight) <= besideWidth && title.maxIntrinsicHeight(besideWidth) <= lineHeight
        val target = if (fitsBeside) 0f else 1f
        val progress = if (isLookingAhead) target else progressTowards(target)
        val titleWidth = if (fitsBeside) besideWidth else (width - endPadding.roundToPx()).coerceAtLeast(0)
        val placeable = title.measure(Constraints(maxWidth = titleWidth))
        val besideY = (lineHeight - placeable.height) / 2
        val underY = lineHeight + TITLE_GAP_UNDER_LINE.roundToPx()
        val besideHeight = lineHeight
        val underHeight = underY + placeable.height + TITLE_GAP_UNDER_LINE.roundToPx()
        return layout(width, constraints.constrainHeight(lerp(besideHeight, underHeight, progress))) {
            placeable.placeRelative(0, lerp(besideY, underY, progress))
        }
    }

    private fun progressTowards(target: Float): Float {
        val animatable = motion.progress ?: Animatable(target).also { motion.progress = it }
        if (animatable.targetValue != target) {
            scope.launch { animatable.animateTo(target, spec) }
        }
        return animatable.value
    }
}

/** What parts the title from the line above it and from the style's pills under it, where it stands under the line. */
private val TITLE_GAP_UNDER_LINE = 8.dp
