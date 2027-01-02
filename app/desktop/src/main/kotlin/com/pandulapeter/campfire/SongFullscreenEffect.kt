/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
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
 * The app's [window] filling the screen while the song on top is fullscreen ([WindowFullscreen]); the window's own way out of it
 * (macOS's green button) leaves the mode too.
 */
internal class SongFullscreenWindow(window: ComposeWindow, private val fullscreen: SongFullscreen, private val audienceController: AudienceController) {

    private val windowFullscreen = window.fullscreen()
    private val follower = windowFullscreen?.let { SystemFullscreenFollower(isFilled = it.isFilled, request = it::fill, onLeft = { fullscreen.leave() }) }

    val isWanted get() = fullscreen.isOnTop

    /** Whether the window is to be asked for another size for the mode as it [isWanted] now, which [follow] does after this frame. */
    fun isAboutToChange() = follower?.asksFor(isWanted) == true && canFollow()

    fun follow() {
        if (canFollow()) follower?.follow(isWanted)
    }

    fun onRefused() {
        follower?.onRefused()
    }

    fun listen(onFilledChange: (Boolean) -> Unit) = windowFullscreen?.listen { isFilled ->
        onFilledChange(isFilled)
        follower?.onSystemChanged(isFilled)
    }

    private fun canFollow() = !isWanted || !isMacOs || canFillMacScreen(isAudienceShown = audienceController.target.value != null)
}

@Composable
internal fun rememberSongFullscreenWindow(window: ComposeWindow, fullscreen: SongFullscreen, audienceController: AudienceController) =
    remember(window, fullscreen, audienceController) { SongFullscreenWindow(window, fullscreen, audienceController) }

/**
 * Has the [songFullscreenWindow] follow the mode.
 *
 * @param onFilledChange Told whether the window fills the screen, by whomever it was asked to.
 */
@Composable
internal fun SongFullscreenEffect(songFullscreenWindow: SongFullscreenWindow, onFilledChange: (Boolean) -> Unit = {}) {
    DisposableEffect(songFullscreenWindow) {
        val stopListening = songFullscreenWindow.listen(onFilledChange)
        onDispose { stopListening?.invoke() }
    }
    LaunchedEffect(songFullscreenWindow, songFullscreenWindow.isWanted) {
        songFullscreenWindow.follow()
        // A request may be dropped without a word: by macOS while another window of the app is in its own animation, and by
        // a window manager without full screens.
        delay(REQUEST_WAIT)
        songFullscreenWindow.onRefused()
    }
}

/** Well past the second or so a system's animation takes: a full screen entered later than this counts as the user's own. */
private val REQUEST_WAIT = 5.seconds

/**
 * Whether macOS's full screen may be taken: always but where all screens share one space and the audience is shown one of
 * them, which it would turn black ([canFillWithSystemFullScreen]).
 */
private fun canFillMacScreen(isAudienceShown: Boolean) = !isAudienceShown || canFillWithSystemFullScreen()
