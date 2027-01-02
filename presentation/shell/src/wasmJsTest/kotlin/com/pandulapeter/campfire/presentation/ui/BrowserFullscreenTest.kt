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

import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.findAppCanvas
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * How the browser's full screen ends, its events in the order Chrome sends them. No test may fill the screen, which takes a
 * press, so the page only says it does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserFullscreenTest {

    private val mode = SongFullscreen(listOf(CampfireDestination.SongDetails(songFileNames = listOf("song.cho"), setlistFileName = null, initialIndex = 0)))
    private var isMicrophoneAskedFor = false

    @Test
    fun `the Escape the browser ends its full screen with is pressed in the app and leaves the mode to it`() = fullscreenTest {
        endFullscreen()
        advanceUntilIdle()
        assertEquals(1, escapesOnCanvas())
        assertTrue(mode.isOnTop)
    }

    @Test
    fun `the mode left on by such an Escape is left and filled again as ever`() = fullscreenTest { browser ->
        endFullscreen()
        advanceUntilIdle()
        mode.toggle()
        browser.follow(mode.isOnTop)
        mode.toggle()
        browser.follow(mode.isOnTop)
        assertTrue(isFilled())
        assertEquals(1, escapesOnCanvas())
    }

    @Test
    fun `a full screen the app ends presses nothing`() = fullscreenTest { browser ->
        mode.toggle()
        browser.follow(mode.isOnTop)
        advanceUntilIdle()
        assertFalse(isFilled())
        assertEquals(0, escapesOnCanvas())
    }

    @Test
    fun `an end told after the app has left the mode leaves the song alone`() = fullscreenTest {
        mode.toggle()
        endFullscreen()
        advanceUntilIdle()
        assertEquals(0, escapesOnCanvas())
    }

    @Test
    fun `switching to another tab presses nothing and ends the mode`() = fullscreenTest {
        endFullscreen()
        setInFront(false)
        advanceUntilIdle()
        assertEquals(0, escapesOnCanvas())
        assertFalse(mode.isOnTop)
    }

    @Test
    fun `switching to another tab and straight back presses nothing and ends the mode`() = fullscreenTest {
        endFullscreen()
        setInFront(false)
        setInFront(true)
        advanceUntilIdle()
        assertEquals(0, escapesOnCanvas())
        assertFalse(mode.isOnTop)
    }

    @Test
    fun `an end told only as the page comes back from another tab presses nothing`() = fullscreenTest {
        endFullscreen(isTold = false)
        setInFront(false)
        setInFront(true)
        tellFullscreenChange()
        advanceUntilIdle()
        assertEquals(0, escapesOnCanvas())
        assertFalse(mode.isOnTop)
    }

    @Test
    fun `the browser asking for the microphone presses nothing and ends the mode`() = fullscreenTest {
        isMicrophoneAskedFor = true
        endFullscreen()
        advanceUntilIdle()
        assertEquals(0, escapesOnCanvas())
        assertFalse(mode.isOnTop)
    }

    @Test
    fun `the page is on its way to its other size from the press until the browser has given it that`() = fullscreenTest { browser ->
        browser.expect(false)
        assertEquals(WindowPhase.ANIMATING, browser.phase)
        mode.toggle()
        browser.follow(mode.isOnTop)
        assertEquals(WindowPhase.LANDING, browser.phase)
    }

    @Test
    fun `a page that has its size already is not waited for`() = fullscreenTest { browser ->
        browser.expect(true)
        assertEquals(WindowPhase.AT_REST, browser.phase)
    }

    @Test
    fun `a browser that never answers is waited for only so long`() = fullscreenTest { browser ->
        browser.expect(false)
        browser.endPhase()
        assertEquals(WindowPhase.AT_REST, browser.phase)
    }

    /** Runs [test] with the mode on and the page filling the screen, over a canvas that counts the Escapes it hears. */
    private fun fullscreenTest(test: suspend TestScope.(BrowserFullscreen) -> Unit) = runTest {
        standInForBrowser()
        startForwardingEscapeKey(::findAppCanvas)
        val browser = BrowserFullscreen(mode, this) { isMicrophoneAskedFor }
        browser.startWatching()
        try {
            mode.toggle()
            browser.follow(mode.isOnTop)
            assertTrue(isFilled())
            test(browser)
        } finally {
            browser.stopWatching()
            stopForwardingEscapeKey()
            restoreBrowser()
        }
    }
}

private fun standInForBrowser(): Unit = js(
    """{
        var stand = window.campfireTestBrowser = { isFilled: false, isInFront: true, escapes: 0, canvas: document.createElement('canvas') };
        stand.canvas.addEventListener('keydown', function (event) { if (event.key === 'Escape') { stand.escapes++; event.preventDefault(); } });
        document.body.prepend(stand.canvas);
        var fill = function (isFilled) {
            stand.isFilled = isFilled;
            document.dispatchEvent(new Event('fullscreenchange'));
            return Promise.resolve();
        };
        Object.defineProperty(document, 'fullscreenElement', { configurable: true, get: function () { return stand.isFilled ? document.documentElement : null; } });
        Object.defineProperty(document, 'visibilityState', { configurable: true, get: function () { return stand.isInFront ? 'visible' : 'hidden'; } });
        document.hasFocus = function () { return stand.isInFront; };
        document.exitFullscreen = function () { return fill(false); };
        document.documentElement.requestFullscreen = function () { return fill(true); };
    }"""
)

/** Takes the stand-ins away, which uncovers what the browser's own prototypes hold. */
private fun restoreBrowser(): Unit = js(
    """{
        window.campfireTestBrowser.canvas.remove();
        delete window.campfireTestBrowser;
        ['fullscreenElement', 'visibilityState', 'hasFocus', 'exitFullscreen'].forEach(function (name) { delete document[name]; });
        delete document.documentElement.requestFullscreen;
    }"""
)

private fun endFullscreen(isTold: Boolean = true) {
    unfill()
    if (isTold) tellFullscreenChange()
}

private fun unfill(): Unit = js("{ window.campfireTestBrowser.isFilled = false; }")

private fun tellFullscreenChange(): Unit = js("{ document.dispatchEvent(new Event('fullscreenchange')); }")

private fun setInFront(isInFront: Boolean): Unit = js(
    "{ window.campfireTestBrowser.isInFront = isInFront; document.dispatchEvent(new Event('visibilitychange')); }"
)

private fun isFilled(): Boolean = js("window.campfireTestBrowser.isFilled")

private fun escapesOnCanvas(): Int = js("window.campfireTestBrowser.escapes")
