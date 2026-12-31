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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrames
import com.pandulapeter.campfire.presentation.ui.audience.AudienceScreenListing
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.platform.findAppCanvas
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter

/**
 * The audience screen of the web build: a window of the browser's holding this same page in its display mode
 * ([CampfireWebAudience]), which is told what to show over a [BROADCAST_CHANNEL]. The window is opened by the press that
 * asks for it, and never without one, since a browser blocks those.
 *
 * Chrome and Edge can also say which screens there are, once the user lets them, and put the window on one: they are asked
 * as the picker opens, and only where there is a second screen to find.
 *
 * Nothing is offered on a phone or a tablet, whose browsers open the window as a tab over the performer's page.
 */
@Composable
internal fun AudienceWindowEffect(controller: AudienceController, language: AppLanguage?) {
    val shownLanguage by rememberUpdatedState(language)
    val places = remember { mutableMapOf<String, ScreenPlace>() }
    LaunchedEffect(controller) {
        if (!canPlaceWindows()) return@LaunchedEffect
        var wasRefused = false
        controller.onTargetsChanged(targets = listOf(AudienceTarget.NewWindow), screenListing = screenListing(wasRefused))
        controller.isPickerOpen.collectLatest { isPickerOpen ->
            if (isPickerOpen) {
                if (places.isEmpty()) controller.onTargetsChanged(targets = listOf(AudienceTarget.NewWindow), screenListing = screenListing(wasRefused))
                startWatchingScreens(
                    onReset = places::clear,
                    onScreen = { label, left, top, width, height, scale ->
                        // The browser gives a screen no identifier: where it is tells two of the same name apart.
                        places["$label@$left,$top"] = ScreenPlace(label, left, top, width, height, scale)
                    },
                    onDone = {
                        wasRefused = false
                        controller.onTargetsChanged(places.map { (id, place) -> place.toTarget(id) } + AudienceTarget.NewWindow)
                    },
                    onRefused = {
                        wasRefused = true
                        controller.onTargetsChanged(
                            targets = places.map { (id, place) -> place.toTarget(id) } + AudienceTarget.NewWindow,
                            screenListing = AudienceScreenListing.NOT_PERMITTED,
                        )
                    },
                )
            }
        }
    }
    LaunchedEffect(controller) {
        // Where the window went by itself, which is no pick to open another one for.
        var movedTo: AudienceTarget? = null
        controller.target.filter { it == null || it != movedTo }.collectLatest { target ->
            movedTo = null
            if (target == null) return@collectLatest
            val place = (target as? AudienceTarget.Screen)?.let { places[it.id] }
            val isOpen = openAudienceWindow(
                query = "?display=${(shownLanguage ?: AppLanguage.SYSTEM_DEFAULT).id}",
                features = place?.features ?: NEW_WINDOW_FEATURES,
            )
            if (!isOpen) return@collectLatest controller.onTargetRefused()
            try {
                var isFilled = false
                while (isAudienceWindowOpen()) {
                    val wasFilled = isFilled
                    isFilled = isAudienceWindowFilled()
                    if (isFilled != wasFilled) {
                        // Filled where the browser does not say which screen that is, it is a window to the app still.
                        val filled = if (isFilled) places.entries.firstOrNull { it.value.isUnderAudienceWindow() } else null
                        movedTo = filled?.let { (id, place) -> place.toTarget(id) } ?: AudienceTarget.NewWindow.takeUnless { isFilled }
                        movedTo?.let(controller::onTargetMoved)
                    }
                    delay(WINDOW_CHECK_INTERVAL)
                }
                controller.stop()
            } finally {
                closeAudienceWindow()
            }
        }
    }
    LaunchedEffect(controller) { controller.frame.collect { sendAudienceFrame(AudienceFrames.encode(it)) } }
    DisposableEffect(controller) {
        startAnsweringAudienceWindow(findCanvas = ::findAppCanvas, onHello = { sendAudienceFrame(AudienceFrames.encode(controller.frame.value)) })
        onDispose { stopAnsweringAudienceWindow() }
    }
}

/** Where a screen lies among the others, in the browser's own units. */
private class ScreenPlace(val label: String, val left: Int, val top: Int, val width: Int, val height: Int, val scale: Double) {

    /** A browser that cannot open a window filling its screen leaves this one as large as the screen lets it be. */
    val features get() = "popup,left=$left,top=$top,width=$width,height=$height,fullscreen"

    /** Whether the audience's window is on this screen: where it begins, as a window filling a screen begins with it. */
    fun isUnderAudienceWindow() = isAudienceWindowAt(left, top)

    fun toTarget(id: String) = AudienceTarget.Screen(id = id, name = label, size = (width * scale).toInt() to (height * scale).toInt())
}

/** What can be said of the screens before the browser is asked for them, [wasRefused] being its last answer. */
private fun screenListing(wasRefused: Boolean) = when {
    isKnownToBeOnOnlyScreen() -> AudienceScreenListing.LISTED
    !canListScreens() -> AudienceScreenListing.UNSUPPORTED_BY_BROWSER
    wasRefused -> AudienceScreenListing.NOT_PERMITTED
    else -> AudienceScreenListing.PENDING
}

