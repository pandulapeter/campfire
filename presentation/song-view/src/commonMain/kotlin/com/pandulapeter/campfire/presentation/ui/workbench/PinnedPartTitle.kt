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
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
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
 * A part's title on the Backing screen, where the titles are pinned ([PinnedPartTitles]). The one that starts the page
 * ([PinnedPartTitleState.isLeading]) is laid on the pinned transport's line, a list bar's height, level with its buttons
 * and clear of their reach, as a list screen's first section header is on its bar's line; where its words do not fit
 * beside the transport whole (a long word of a phone's narrow room), it is laid under the line instead, never broken
 * inside a word. A later one is laid out as any part's title is, and rests in the same place once the page has brought
 * it there: on the line where its words fit beside the transport on one line, else under it. A window resized across
 * either width slides the title between the two.
 *
 * This is the title's place in the page, which writes its measures into the [state] and draws only while the title is
 * not pinned; [isCopy] is the copy drawn over the page while it is, which always draws and writes nothing. The copy is
 * also what a press lands on wherever the title is ([onClick]), its whole row taking it as a pinned settings title's
 * does, with no feedback of its own but the pointer's hand and no stop for the keyboard, as a title that happens to take
 * the page somewhere. Lying over the page rather than inside it, the copy is what a wheel, a trackpad, or a finger
 * there reaches too, and scrolls the page itself ([pageScroll], the page's own state) before its press is asked, or a
 * scroll would stop on every title row.
 */
@Composable
internal fun PinnedPartTitle(
    modifier: Modifier = Modifier,
    text: String,
    startPadding: Dp,
    endPadding: Dp,
    state: PinnedPartTitleState,
    isCopy: Boolean = false,
    pageScroll: ScrollableState? = null,
    onClick: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val measurePolicy = remember(state, scope, spec, endPadding, isCopy) {
        PinnedPartTitlePolicy(state = state, scope = scope, spec = spec, endPadding = endPadding, isCopy = isCopy)
    }
    Layout(
        modifier = if (isCopy) modifier else modifier.drawWithContent { if (!state.isDrawnPinned()) drawContent() },
        content = {
            SettingsSectionTitle(
                modifier = Modifier
                    .then(if (pageScroll == null) Modifier else Modifier.scrollable(pageScroll, Orientation.Vertical, reverseDirection = true))
                    .then(if (onClick == null) Modifier else Modifier.pointerHoverIcon(PointerIcon.Hand).pointerInput(onClick) { detectTapGestures { onClick() } }),
                text = text,
                contentPadding = PaddingValues(start = startPadding),
            )
        },
        measurePolicy = measurePolicy,
    )
}

/**
 * Lays the title out for the transport's line or for under it, decided by width alone (for the leading title whether
 * its longest word fits beside the transport and it keeps within the line's height there, for a later one whether it
 * fits there on one line, since it is not wrapped again as it is pinned), never by the progress, so a change settles in
 * one measure. The [Animatable] is created at the first measure's target, so opening the screen slides nothing.
 */
private class PinnedPartTitlePolicy(
    private val state: PinnedPartTitleState,
    private val scope: CoroutineScope,
    private val spec: FiniteAnimationSpec<Float>,
    private val endPadding: Dp,
    private val isCopy: Boolean,
) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val title = measurables.single()
        val width = constraints.maxWidth
        val lineHeight = LIST_APP_BAR_HEIGHT.roundToPx()
        val gap = TITLE_GAP_UNDER_LINE.roundToPx()
        val besideWidth = (width - state.reach.px - NEW_ITEM_BUTTON_GAP.roundToPx()).coerceAtLeast(0)
        val fitsBeside = if (state.isLeading) {
            title.minIntrinsicWidth(lineHeight) <= besideWidth && title.maxIntrinsicHeight(besideWidth) <= lineHeight
        } else {
            title.maxIntrinsicWidth(lineHeight) <= besideWidth
        }
        val target = if (fitsBeside) 0f else 1f
        val progress = if (isLookingAhead) target else progressTowards(target)
        val titleWidth = if (state.isLeading && fitsBeside) besideWidth else (width - endPadding.roundToPx()).coerceAtLeast(0)
        val placeable = title.measure(Constraints(maxWidth = titleWidth))
        val pinnedTitleTop = lerp((lineHeight - placeable.height) / 2, lineHeight + gap, progress)
        val pinnedBottom = lerp(lineHeight, lineHeight + gap + placeable.height + gap, progress)
        val titleTop = if (state.isLeading) pinnedTitleTop else TITLE_ROOM_ABOVE.roundToPx()
        val height = if (state.isLeading) pinnedBottom else titleTop + placeable.height + gap
        if (!isCopy) {
            state.pinTop = pinnedTitleTop - titleTop
            state.pinnedBottom = pinnedBottom
        }
        return layout(width, constraints.constrainHeight(height)) { placeable.placeRelative(0, titleTop) }
    }

    private fun progressTowards(target: Float): Float {
        val animatable = state.underLine ?: Animatable(target).also { state.underLine = it }
        if (animatable.targetValue != target) {
            scope.launch { animatable.animateTo(target, spec) }
        }
        return animatable.value
    }
}

/** What a part's title keeps from its page's edges, on top of the page's own padding. */
internal val PART_TITLE_MARGIN = 16.dp

/** What parts the title from the line above it and from its part's pills under it, where it stands under the line. */
private val TITLE_GAP_UNDER_LINE = 8.dp

/** What a later part's title keeps above it in the page, parting it from the part before. */
private val TITLE_ROOM_ABOVE = 16.dp
