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

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.unit.LayoutDirection

/**
 * A horizontal translation of [distance] pixels towards the end edge, for the slides drawn by hand in a graphics layer
 * (the export screen's), which unlike `AnimatedContentTransitionScope.SlideDirection.End` are not resolved against the
 * layout direction by Compose.
 */
internal fun endwardTranslation(distance: Float, layoutDirection: LayoutDirection) = when (layoutDirection) {
    LayoutDirection.Ltr -> distance
    LayoutDirection.Rtl -> -distance
}

/**
 * The navigation's slide spring (`slideSpec`, in `ui.chrome`) for a slide animated as the fraction of the width it has
 * covered rather than as an offset, which keeps the two on the same curve. It settles within a thousandth of the width,
 * a pixel or less on any window it is seen in.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun MotionScheme.slideFractionSpec() = when (val spec = defaultSpatialSpec<Float>()) {
    is SpringSpec -> spring(dampingRatio = spec.dampingRatio, stiffness = spec.stiffness, visibilityThreshold = SLIDE_FRACTION_THRESHOLD)
    else -> spec
}

private const val SLIDE_FRACTION_THRESHOLD = 0.001f
