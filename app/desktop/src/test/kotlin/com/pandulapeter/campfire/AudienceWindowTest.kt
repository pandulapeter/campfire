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

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import java.awt.EventQueue
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.KeyboardFocusManager
import java.awt.Point
import java.awt.Robot
import java.awt.Toolkit
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.awt.event.WindowEvent
import java.util.Collections
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf

/** The audience's window beside the app's, both real ones, which take a display: run by `audienceWindowTest` alone. */
class AudienceWindowTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val controller = AudienceController(scope, flowOf(true), MessageSink(scope))
    private val keysOfApp = Collections.synchronizedList(mutableListOf<Int>())
    private var isOver by mutableStateOf(false)
    private val app = thread {
        application(exitProcessOnExit = false) {
            var appWindow by remember { mutableStateOf<ComposeWindow?>(null) }
            if (isOver) {
                LaunchedEffect(Unit) { exitApplication() }
            } else {
                Window(
                    onCloseRequest = {},
                    title = APP,
                    onPreviewKeyEvent = { event -> true.also { keysOfApp += event.key.nativeKeyCode } },
                ) {
                    LaunchedEffect(window) { appWindow = window }
                }
                AudienceWindow(controller = controller, icon = null, appWindow = appWindow)
            }
        }
    }

    @AfterTest
    fun closeWindows() {
        isOver = true
        app.join(WAIT)
        scope.cancel()
    }

    @Test
    fun `keys pressed over the audience's window reach the app and closing it ends the presentation`() {
        waitUntil("the app has the focus") { focusedTitle() == APP }
        controller.present(AudienceTarget.NewWindow)
        waitUntil("the audience's window can take the focus") { focusedTitle() == audienceWindow()?.title }
        press(KeyEvent.VK_PAGE_DOWN)
        waitUntil("the app hears the key") { KeyEvent.VK_PAGE_DOWN in keysOfApp }
        onEventThread { audienceWindow()!!.let { it.dispatchEvent(WindowEvent(it, WindowEvent.WINDOW_CLOSING)) } }
        waitUntil("the presentation has ended") { controller.target.value == null && audienceWindow() == null }
    }

    @Test
    fun `alt and f4 over the audience's window end the presentation and leave the app open`() {
        // No key of a Mac's, whose Cmd+W is the window's own.
        if (isMacOs) return
        waitUntil("the app has the focus") { focusedTitle() == APP }
        controller.present(AudienceTarget.NewWindow)
        waitUntil("the audience's window has the focus") { audienceWindow()?.let { focusedTitle() == it.title } == true }
        press(KeyEvent.VK_F4, modifiers = KeyEvent.ALT_DOWN_MASK)
        waitUntil("the presentation has ended") { controller.target.value == null && audienceWindow() == null }
        assertTrue(onEventThread { Frame.getFrames().any { it.isShowing && it.title == APP } }, "The app's window closed too.")
    }

    @Test
    fun `picking the audience's window again from the app brings it forward`() {
        waitUntil("the app has the focus") { focusedTitle() == APP }
        controller.present(AudienceTarget.NewWindow)
        waitUntil("the audience's window has the focus") { audienceWindow()?.let { focusedTitle() == it.title } == true }
        clickAppWindow()
        waitUntil("the app has the focus again") { focusedTitle() == APP }
        controller.present(AudienceTarget.NewWindow)
        waitUntil("the audience's window has the focus again") { focusedTitle() == audienceWindow()?.title }
    }

    @Test
    fun `leaving the full screen says so in the app and the screen can be picked again`() {
        waitUntil("the app has the focus") { focusedTitle() == APP }
        // Another screen than the app's where there is one. Filled by its width: a laptop's own is not to its top, beside its camera.
        val screen = GraphicsEnvironment.getLocalGraphicsEnvironment().run { screenDevices.firstOrNull { it != defaultScreenDevice } ?: defaultScreenDevice }
        val target = screen.toAudienceTarget()
        repeat(2) {
            controller.present(target)
            waitUntil("the window fills the screen") { focusedTitle() == audienceWindow()?.title && audienceWindow()?.width == screen.defaultConfiguration.bounds.width }
            if (isWindows) waitUntil("the window covers the screen to the pixel") { WindowsHelper.isScreenFilled(audienceWindow()!!.windowHandle) }
            waitForMacAnimation()
            val pressedAt = System.currentTimeMillis()
            send(KeyEvent.VK_ESCAPE, KeyEvent.KEY_PRESSED, pressedAt)
            waitUntil("the app says it is a window") { controller.target.value == AudienceTarget.NewWindow }
            waitUntil("it is one") { audienceWindow()?.let { !it.isUndecorated && it.width < screen.defaultConfiguration.bounds.width && focusedTitle() == it.title } == true }
            // Held down, the key goes on being pressed.
            send(KeyEvent.VK_ESCAPE, KeyEvent.KEY_PRESSED, pressedAt + 500)
            send(KeyEvent.VK_ESCAPE, KeyEvent.KEY_RELEASED, pressedAt + 550)
            waitForMacAnimation()
        }
        // The app hears this one, so it has heard every key before it.
        press(KeyEvent.VK_PAGE_DOWN)
        waitUntil("the app hears the key") { KeyEvent.VK_PAGE_DOWN in keysOfApp }
        assertTrue(KeyEvent.VK_ESCAPE !in keysOfApp, "The key that left the full screen went to the app too.")
        assertEquals(1, onEventThread { Frame.getFrames().count { it.isShowing && it.title != APP } })
    }

    /** macOS ignores a window asked in or out of its full screen while it is still on its way there. */
    private fun waitForMacAnimation() {
        if (isMacOs) Thread.sleep(2_000)
    }

    /**
     * As a person brings the app's window back, by input of the system's own: Windows gives the foreground to a window a
     * program asks for only while that program is starting or has just been given input, which a posted event is not. Asked
     * for too, for an X server with no window manager to focus a window clicked. On top for as long as the click takes, which
     * would otherwise go to a program in front of it: Windows opens the windows of a build in the background behind that.
     */
    private fun clickAppWindow() {
        val app = onEventThread { Frame.getFrames().first { it.isShowing && it.title == APP } }
        onEventThread { app.isAlwaysOnTop = true }
        val point = onEventThread { Point(app.x + app.width / 2, app.y + app.insets.top + 8) }
        Robot().run {
            mouseMove(point.x, point.y)
            mousePress(InputEvent.BUTTON1_DOWN_MASK)
            mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
            waitForIdle()
        }
        onEventThread {
            app.isAlwaysOnTop = false
            app.toFront()
            app.requestFocus()
        }
    }

    private fun press(code: Int, modifiers: Int = 0) = listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED).forEach { send(code, it, modifiers = modifiers) }

    /** Sent as the system sends it: to whichever window has the focus. */
    private fun send(code: Int, id: Int, at: Long = System.currentTimeMillis(), modifiers: Int = 0) {
        val focused = checkNotNull(onEventThread { KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner })
        Toolkit.getDefaultToolkit().systemEventQueue.postEvent(KeyEvent(focused, id, at, modifiers, code, KeyEvent.CHAR_UNDEFINED))
    }

    private fun audienceWindow() = Frame.getFrames().firstOrNull { it.isShowing && it.title != APP } as ComposeWindow?

    private fun focusedTitle() = (KeyboardFocusManager.getCurrentKeyboardFocusManager().focusedWindow as? Frame)?.title

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + WAIT * 1_000_000
        while (!onEventThread(condition)) {
            check(System.nanoTime() < end) { "Never so that $what: focus on ${onEventThread(::focusedTitle)}, target ${controller.target.value}." }
            Thread.sleep(20)
        }
    }

    private fun <T> onEventThread(action: () -> T): T {
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }

    private companion object {
        const val APP = "App"
        const val WAIT = 60_000L
    }
}