private fun canListScreens(): Boolean = js("!!window.getScreenDetails")

/** Chrome and Edge say this much without asking the user; the others say nothing. */
private fun isKnownToBeOnOnlyScreen(): Boolean = js("window.screen.isExtended === false")

private fun canPlaceWindows(): Boolean = js("!!window.BroadcastChannel && window.matchMedia('(hover: hover) and (pointer: fine)').matches")

/**
 * Reports every screen but the one this window is on, now and whenever one comes or goes, where the browser can say and the
 * user lets it. Asked again each time the picker opens, which the browser answers by itself after the first time.
 */
private fun startWatchingScreens(
    onReset: () -> Unit,
    onScreen: (label: String, left: Int, top: Int, width: Int, height: Int, scale: Double) -> Unit,
    onDone: () -> Unit,
    onRefused: () -> Unit,
): Unit = js(
    """{
        if (!window.getScreenDetails || !window.screen.isExtended) return;
        window.getScreenDetails().then(function (details) {
            var report = function () {
                onReset();
                details.screens.forEach(function (screen) {
                    if (screen === details.currentScreen) return;
                    onScreen(screen.label || '', screen.left, screen.top, screen.width, screen.height, screen.devicePixelRatio);
                });
                onDone();
            };
            details.onscreenschange = report;
            report();
        }, function () {
            console.log('Audience screen: the browser does not say which screens there are');
            onRefused();
        });
    }"""
)

/**
 * Whether the browser opened the window, which it refuses where the user has it block them. Always a new one: by a name it
 * could be the one just closed, or that of the app in another tab.
 */
private fun openAudienceWindow(query: String, features: String): Boolean = js(
    """{
        window.campfireAudienceWindow = window.open(new URL('.', document.baseURI).href + query, '_blank', features);
        return !!window.campfireAudienceWindow;
    }"""
)

private fun isAudienceWindowOpen(): Boolean = js("!!window.campfireAudienceWindow && !window.campfireAudienceWindow.closed")

/** As the window itself tells (`startDisplaying`): by its element, or by its size where the browser opened it filling the screen. */
private fun isAudienceWindowFilled(): Boolean = js(
    """{
        var opened = window.campfireAudienceWindow;
        if (!opened || opened.closed || !opened.document) return false;
        return !!opened.document.fullscreenElement || (opened.innerWidth === opened.screen.width && opened.innerHeight === opened.screen.height);
    }"""
)

private fun isAudienceWindowAt(left: Int, top: Int): Boolean =
    js("!!window.campfireAudienceWindow && window.campfireAudienceWindow.screenX === left && window.campfireAudienceWindow.screenY === top")

private fun closeAudienceWindow(): Unit = js(
    """{
        if (window.campfireAudienceWindow) window.campfireAudienceWindow.close();
        window.campfireAudienceWindow = null;
    }"""
)

/**
 * Listens to the audience's window: its hello, as it starts and as it is loaded again, and the keys pressed in it. The
 * browser gives a new window the keyboard, and a pedal has to go on turning the performer's pages: its keys are pressed
 * again here, on the app's canvas. Gone with this page, the window goes too, there being nobody left to turn its pages.
 */
private fun startAnsweringAudienceWindow(findCanvas: () -> JsAny?, onHello: () -> Unit): Unit = js(
    """{
        if (!window.BroadcastChannel) return;
        var channel = new BroadcastChannel('$BROADCAST_CHANNEL');
        channel.onmessage = function (event) { if (event.data === 'hello') onHello(); };
        window.campfireAudienceChannel = channel;
        window.campfireAudienceKey = function (event) {
            var canvas = findCanvas();
            if (!canvas) return;
            canvas.dispatchEvent(new KeyboardEvent(event.type, {
                key: event.key,
                code: event.code,
                keyCode: event.keyCode,
                shiftKey: event.shiftKey,
                repeat: event.repeat,
                bubbles: true,
                composed: true,
                cancelable: true
            }));
        };
        window.campfireAudienceLeave = function () { if (window.campfireAudienceWindow) window.campfireAudienceWindow.close(); };
        window.addEventListener('pagehide', window.campfireAudienceLeave);
    }"""
)

private fun stopAnsweringAudienceWindow(): Unit = js(
    """{
        if (!window.campfireAudienceChannel) return;
        window.campfireAudienceChannel.close();
        window.campfireAudienceChannel = null;
        window.campfireAudienceKey = null;
        window.removeEventListener('pagehide', window.campfireAudienceLeave);
    }"""
)

private fun sendAudienceFrame(text: String): Unit = js("{ if (window.campfireAudienceChannel) window.campfireAudienceChannel.postMessage(text); }")

/** What the two pages meet on, one of this name for every page of the website. */
internal const val BROADCAST_CHANNEL = "campfire-audience"

private const val NEW_WINDOW_FEATURES = "popup,width=960,height=540"

/** The browser tells nobody of a window closed. */
private val WINDOW_CHECK_INTERVAL = 500.milliseconds
