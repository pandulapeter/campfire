/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The text a page of the pager shows. The first swap of a page from loading to its lyrics lays the whole song out in one
 * frame, so a page that is neither on screen nor being swiped to is held back from it until the pager has come to rest,
 * or it would land in the middle of the settle animation. A page shows its lyrics once and keeps them, a newer text
 * included; only that first swap waits.
 */
@Composable
internal fun rememberShownText(text: String?, isFollowingGesture: Boolean, isPagerMoving: Boolean): String? {
    var hasShownLyrics by remember { mutableStateOf(text != null) }
    val shownText = if (!hasShownLyrics && !isFollowingGesture && isPagerMoving) null else text
    if (shownText != null && !hasShownLyrics) SideEffect { hasShownLyrics = true }
    return shownText
}
