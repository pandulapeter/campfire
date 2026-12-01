/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.instrument

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.components.appBar.LIST_APP_BAR_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_END_INSET
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_GAP
import com.pandulapeter.campfire.presentation.ui.components.controls.songControlHeight
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning

/**
 * The instrument at the top of a tool's page (the Chords, the Scales, and the Tuner tabs), the same on all three: the
 * [InstrumentPill] at the start of a line of the list screens' bar height, with [trailing] at its end where their pill and
 * New button stand (the Tuner's reference pitch), or right after the pill where [isTrailingAfterPill] (the Chords and the
 * Scales tabs' capo, which belongs to the instrument). Where the pill does not fit whole beside [trailing], it keeps the
 * line to itself and [trailing] slides under it, at the end or at the pill's start, the line growing with it (`pillSharesLine`, `toolLinePlaces`,
 * `toolLineTrailingX`). A [trailing] that emits nothing (the capo hidden) keeps the line's height. A page with nothing
 * at the end, or with [trailing] after the pill, keeps the room above the pill all the same, so that the pill stands at
 * one spot whichever tool is picked, but not the room under it, which only parted it from what comes next by more than
 * the page's other groups are parted. An [endAction] (the room the Chords and the Scales tabs keep under their floating
 * Preferences pill) stands at the line's very end, centred on the pill's line, and the pill and [trailing] share what is
 * left beside it.
 */
@Composable
internal fun ToolInstrumentSetting(
    modifier: Modifier = Modifier,
    instrument: UserPreferences.Instrument,
    tuning: InstrumentTuning?,
    notation: ChordNotation,
    isEnabled: Boolean = true,
    onInstrumentClicked: () -> Unit,
    onTuningClicked: () -> Unit,
    isTrailingAfterPill: Boolean = false,
    endAction: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val pill = @Composable { pillModifier: Modifier ->
        InstrumentPill(
            modifier = pillModifier,
            instrument = instrument,
            tuning = tuning,
            notation = notation,
            isEnabled = isEnabled,
            // The same on all three tools, so a swap between two of them carries it over as one pill.
            isTabChromePart = true,
            onInstrumentClicked = onInstrumentClicked,
            onTuningClicked = onTuningClicked,
        )
    }
    if (trailing == null) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = (LIST_APP_BAR_HEIGHT - songControlHeight(MaterialTheme.typography.titleSmall)) / 2)
                .padding(start = 16.dp, end = NEW_ITEM_BUTTON_END_INSET),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            pill(Modifier.weight(1f, fill = false).padding(end = NEW_ITEM_BUTTON_GAP))
        }
    } else if (endAction == null) {
        ToolInstrumentLine(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = NEW_ITEM_BUTTON_END_INSET),
            isTrailingAfterPill = isTrailingAfterPill,
            pill = { pill(Modifier) },
            trailing = trailing,
        )
    } else {
        // Outside the line's own layout, so that the line decides whether the pill and the controls share it from the
        // room the action leaves, and the action stays on the pill's line when the controls slide under it.
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = NEW_ITEM_BUTTON_END_INSET),
            verticalAlignment = Alignment.Top,
        ) {
            ToolInstrumentLine(
                modifier = Modifier.weight(1f).padding(end = NEW_ITEM_BUTTON_GAP),
                isTrailingAfterPill = isTrailingAfterPill,
                pill = { pill(Modifier) },
                trailing = trailing,
            )
            Box(
                modifier = Modifier.height(LIST_APP_BAR_HEIGHT),
                contentAlignment = Alignment.Center,
            ) {
                endAction()
            }
        }
    }
}

/**
 * The line of a tool's instrument with [trailing] controls: beside the [pill] where it fits whole there,
 * under it otherwise, sliding between the two (see [ToolLineMeasurePolicy]).
 */
@Composable
private fun ToolInstrumentLine(
    modifier: Modifier,
    isTrailingAfterPill: Boolean,
    pill: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val motion = remember { ToolLineMotion() }
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val pillHeight = songControlHeight(MaterialTheme.typography.titleSmall)
    val measurePolicy = remember(motion, scope, spec, isTrailingAfterPill, pillHeight) {
        ToolLineMeasurePolicy(
            motion = motion,
            scope = scope,
            spec = spec,
            isTrailingAfterPill = isTrailingAfterPill,
            pillHeight = pillHeight,
        )
    }
    Layout(
        modifier = modifier,
        content = {
            pill()
            // One measurable whatever the controls emit: a capo hidden by its AnimatedVisibility emits nothing, and the
            // policy, which reads the controls as its second child, then measures an empty box, keeping the line's height.
            Box { trailing() }
        },
        measurePolicy = measurePolicy,
    )
}

