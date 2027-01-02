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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.SongFullscreen
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import java.awt.EventQueue
import java.awt.Frame
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.jupiter.api.Assumptions.assumeTrue

/** The app's window following a song's fullscreen mode, a real one, which takes a display: run by `audienceWindowTest` alone. */
@OptIn(ExperimentalComposeUiApi::class)
class SongFullscreenWindowTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val song = CampfireDestination.SongDetails(songFileNames = listOf("song.cho"), setlistFileName = null, initialIndex = 0)
    private val backStack = mutableStateListOf<CampfireDestination>(song)
    private val mode = SongFullscreen(backStack)
    private var window: ComposeWindow? = null
    private var isScreenFilled by mutableStateOf(false)
    private val contentSizes = CopyOnWriteArrayList<IntSize>()
    private val contentPhases = CopyOnWriteArrayList<WindowPhase>()
    private var isOver by mutableStateOf(false)
    private val app = thread {
        application(exitProcessOnExit = false) {
            if (isOver) {
                LaunchedEffect(Unit) { exitApplication() }
            } else {
                val windowState = rememberWindowState()
                SwingWindow(
                    onCloseRequest = {},
                    title = "App",
                    state = windowState,
                    init = { it.extendContentIntoTitleBar(isScreenFilled = { isScreenFilled }) },
                ) {
                    // As the app's title bar asks, beside which the mode has to hear the window too.
                    rememberIsFullscreen(window = window, windowState = windowState, isScreenFilled = isScreenFilled)
                    val audienceController = remember { AudienceController(scope, flowOf(true), MessageSink(scope)) }
                    val songFullscreenWindow = rememberSongFullscreenWindow(window, mode, audienceController)
                    SongFullscreenEffect(songFullscreenWindow) { isScreenFilled = it }
                    LaunchedEffect(window) { this@SongFullscreenWindowTest.window = window }
                    ProvideWindowPhase(window, songFullscreenWindow) {
                        val phase by rememberUpdatedState(LocalWindowPhase.current)
                        Box(
                            modifier = Modifier.fillMaxSize().onSizeChanged {
                                contentSizes += it
                                contentPhases += phase
                            },
                        )
                    }
                }
            }
        }
    }

    @AfterTest
    fun closeWindow() {
        isOver = true
        app.join(WAIT)
        scope.cancel()
    }

    @Test
    fun `the window fills the screen for the mode and goes back to where it was`() = withFullscreen {
        val before = settledBounds()
        repeat(2) {
            onEventThread { mode.toggle() }
            waitUntil("the window fills the screen") { isScreenFilled && isFillingScreen() }
            onEventThread { mode.toggle() }
            waitUntil("the window is back") { !isScreenFilled && window!!.bounds == before }
        }
    }

    @Test
    fun `the content is given the size of the full screen once and its own back once as the window lands`() = withFullscreen {
        settledBounds()
        val before = contentSizes.last()
        contentSizes.clear()
        contentPhases.clear()
        onEventThread { mode.toggle() }
        waitUntil("the content fills the screen") { isFillingScreen() && contentSizes.lastOrNull()?.width == contentWidth() }
        settledBounds()
        assertEquals(1, contentSizes.size, "The sizes on the way in: $contentSizes")
        assertEquals(listOf(WindowPhase.LANDING), contentPhases.toList())
        contentSizes.clear()
        contentPhases.clear()
        onEventThread { mode.toggle() }
        waitUntil("the content is back") { contentSizes.lastOrNull() == before }
        settledBounds()
        assertEquals(listOf(before), contentSizes.toList())
        assertEquals(listOf(WindowPhase.LANDING), contentPhases.toList())
    }

    @Test
    fun `a maximized window is maximized again`() = withFullscreen {
        settledBounds()
        onEventThread { window!!.extendedState = Frame.MAXIMIZED_BOTH }
        waitUntil("the window is maximized") { window!!.extendedState == Frame.MAXIMIZED_BOTH }
        val before = settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the window fills the screen") { isScreenFilled && isFillingScreen() }
        onEventThread { mode.toggle() }
        waitUntil("the window is back") { !isScreenFilled && window!!.bounds == before && window!!.extendedState == Frame.MAXIMIZED_BOTH }
    }

    @Test
    fun `a window minimized meanwhile fills the screen again and is back where it was after the mode`() = withFullscreen {
        // Neither macOS nor a window manager without a taskbar minimizes a full screen window.
        assumeTrue(isWindows)
        val before = settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the window fills the screen") { isScreenFilled && isFillingScreen() }
        onEventThread { window!!.extendedState = Frame.ICONIFIED }
        waitUntil("the window is minimized") { window!!.extendedState and Frame.ICONIFIED != 0 }
        Thread.sleep(SETTLE_WAIT)
        assertEquals(true to true, onEventThread { mode.isOnTop to isScreenFilled })
        onEventThread { window!!.extendedState = Frame.NORMAL }
        waitUntil("the window fills the screen again") { isScreenFilled && isFillingScreen() }
        onEventThread { mode.toggle() }
        waitUntil("the window is back") { !isScreenFilled && window!!.bounds == before }
    }

    @Test
    fun `a window maximized while it fills the screen is back as it was before`() = withFullscreen {
        assumeTrue(isWindows)
        val before = settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the window fills the screen") { isScreenFilled && isFillingScreen() }
        onEventThread { window!!.extendedState = Frame.MAXIMIZED_BOTH }
        waitUntil("the window is maximized") { window!!.extendedState == Frame.MAXIMIZED_BOTH }
        settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the window is back") { !isScreenFilled && window!!.bounds == before && window!!.extendedState == Frame.NORMAL }
    }

    @Test
    fun `a window snapped to half of the screen is back in its half`() = withFullscreen {
        assumeTrue(isWindows)
        val floating = settledBounds()
        // The system's own keys, sent only once a click on the window has given it the focus.
        onEventThread { window!!.isAlwaysOnTop = true }
        Robot().run {
            mouseMove(floating.x + floating.width / 2, floating.y + floating.height / 2)
            mousePress(InputEvent.BUTTON1_DOWN_MASK)
            mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
            waitForIdle()
            Thread.sleep(SETTLE_WAIT)
            keyPress(KeyEvent.VK_WINDOWS)
            keyPress(KeyEvent.VK_LEFT)
            keyRelease(KeyEvent.VK_LEFT)
            keyRelease(KeyEvent.VK_WINDOWS)
        }
        onEventThread { window!!.isAlwaysOnTop = false }
        waitUntil("the window is snapped") { window!!.bounds != floating }
        val snapped = settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the window fills the screen") { isScreenFilled && isFillingScreen() }
        onEventThread { mode.toggle() }
        waitUntil("the window is back in its half") { !isScreenFilled && window!!.bounds == snapped }
    }

    @Test
    fun `leaving the full screen by the system leaves the mode`() = withFullscreen { fullscreen ->
        settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the window fills the screen") { isScreenFilled }
        onEventThread { fullscreen.fill(false) }
        waitUntil("the mode has ended") { !mode.isOnTop && !isScreenFilled }
    }

    @Test
    fun `a change of mind at once ends as the last one said`() = withFullscreen {
        val before = settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the mode is asked for") { mode.isOnTop }
        Thread.sleep(50)
        onEventThread { mode.toggle() }
        Thread.sleep(3_000)
        assertEquals(false to before, onEventThread { isScreenFilled to window!!.bounds })
        waitUntil("the content has the size of the window") { contentSizes.last().width == contentWidth() }
    }

    @Test
    fun `another screen over the song lets go of the full screen until it is gone`() = withFullscreen {
        settledBounds()
        onEventThread { mode.toggle() }
        waitUntil("the window fills the screen") { isScreenFilled }
        onEventThread { backStack += CampfireDestination.Settings }
        waitUntil("the window is back") { !isScreenFilled }
        onEventThread { backStack.removeAt(backStack.lastIndex) }
        waitUntil("the window fills the screen again") { isScreenFilled && mode.isOnTop }
    }

    private fun withFullscreen(test: (WindowFullscreen) -> Unit) {
        waitUntil("the window is open") { window?.isShowing == true }
        val fullscreen = onEventThread { window!!.fullscreen() }
        test(checkNotNull(fullscreen) { "The JDK no longer offers the window's full screen, no window manager runs, or the Windows helper was not built." })
    }

    /** Where the window has come to rest, the window manager having put its frame around it. */
    private fun settledBounds(): Rectangle {
        var bounds = onEventThread { window!!.bounds }
        while (true) {
            Thread.sleep(SETTLE_WAIT)
            val now = onEventThread { window!!.bounds }
            if (now == bounds) return now
            bounds = now
        }
    }

    /** Of its width alone on a Mac, whose laptops' screens are not filled beside the camera. */
    private fun isFillingScreen() = window!!.let {
        val screen = it.graphicsConfiguration.bounds
        it.contentPane.width == screen.width && if (isMacOs) it.height > screen.height * 9 / 10 else it.contentPane.height == screen.height
    }

    private fun contentWidth() = window!!.let { (it.contentPane.width * it.graphicsConfiguration.defaultTransform.scaleX).roundToInt() }

    private fun <T> onEventThread(action: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + WAIT * 1_000_000
        while (!onEventThread(condition)) {
            Thread.sleep(20)
            check(System.nanoTime() < end) { "Never so that $what: mode ${mode.isOnTop}, filled $isScreenFilled, bounds ${window?.bounds}." }
        }
    }

    private companion object {
        const val WAIT = 20_000L
        const val SETTLE_WAIT = 500L
    }
}
