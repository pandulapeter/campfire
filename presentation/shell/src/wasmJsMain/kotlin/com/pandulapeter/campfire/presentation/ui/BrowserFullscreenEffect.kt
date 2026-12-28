/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Has the browser fill the screen with the page while the song on top is fullscreen. Its own Escape leaves that without the
 * page hearing the key, which then leaves the mode as well. The browser takes the request only shortly after a press, and an
 * iPhone's never: the mode goes on in the page then.
 */
@Composable
internal fun BrowserFullscreenEffect(fullscreen: SongFullscreen) {
    val follower = remember(fullscreen) {
        SystemFullscreenFollower(isFilled = isPageFullscreen(), request = ::requestPageFullscreen, onLeft = { fullscreen.leave() })
    }
    DisposableEffect(follower) {
        startWatchingPageFullscreen(onChanged = follower::onSystemChanged, onRefused = follower::onRefused)
        onDispose { stopWatchingPageFullscreen() }
    }
    val isWanted = fullscreen.isOnTop
    LaunchedEffect(follower, isWanted) { follower.follow(isWanted) }
}

private fun isPageFullscreen(): Boolean = js("!!document.fullscreenElement")

private fun startWatchingPageFullscreen(onChanged: (Boolean) -> Unit, onRefused: () -> Unit): Unit = js(
    """{
        window.campfireFullscreenRefused = onRefused;
        window.campfireFullscreenChanged = function () { onChanged(!!document.fullscreenElement); };
        document.addEventListener('fullscreenchange', window.campfireFullscreenChanged);
    }"""
)

private fun stopWatchingPageFullscreen(): Unit = js(
    """{
        document.removeEventListener('fullscreenchange', window.campfireFullscreenChanged);
        window.campfireFullscreenChanged = null;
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
