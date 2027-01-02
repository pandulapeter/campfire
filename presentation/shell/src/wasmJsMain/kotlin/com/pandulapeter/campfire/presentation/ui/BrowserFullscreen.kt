/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.time.Duration.Companion.milliseconds

/**
 * Has the browser fill the screen with the page while the song on top is fullscreen ([BrowserFullscreen]), and tells the [content]
 * of the other size the page gets by it ([LocalWindowPhase]). The browser takes the request only shortly after a press, and an
 * iPhone's never: the mode goes on in the page then.
 */
@Composable
internal fun ProvideBrowserFullscreen(fullscreen: SongFullscreen, isMicrophoneAskedFor: () -> Boolean, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val browserFullscreen = remember(fullscreen) { BrowserFullscreen(fullscreen, scope, isMicrophoneAskedFor) }
    DisposableEffect(browserFullscreen) {
        browserFullscreen.startWatching()
        onDispose { browserFullscreen.stopWatching() }
    }
    val isWanted = fullscreen.isOnTop
    // Written before the content reads it, so that the mode's own first frame knows of the page's other size.
    remember(browserFullscreen, isWanted) { browserFullscreen.expect(isWanted) }
    LaunchedEffect(browserFullscreen, isWanted) { browserFullscreen.follow(isWanted) }
    LaunchedEffect(browserFullscreen, browserFullscreen.phase) { browserFullscreen.endPhase() }
    CompositionLocalProvider(LocalWindowPhase provides browserFullscreen.phase, content = content)
}

/**
 * The browser's full screen, following [fullscreen]. An end of it nobody here asked for is a Back press the page never heard:
 * the browser keeps the Escape, or Android's Back, that ends it. So it is pressed here ([pressUnheardEscape]), and stops what
 * plays or closes a sheet with the mode left on, in the page alone, where the next one is heard. F11 and an iPad's own way out
 * cannot be told from it and do the same.
 *
 * The browser also ends it as another tab takes the page's place and to ask for the microphone (Firefox). Those are no press, and
 * a sound is not to stop for them nor the tuner to close under its question: they only end the mode.
 *
 * @param isMicrophoneAskedFor Whether the browser may be asking for the microphone just now.
 */
internal class BrowserFullscreen(
    private val fullscreen: SongFullscreen,
    private val scope: CoroutineScope,
    private val isMicrophoneAskedFor: () -> Boolean,
) {
    private val follower = SystemFullscreenFollower(isFilled = isPageFullscreen(), request = ::requestPageFullscreen, onLeft = ::onLeft)
    private var isPageAway = false

    /** Where the page is on its way to the size the browser gives it for the mode. */
    var phase by mutableStateOf(WindowPhase.AT_REST)
        private set

    /** Takes a change [follow] is about to ask for as one begun: the song waits for it instead of setting off for a place in the page as it was. */
    fun expect(isWanted: Boolean) {
        if (follower.asksFor(isWanted)) phase = WindowPhase.ANIMATING
    }

    /** Waits for the [phase] to have run its time. */
    suspend fun endPhase() {
        when (phase) {
            WindowPhase.AT_REST -> return
            // Not every browser says that it does nothing.
            WindowPhase.ANIMATING -> delay(MAX_CHANGE)
            // The frame that lays the page out at its new size, and the next for what that layout hands up.
            WindowPhase.LANDING -> repeat(2) { withFrameNanos { } }
        }
        phase = WindowPhase.AT_REST
    }

    fun follow(isWanted: Boolean) = follower.follow(isWanted)

    fun startWatching() = startWatchingPageFullscreen(
        onChanged = { isFilled, isPageAway ->
            this.isPageAway = isPageAway
            if (phase == WindowPhase.ANIMATING) phase = WindowPhase.LANDING
            follower.onSystemChanged(isFilled)
        },
        onRefused = {
            phase = WindowPhase.AT_REST
            follower.onRefused()
        },
    )

    fun stopWatching() = stopWatchingPageFullscreen()

    private fun onLeft() {
        if (isPageAway || isMicrophoneAskedFor()) {
            fullscreen.leave()
            return
        }
        scope.launch {
            // A tab switched away from is told of its full screen's end first, and only then that it is hidden. It may be
            // back in front by the end of the wait, which a browser draws out in a hidden page.
            delay(PAGE_HIDING_WAIT)
            // The mode may have been left by the app just before, with nothing for the press to leave but the song.
            if (!fullscreen.isOnTop) return@launch
            println("Song fullscreen: ended by the browser")
            if (!isPageAway && isPageInFront()) pressUnheardEscape() else fullscreen.leave()
        }
    }
}

private val PAGE_HIDING_WAIT = 150.milliseconds

/** Past what a browser takes to fill the screen with a page, or to give it back. */
private val MAX_CHANGE = 700.milliseconds

private fun isPageInFront(): Boolean = js("document.visibilityState === 'visible' && document.hasFocus()")

private fun isPageFullscreen(): Boolean = js("!!document.fullscreenElement")

/**
 * Tells [onChanged] whether the page fills the screen, and whether that ended while the page was away: a hidden page gets
 * its `fullscreenchange` only once it is back, which would pass for a press made there, so its hiding and coming back are looked at too.
 */
private fun startWatchingPageFullscreen(onChanged: (isFilled: Boolean, isPageAway: Boolean) -> Unit, onRefused: () -> Unit): Unit = js(
    """{
        window.campfireFullscreenRefused = onRefused;
        window.campfireFullscreenChanged = function () { onChanged(!!document.fullscreenElement, false); };
        window.campfireFullscreenVisibilityChanged = function () { if (!document.fullscreenElement) onChanged(false, true); };
        document.addEventListener('fullscreenchange', window.campfireFullscreenChanged);
        document.addEventListener('visibilitychange', window.campfireFullscreenVisibilityChanged);
    }"""
)

private fun stopWatchingPageFullscreen(): Unit = js(
    """{
        document.removeEventListener('fullscreenchange', window.campfireFullscreenChanged);
        document.removeEventListener('visibilitychange', window.campfireFullscreenVisibilityChanged);
        window.campfireFullscreenChanged = null;
        window.campfireFullscreenVisibilityChanged = null;
        window.campfireFullscreenRefused = null;
    }"""
)

private fun requestPageFullscreen(isFilled: Boolean): Unit = js(
    """{
        var refuse = function (error) {
            console.log('Song fullscreen: the browser does not fill the screen: ' + error);
            if (window.campfireFullscreenRefused) window.campfireFullscreenRefused();
        };
        if (!isFilled) {
            if (document.fullscreenElement) document.exitFullscreen().catch(function () {});
        } else if (document.documentElement.requestFullscreen) {
            document.documentElement.requestFullscreen({ navigationUI: 'hide' }).catch(refuse);
        } else {
            refuse('not supported');
        }
    }"""
)