/** How far a tool's instrument line is on its way to the pill's own line. Not a state: only the [Animatable] is read. */
private class ToolLineMotion(var progress: Animatable<Float, AnimationVector1D>? = null)

/**
 * Lays out the pill and the trailing controls of a [ToolInstrumentLine]. Whether they share the line depends on width
 * alone (the pill's uncut width, the controls' measured against the whole line in both arrangements), never on the
 * progress or the height, so a change settles in one measure and the keyboard never sends the controls back up while
 * the player types into them. Nothing is written while measuring but the slide launched when the decision changes; the
 * [Animatable] is created at the first measure's target, so opening the tab slides nothing. The intrinsics are answered
 * from the children's own as the line beside the pill, since the default ones would run the measure at an unbounded
 * width, creating the [Animatable] at that pass's target and laying out at an infinite width.
 */
private class ToolLineMeasurePolicy(
    private val motion: ToolLineMotion,
    private val scope: CoroutineScope,
    private val spec: FiniteAnimationSpec<Float>,
    private val isTrailingAfterPill: Boolean,
    private val pillHeight: Dp,
) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val lineHeight = LIST_APP_BAR_HEIGHT.roundToPx()
        val gap = NEW_ITEM_BUTTON_GAP.roundToPx()
        val lineConstraints = Constraints(maxWidth = constraints.maxWidth, maxHeight = lineHeight)
        val trailing = measurables[1].measure(lineConstraints)
        if (!constraints.hasBoundedWidth) {
            val pill = measurables[0].measure(lineConstraints)
            val height = constraints.constrainHeight(lineHeight)
            return layout(pill.width + gap + trailing.width, height) {
                pill.placeRelative(0, (height - pill.height) / 2)
                trailing.placeRelative(pill.width + gap, (height - trailing.height) / 2)
            }
        }
        val lineWidth = constraints.maxWidth
        val sharesLine = pillSharesLine(
            lineWidth = lineWidth,
            trailingWidth = trailing.width,
            gap = gap,
            pillWidth = measurables[0].maxIntrinsicWidth(lineHeight),
        )
        val target = if (sharesLine) 0f else 1f
        // The lookahead lays the line out where it is headed, as PlacementAnimation does.
        val progress = if (isLookingAhead) target else progressTowards(target)
        val places = toolLinePlaces(
            progress = progress,
            lineWidth = lineWidth,
            lineHeight = lineHeight,
            gap = gap,
            pillHeight = pillHeight.roundToPx(),
            trailingWidth = trailing.width,
            trailingHeight = trailing.height,
            // The Tuner's reference pitch stands where the list screens' New button does, centred in a bar's height; the
            // capo after the pill keeps the pill's own line, which has no room under it.
            hasRoomUnder = !isTrailingAfterPill,
        )
        val pill = measurables[0].measure(Constraints(maxWidth = places.pillMaxWidth, maxHeight = lineHeight))
        return layout(lineWidth, constraints.constrainHeight(places.height)) {
            pill.placeRelative(0, (lineHeight - pill.height) / 2)
            val trailingX = toolLineTrailingX(
                progress = progress,
                lineWidth = lineWidth,
                pillWidth = pill.width,
                gap = gap,
                trailingWidth = trailing.width,
                isAfterPill = isTrailingAfterPill,
            )
            trailing.placeRelative(trailingX, places.trailingY)
        }
    }

    private fun progressTowards(target: Float): Float {
        val animatable = motion.progress ?: Animatable(target).also { motion.progress = it }
        if (animatable.targetValue != target) {
            scope.launch { animatable.animateTo(target, spec) }
        }
        return animatable.value
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int {
        val lineHeight = LIST_APP_BAR_HEIGHT.roundToPx()
        return measurables[0].maxIntrinsicWidth(lineHeight) + NEW_ITEM_BUTTON_GAP.roundToPx() + measurables[1].maxIntrinsicWidth(lineHeight)
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables[1].minIntrinsicWidth(LIST_APP_BAR_HEIGHT.roundToPx()) + NEW_ITEM_BUTTON_GAP.roundToPx()

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        maxOf(LIST_APP_BAR_HEIGHT.roundToPx(), measurables[1].maxIntrinsicHeight(width))

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) =
        maxOf(LIST_APP_BAR_HEIGHT.roundToPx(), measurables[1].minIntrinsicHeight(width))
}
