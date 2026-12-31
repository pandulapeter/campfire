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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.pointer.PointerIcon
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.localization.ApplyLanguagePreference
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrames
import com.pandulapeter.campfire.presentation.ui.platform.findAppCanvas
import com.pandulapeter.campfire.presentation.ui.screens.audience.AudienceWindowContent
import kotlin.js.ExperimentalWasmJsInterop

/** Whether index.html found that this page is the audience's (`?display`), which holds no library and starts no app. */
fun isAudienceDisplay(): Boolean = js("typeof window.campfireDisplay === 'string'")

/**
 * The web build as the audience's window: it draws what the app's own page sends it ([AudienceWindowEffect]) and has
 * nothing of the app beside it, neither its library nor its preferences, the language of its button coming with its
 * address.
 */
@Composable
fun CampfireWebAudience() {
    ApplyLanguagePreference(AppLanguage.entries.firstOrNull { it.id == displayLanguage() })
    PageLanguageEffect()
    var frame by remember { mutableStateOf<AudienceFrame?>(null) }
    var isScreenFilled by remember { mutableStateOf(false) }
    AudienceWindowContent(
        frame = frame,
        isScreenFilled = isScreenFilled,
        hiddenPointer = PointerIcon("none"),
        onFillScreenChange = ::fillScreen,
    )
    val isLight = frame?.isLight == true
    LaunchedEffect(isLight) { paintAroundPage(if (isLight) "#fff" else "#000") }
    DisposableEffect(Unit) {
        startDisplaying(
            onFrame = { text -> AudienceFrames.decode(text)?.let { frame = it.frame } },
            onScreenFilledChange = { isScreenFilled = it },
        )
        onDispose { stopDisplaying() }
    }
    DisposableEffect(Unit) {
        startWatchingGraphics(findAppCanvas()) {
            println("Audience screen: the browser took the graphics context away, starting the page again.")
            restartDisplay()
        }
        onDispose { stopWatchingGraphics() }
    }
    LaunchedEffect(Unit) {
        // As in the app: a frame resumes this while it is still being put together, and the second one follows it drawn.
        repeat(2) { withFrameNanos { } }
        dismissLoadingScreen()
    }
}

/**
 * Starts the page again with the graphics it lost, as the app's own does ([GraphicsLossEffect]), but with nothing to write
 * first, since it asks for its frame anew, and nothing to say: the audience has a black screen until then. One that has
 * only just started waits a little, so that a browser taking them away again and again is not asked without a pause, and a
 * hidden one until it is shown, since a browser may refuse it new graphics.
 */
private fun restartDisplay(): Unit = js(
    """{
        var restart = function () {
            if (document.visibilityState === 'hidden') {
                document.addEventListener('visibilitychange', restart, { once: true });
            } else {
                location.reload();
            }
        };
        setTimeout(restart, performance.now() < 60000 ? 5000 : 0);
    }""",
)

private fun displayLanguage(): String = js("window.campfireDisplay || ''")

/**
 * Asks the app's page for what to show, and hands it the keys pressed here, F aside, which fills the screen as it does
 * wherever video is watched. What the browser does with a key of its own (Escape, or any with Ctrl or Cmd) stays the browser's.
 */
private fun startDisplaying(onFrame: (String) -> Unit, onScreenFilledChange: (Boolean) -> Unit): Unit = js(
    """{
        var channel = new BroadcastChannel('$BROADCAST_CHANNEL');
        channel.onmessage = function (event) { if (event.data !== 'hello') onFrame(event.data); };
        channel.postMessage('hello');
        var onKey = function (event) {
            if (event.ctrlKey || event.metaKey || event.altKey || event.key === 'Escape') return;
            event.preventDefault();
            event.stopImmediatePropagation();
            if (event.code === 'KeyF') {
                if (event.type === 'keydown' && !event.repeat) window.campfireFillScreen(!document.fullscreenElement);
            } else if (window.opener && !window.opener.closed && window.opener.campfireAudienceKey) {
                window.opener.campfireAudienceKey(event);
            }
        };
        // A window the browser opened filling its screen has no element that does.
        var onResize = function () {
            onScreenFilledChange(!!document.fullscreenElement || (window.innerWidth === screen.width && window.innerHeight === screen.height));
        };
        window.campfireFillScreen = function (isFilled) {
            if (isFilled) {
                document.documentElement.requestFullscreen().catch(function (error) { console.log('Audience screen: ' + error.message); });
            } else if (document.fullscreenElement) {
                document.exitFullscreen();
            } else {
                // Opened filling its screen by the browser, it has no smaller size to go back to.
                window.close();
            }
        };
        window.addEventListener('keydown', onKey, true);
        window.addEventListener('keyup', onKey, true);
        window.addEventListener('resize', onResize);
        document.addEventListener('fullscreenchange', onResize);
        onResize();
        window.campfireStopDisplaying = function () {
            channel.close();
            window.removeEventListener('keydown', onKey, true);
            window.removeEventListener('keyup', onKey, true);
            window.removeEventListener('resize', onResize);
            document.removeEventListener('fullscreenchange', onResize);
        };
    }"""
)

/** What the browser shows beside the canvas, as a window is resized faster than its page is drawn. */
private fun paintAroundPage(color: String): Unit = js("{ document.documentElement.style.background = color; }")

private fun stopDisplaying(): Unit = js("window.campfireStopDisplaying()")

private fun fillScreen(isFilled: Boolean): Unit = js("window.campfireFillScreen(isFilled)")
