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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.onboarding_skip
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit

/**
 * The way out of the whole onboarding, in the window's corner over every page but the last: Skip on a first run, Close
 * where it was opened from Settings. The last page has none, since its own button leaves too, and a skip from there would
 * lose the link offered on it (`FirstRunController.onBackStackChanged`), so a tap while the button fades out there does
 * nothing. A tonal pill, so that it is found without competing with Next.
 *
 * @param isBesidePages Whether it shares its height with the pages ([isOnboardingSkipBesidePages]), which is where its
 *   label is made smaller rather than let it reach over them.
 */
@Composable
internal fun OnboardingSkipButton(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    isOpenedFromSettings: Boolean,
    isBesidePages: Boolean,
    onClose: () -> Unit,
) = AnimatedVisibility(
    modifier = modifier,
    visible = isVisible,
    enter = fadeIn(),
    exit = fadeOut(),
) {
    FilledTonalButton(
        modifier = Modifier.padding(horizontal = SKIP_MARGIN).widthIn(max = if (isBesidePages) SKIP_MAX_WIDTH else Dp.Unspecified),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = SKIP_VERTICAL_PADDING),
        onClick = { if (isVisible) onClose() },
    ) {
        Text(
            text = stringResource(if (isOpenedFromSettings) Res.string.close else Res.string.onboarding_skip),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = LocalTextStyle.current.fontSize.shrinkToFit(),
        )
    }
}

/**
 * The strip kept above the pages for an [OnboardingSkipButton] that is not beside them: its touch target, or its label's
 * line where a large text size makes that taller, less what the pages' own padding already leaves clear above a title.
 */
@Composable
internal fun onboardingSkipRoom(): Dp {
    val lineHeight = with(LocalDensity.current) { MaterialTheme.typography.labelLarge.lineHeight.toDp() }
    return (lineHeight + SKIP_VERTICAL_PADDING * 2).coerceAtLeast(SKIP_TOUCH_TARGET) - SKIP_OVERLAP
}

/** Whether a window [width] wide has room for the widest [OnboardingSkipButton] beside a page as wide as pages get. */
internal fun isOnboardingSkipBesidePages(width: Dp) = width >= ONBOARDING_CONTENT_WIDTH + (SKIP_MAX_WIDTH + SKIP_MARGIN) * 2

private val SKIP_MARGIN = 12.dp
private val SKIP_MAX_WIDTH = 160.dp
private val SKIP_VERTICAL_PADDING = 8.dp
private val SKIP_TOUCH_TARGET = 48.dp
private val SKIP_OVERLAP = 12.dp
