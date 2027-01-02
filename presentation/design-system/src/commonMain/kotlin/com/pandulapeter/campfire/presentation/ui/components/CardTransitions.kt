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

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.unveilIn
import androidx.compose.animation.veilOut
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.predictiveBackSpec
import kotlin.math.roundToInt

/**
 * The card being dealt slides in over the deck. The screen underneath follows in the same direction over a much
 * shorter distance, darkening as it is covered. [ExitTransition.KeepUntilTransitionsFinished] keeps it drawn until the
 * card has landed.
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3ExpressiveApi::class)
fun AnimatedContentTransitionScope<*>.cardPushTransition(
    motionScheme: MotionScheme,
    scrimColor: Color,
    targetZIndex: Float,
): ContentTransform {
    val direction = AnimatedContentTransitionScope.SlideDirection.Start
    val spec = motionScheme.slideSpec()
    return ContentTransform(
        targetContentEnter = slideIntoContainer(towards = direction, animationSpec = spec),
        initialContentExit = slideOutOfContainer(
            towards = direction,
            animationSpec = spec,
            targetOffset = ::backgroundSlideOffset,
        ) + veilOut(motionScheme.veilSpec(), scrimColor) + ExitTransition.KeepUntilTransitionsFinished,
        targetContentZIndex = targetZIndex,
    )
}

/**
 * The top card slides away while the screen underneath follows it from a shorter offset, clearing as it is uncovered.
 * The z indices keep the card that is leaving above the screen it reveals, which [targetZIndex] is for: of two screens
 * with the same one, the arriving one is drawn on top.
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3ExpressiveApi::class)
fun AnimatedContentTransitionScope<*>.cardPopTransition(
    motionScheme: MotionScheme,
    scrimColor: Color,
    targetZIndex: Float,
): ContentTransform {
    val direction = AnimatedContentTransitionScope.SlideDirection.End
    val spec = motionScheme.slideSpec()
    return ContentTransform(
        targetContentEnter = slideIntoContainer(
            towards = direction,
            animationSpec = spec,
            initialOffset = ::backgroundSlideOffset,
        ) + unveilIn(motionScheme.veilSpec(), scrimColor),
        initialContentExit = slideOutOfContainer(towards = direction, animationSpec = spec),
        targetContentZIndex = targetZIndex,
    )
}

/**
 * [cardPopTransition] driven by a back gesture, both screens following the finger with linear specs. Their direction is
 * fixed to the horizontal pop, towards the end edge, regardless of which edge the gesture started from.
 */
@OptIn(ExperimentalAnimationApi::class)
fun AnimatedContentTransitionScope<*>.predictiveCardPopTransition(
    scrimColor: Color,
    targetZIndex: Float,
): ContentTransform {
    val towards = AnimatedContentTransitionScope.SlideDirection.End
    val spec = predictiveBackSpec<IntOffset>()
    return ContentTransform(
        targetContentEnter = slideIntoContainer(towards, spec, initialOffset = ::backgroundSlideOffset) +
            unveilIn(predictiveBackSpec(), scrimColor),
        initialContentExit = slideOutOfContainer(towards, spec),
        targetContentZIndex = targetZIndex,
    )
}

/** The underlying screen travels a small fraction of the card's full slide, using the same animation progress. */
fun backgroundSlideOffset(fullSlideOffset: Int) = (fullSlideOffset * BACKGROUND_SLIDE_FRACTION).roundToInt()

/**
 * The theme's default spatial spring, made to settle once the card is within a pixel of where it lands. The theme's
 * spring carries no visibility threshold, so on an [IntOffset] it runs on to a hundredth of a pixel: a screen that
 * has not moved a whole pixel for the last third of a second is still counted as moving, and a card takes
 * no taps until it is not. An offset is drawn in whole pixels, so nothing past this one is ever seen.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun MotionScheme.slideSpec() = when (val spec = defaultSpatialSpec<IntOffset>()) {
    is SpringSpec -> spring(dampingRatio = spec.dampingRatio, stiffness = spec.stiffness, visibilityThreshold = IntOffset.VisibilityThreshold)
    else -> spec
}

/**
 * [slideSpec]'s spring for the veil darkening the screen underneath, critically damped: the slides may overshoot, but a
 * scrim that darkened past its color and back would flicker.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun MotionScheme.veilSpec() = when (val spec = defaultSpatialSpec<Color>()) {
    is SpringSpec -> spring<Color>(stiffness = spec.stiffness)
    else -> spec
}

private const val BACKGROUND_SLIDE_FRACTION = 0.12f
