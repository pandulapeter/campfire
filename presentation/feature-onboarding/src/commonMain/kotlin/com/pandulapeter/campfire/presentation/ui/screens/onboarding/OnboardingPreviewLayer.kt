/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.navigation.OnboardingStep
import kotlin.math.roundToInt

/**
 * The song preview over the pages while the page of how chords look and that of how they are written turn into each
 * other, so that it stays while the question and the answers change around it, only moving between its two places
 * ([previewTops]). The pages hide their own for as long ([isOnboardingPreviewShared]); any other turn takes the preview
 * along with its page.
 */
@Composable
internal fun BoxScope.OnboardingPreviewLayer(
    pagerState: PagerState,
    steps: List<OnboardingStep>,
    previewTops: Map<OnboardingStep, Float>,
    scrollStates: Map<OnboardingStep, ScrollState>,
    pagerTop: Float,
    sideMargin: Dp,
    look: OnboardingChordLook,
) {
    val frame = pagerState.onboardingFrame(steps)?.takeIf(::isOnboardingPreviewShared) ?: return
    val top = onboardingMarkTop(frame, previewTops) ?: return
    Box(
        modifier = Modifier
            .matchParentSize()
            .fadingTopEdge { onboardingMarkScrolled(frame) { step -> scrollStates[step]?.value ?: 0 } },
    ) {
        OnboardingSongPreview(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(x = 0, y = (top - pagerTop).roundToInt()) }
                .padding(horizontal = sideMargin)
                .widthIn(max = ONBOARDING_CONTENT_WIDTH)
                .fillMaxWidth(),
            look = look,
        )
    }
}

/** Whether the turn at [frame] is the one between the two pages under the same preview. */
internal fun isOnboardingPreviewShared(frame: OnboardingMarkFrame) = frame.from == OnboardingStep.CHORDS && frame.to == OnboardingStep.NOTATION

/** Where the pager is among the pages of [steps], as what is drawn over them follows it. */
internal fun PagerState.onboardingFrame(steps: List<OnboardingStep>) = onboardingMarkFrame(steps, currentPage + currentPageOffsetFraction)
