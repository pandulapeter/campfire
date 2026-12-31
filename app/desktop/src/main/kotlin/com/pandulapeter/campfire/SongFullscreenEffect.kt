/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.awt.ComposeWindow
import com.pandulapeter.campfire.presentation.ui.SystemFullscreenFollower
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/**
 * Has the app's [window] fill the screen while the song on top is fullscreen ([WindowFullscreen]); the window's own way out
 * of it (macOS's green button) leaves the mode too.
 *
 * @param onFilledChange Told whether the window fills the screen, by whomever it was asked to.
 */
@Composable
internal fun SongFullscreenEffect(
    window: ComposeWindow,
    fullscreen: SongFullscreen,
    audienceController: AudienceController,
    onFilledChange: (Boolean) -> Unit = {},
) {
    val windowFullscreen = remember(window) { window.fullscreen() } ?: return
    val follower = remember(windowFullscreen, fullscreen) {
        SystemFullscreenFollower(isFilled = windowFullscreen.isFilled, request = windowFullscreen::fill, onLeft = { fullscreen.leave() })
    }
    DisposableEffect(follower) {
        val stopListening = windowFullscreen.listen { isFilled ->
            onFilledChange(isFilled)
            follower.onSystemChanged(isFilled)
        }
        onDispose { stopListening() }
    }
    val isWanted = fullscreen.isOnTop
    LaunchedEffect(follower, isWanted) {
        if (!isWanted || !isMacOs || canFillMacScreen(isAudienceShown = audienceController.target.value != null)) follower.follow(isWanted)
        // A request may be dropped without a word: by macOS while another window of the app is in its own animation, and by
        // a window manager without full screens.
        delay(REQUEST_WAIT)
        follower.onRefused()
    }
}

/** Well past the second or so a system's animation takes: a full screen entered later than this counts as the user's own. */
private val REQUEST_WAIT = 5.seconds

/**
 * Whether macOS's full screen may be taken: always but where all screens share one space and the audience is shown one of
 * them, which it would turn black ([canFillWithSystemFullScreen]).
 */
private fun canFillMacScreen(isAudienceShown: Boolean) = !isAudienceShown || canFillWithSystemFullScreen()
