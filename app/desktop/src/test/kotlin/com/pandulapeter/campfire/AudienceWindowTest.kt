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

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import java.awt.EventQueue
import java.awt.Frame
import java.awt.GraphicsDevice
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
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.jupiter.api.Assumptions.assumeTrue

/** The audience's window beside the app's, both real ones, which take a display: run by `audienceWindowTest` alone. */
class AudienceWindowTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val controller = AudienceController(scope, flowOf(true), MessageSink(scope))
    private val keysOfApp = Collections.synchronizedList(mutableListOf<Int>())
    private val pressesOfApp = Collections.synchronizedList(mutableListOf<Int>())
    private val keysOfSheet = Collections.synchronizedList(mutableListOf<Int>())
    private var isSheetOpen by mutableStateOf(false)
    private var isAtRoot by mutableStateOf(false)
    private var isExitAsked by mutableStateOf(false)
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
                    onPreviewKeyEvent = { event ->
                        keysOfApp += event.key.nativeKeyCode
                        if (event.type == KeyEventType.KeyDown) pressesOfApp += event.key.nativeKeyCode
                        !isSheetOpen && !isAtRoot
                    },
                    // As the app's window does with nothing left to go back from: the question's own Escape closes it.
                    onKeyEvent = { event ->
                        (isAtRoot && !isExitAsked && event.type == KeyEventType.KeyDown && event.key == Key.Escape).also { if (it) isExitAsked = true }
                    },
                ) {
                    LaunchedEffect(window) { appWindow = window }
                    if (isSheetOpen) Sheet()
                    if (isExitAsked) Dialog(onDismissRequest = { isExitAsked = false }) { Box(modifier = Modifier.size(200.dp).focusable()) }
                }
                AudienceWindow(controller = controller, icon = null, appWindow = appWindow)
            }
        }
    }

    /** As the app's sheets are, a layer over the window's content which takes the focus. */
    @Composable
    private fun Sheet() = Dialog(onDismissRequest = {}) {
        val focusRequester = remember { FocusRequester() }
        Box(
            modifier = Modifier
                .size(200.dp)
                .onKeyEvent { event -> true.also { keysOfSheet += event.key.nativeKeyCode } }
                .focusRequester(focusRequester)
                .focusable(),
        )
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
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
    fun `a sheet open in the app hears the keys again once the app is brought back`() {
        waitUntil("the app has the focus") { focusedTitle() == APP }
        isSheetOpen = true
        pressUntilHeardBySheet(KeyEvent.VK_HOME)
        controller.present(AudienceTarget.NewWindow)
        waitUntil("the audience's window has the focus") { audienceWindow()?.let { focusedTitle() == it.title } == true }
        onEventThread { appWindow().raise() }
        waitUntil("the app has the focus again") { focusedTitle() == APP }
        pressUntilHeardBySheet(KeyEvent.VK_ESCAPE)
    }

    private fun pressUntilHeardBySheet(code: Int) = waitUntil("the sheet hears ${KeyEvent.getKeyText(code)}") {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner?.let { owner ->
            Toolkit.getDefaultToolkit().systemEventQueue.postEvent(KeyEvent(owner, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, code, KeyEvent.CHAR_UNDEFINED))
        }
        code in keysOfSheet
    }

    @Test
    fun `leaving the full screen says so in the app and the screen can be picked again`() {
        waitUntil("the app has the focus") { focusedTitle() == APP }
        // The app's own, which it hides: elsewhere the key is the app's.
        val screen = onEventThread { appWindow().graphicsConfiguration.device }
        val target = screen.toAudienceTarget()
        repeat(2) {
            controller.present(target)
            waitUntil("the window fills the screen") { focusedTitle() == audienceWindow()?.title && audienceWindow()?.isFilling(screen) == true }
            if (isWindows) waitUntil("the window covers the screen to the pixel") { WindowsHelper.isScreenFilled(audienceWindow()!!.windowHandle) }
            waitForWindowToSettle()
            val pressedAt = System.currentTimeMillis()
            send(KeyEvent.VK_ESCAPE, KeyEvent.KEY_PRESSED, pressedAt)
            waitUntil("the app says it is a window") { controller.target.value == AudienceTarget.NewWindow }
            waitUntil("it is one") { audienceWindow()?.let { !it.isUndecorated && it.width < screen.defaultConfiguration.bounds.width && focusedTitle() == it.title } == true }
            // Held down, the key goes on being pressed.
            send(KeyEvent.VK_ESCAPE, KeyEvent.KEY_PRESSED, pressedAt + 500)
            send(KeyEvent.VK_ESCAPE, KeyEvent.KEY_RELEASED, pressedAt + 550)
            waitForWindowToSettle()
        }
        // The app hears this one, so it has heard every key before it.
        press(KeyEvent.VK_PAGE_DOWN)
        waitUntil("the app hears the key") { KeyEvent.VK_PAGE_DOWN in keysOfApp }
        assertTrue(KeyEvent.VK_ESCAPE !in keysOfApp, "The key that left the full screen went to the app too.")
        assertEquals(1, onEventThread { Frame.getFrames().count { it.isShowing && it.title != APP } })
    }

    @Test
    fun `escape over another screen the audience is shown is the app's until the app is out of sight`() {
        val screen = otherScreen()
        val target = screen.toAudienceTarget()
        waitUntil("the app has the focus") { focusedTitle() == APP }
        controller.present(target)
        waitUntil("the window fills the screen") { audienceWindow()?.isFilling(screen) == true }
        waitForWindowToSettle()
        focusAudience()
        hold(KeyEvent.VK_ESCAPE)
        waitUntil("the app has heard the key and its release") { keysOfApp.size > pressesOfApp.size && KeyEvent.VK_ESCAPE in pressesOfApp }
        Thread.sleep(1_000)
        assertEquals<Any?>(target to true, onEventThread { controller.target.value to audienceWindow()!!.isFilling(screen) })
        // Dragged onto the audience's screen, the app is behind its window.
        onEventThread { screen.defaultConfiguration.bounds.let { appWindow().setLocation(it.x + 40, it.y + 40) } }
        waitUntil("the app is on that screen") { appWindow().graphicsConfiguration.device == screen }
        focusAudience()
        keysOfApp.clear()
        hold(KeyEvent.VK_ESCAPE)
        waitUntil("the audience's window has left the full screen") { controller.target.value == AudienceTarget.NewWindow && audienceWindow()?.isFilling(screen) == false }
        assertTrue(KeyEvent.VK_ESCAPE !in keysOfApp, "The key that left the full screen went to the app too.")
    }

    @Test
    fun `escape leaves the full screen on another screen while the app is minimized`() {
        val screen = otherScreen()
        waitUntil("the app has the focus") { focusedTitle() == APP }
        controller.present(screen.toAudienceTarget())
        waitUntil("the window fills the screen") { audienceWindow()?.isFilling(screen) == true }
        waitForWindowToSettle()
        onEventThread { appWindow().extendedState = Frame.ICONIFIED }
        waitUntil("the app is minimized") { appWindow().extendedState and Frame.ICONIFIED != 0 }
        focusAudience()
        press(KeyEvent.VK_ESCAPE)
        waitUntil("the audience's window has left the full screen") { controller.target.value == AudienceTarget.NewWindow && audienceWindow()?.isFilling(screen) == false }
    }

    @Test
    fun `the focus stays with the app as the audience's window opens over another screen until it is picked again`() {
        assumeTrue(!isMacOs && !isWindows, "Only X11 is asked to")
        val screen = otherScreen()
        waitUntil("the app has the focus") { focusedTitle() == APP }
        controller.present(screen.toAudienceTarget())
        waitUntil("the window fills the screen") { audienceWindow()?.isFilling(screen) == true }
        waitForWindowToSettle()
        Thread.sleep(1_000)
        assertEquals(APP, onEventThread(::focusedTitle))
        controller.present(screen.toAudienceTarget())
        waitUntil("the audience's window has the focus") { focusedTitle() == audienceWindow()?.title }
    }

    @Test
    fun `a key does over the audience's window what it does over the app's wherever the two are`() {
        waitUntil("the app has the focus") { focusedTitle() == APP }
        val screens = listOf(onEventThread { appWindow().graphicsConfiguration.device }, otherScreen())
        val random = Random(SEED)
        val steps = mutableListOf<String>()
        repeat(STEPS) {
            when (random.nextInt(6)) {
                0 -> if (audienceWindow() != null) focusAudience().also { steps += "audience focused" }
                1 -> {
                    clickAppWindow()
                    waitUntil("the app has the focus") { focusedTitle() == APP }
                    steps += "app focused"
                }
                2 -> {
                    val screen = screens.random(random)
                    controller.present(screen.toAudienceTarget())
                    waitUntil("the window fills the screen after $steps") { audienceWindow()?.isFilling(screen) == true }
                    waitForWindowToSettle()
                    steps += "screen ${screens.indexOf(screen)} filled"
                }
                3 -> {
                    val screen = screens.random(random)
                    onEventThread { screen.defaultConfiguration.bounds.let { appWindow().setLocation(it.x + 40, it.y + 40) } }
                    waitUntil("the app is on that screen") { appWindow().graphicsConfiguration.device == screen }
                    steps += "app moved to ${screens.indexOf(screen)}"
                }
                4 -> {
                    isAtRoot = !isAtRoot
                    isExitAsked = false
                    steps += if (isAtRoot) "app at its root" else "app past its root"
                }
            }
            Thread.sleep(400)
            val target = controller.target.value
            val isLeaving = onEventThread {
                focusedTitle() != APP && target is AudienceTarget.Screen && audienceWindow()?.graphicsConfiguration?.device == appWindow().graphicsConfiguration.device
            }
            listOf(KeyEvent.VK_PAGE_DOWN, KeyEvent.VK_ESCAPE).forEach { code ->
                val wasExitAsked = isExitAsked
                pressesOfApp.clear()
                pressAsTheSystem(code)
                Thread.sleep(200)
                val isAudiences = isLeaving && code == KeyEvent.VK_ESCAPE
                steps += KeyEvent.getKeyText(code)
                assertEquals(if (isAudiences) emptyList() else listOf(code), pressesOfApp.toList(), "After $steps")
                val expected = if (isAudiences) AudienceTarget.NewWindow else target
                // Told by macOS only once the window is on its way out of its full screen.
                waitUntil("the target is $expected after $steps") { controller.target.value == expected }
                assertEquals(wasExitAsked != (isAtRoot && !isAudiences && code == KeyEvent.VK_ESCAPE), isExitAsked, "After $steps")
            }
            if (isLeaving) waitForWindowToSettle()
        }
    }

    /** By the system's own input where a test may send it: macOS asks the user first. */
    private fun pressAsTheSystem(code: Int) = if (isMacOs) press(code) else Robot().run {
        keyPress(code)
        keyRelease(code)
        waitForIdle()
    }

    @Test
    fun `escape over another screen the audience is shown on opens and closes the app's own question whether to close it`() {
        val screen = otherScreen()
        val target = screen.toAudienceTarget()
        waitUntil("the app has the focus") { focusedTitle() == APP }
        // The full screen of the test before may still be closing, which takes this one's with it.
        waitForWindowToSettle()
        isAtRoot = true
        controller.present(target)
        waitUntil("the window fills the screen") { audienceWindow()?.isFilling(screen) == true }
        waitForWindowToSettle()
        focusAudience()
        listOf(true, false, true).forEach { isAsked ->
            press(KeyEvent.VK_ESCAPE)
            waitUntil("the question is ${if (isAsked) "asked" else "gone"}") { isExitAsked == isAsked }
            Thread.sleep(500)
            assertEquals<Any?>(target to true, onEventThread { controller.target.value to audienceWindow()!!.isFilling(screen) })
        }
    }

    /** One to show the audience beside the app's. */
    private fun otherScreen(): GraphicsDevice {
        val screens = GraphicsEnvironment.getLocalGraphicsEnvironment()
        val screen = screens.screenDevices.firstOrNull { it != screens.defaultScreenDevice }
        assumeTrue(screen != null, "Takes two screens")
        return screen!!
    }

    /** Not by its height: a laptop's own screen is not filled to its top, beside its camera. */
    private fun ComposeWindow.isFilling(screen: GraphicsDevice) = screen.defaultConfiguration.bounds.let { x == it.x && width == it.width }

    private fun focusAudience() {
        // X11 ignores a request older than the last change of the focus, and AWT takes its time from the last key or button
        // pressed, which whoever asks has just done and a posted event is not.
        if (!isMacOs && !isWindows) clickInto(audienceWindow()!!)
        onEventThread { audienceWindow()!!.raise() }
        waitUntil("the audience's window has the focus") { focusedTitle() == audienceWindow()?.title }
    }

    private fun clickInto(window: Frame) {
        val bounds = onEventThread { window.bounds }
        Robot().run {
            mouseMove(bounds.centerX.toInt(), bounds.centerY.toInt())
            mousePress(InputEvent.BUTTON1_DOWN_MASK)
            mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
            waitForIdle()
        }
    }

    /** A press held for long enough to repeat. */
    private fun hold(code: Int) {
        val pressedAt = System.currentTimeMillis()
        listOf(0, 500, 530, 560).forEach { send(code, KeyEvent.KEY_PRESSED, pressedAt + it) }
        send(code, KeyEvent.KEY_RELEASED, pressedAt + 590)
    }

    /**
     * macOS ignores a window asked in or out of its full screen while it is still on its way there. X11 now and then puts one
     * just opened on the app's screen, where it stays until it is next looked at whether it covers its own, once a second.
     */
    private fun waitForWindowToSettle() = Thread.sleep(if (isMacOs) 2_000 else 1_500)

    /**
     * As a person brings the app's window back, by input of the system's own: Windows gives the foreground to a window a
     * program asks for only while that program is starting or has just been given input, which a posted event is not. Asked
     * for too, for an X server with no window manager to focus a window clicked. On top for as long as the click takes, which
     * would otherwise go to a program in front of it: Windows opens the windows of a build in the background behind that. Without
     * the click on macOS, which asks the user before a program may send one.
     */
    private fun clickAppWindow() {
        if (isMacOs) return onEventThread { appWindow().raise() }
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
            app.requestFocusWithin()
        }
    }

    private fun press(code: Int, modifiers: Int = 0) = listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED).forEach { send(code, it, modifiers = modifiers) }

    /** Sent as the system sends it: to whichever window has the focus. */
    private fun send(code: Int, id: Int, at: Long = System.currentTimeMillis(), modifiers: Int = 0) {
        // None has it for a moment while it moves between two windows.
        waitUntil("anything has the focus") { KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner != null }
        val focused = checkNotNull(onEventThread { KeyboardFocusManager.getCurrentKeyboardFocusManager().focusOwner })
        Toolkit.getDefaultToolkit().systemEventQueue.postEvent(KeyEvent(focused, id, at, modifiers, code, KeyEvent.CHAR_UNDEFINED))
    }

    private fun appWindow() = Frame.getFrames().first { it.title == APP && it.isDisplayable } as ComposeWindow

    private fun audienceWindow() = Frame.getFrames().firstOrNull { it.isShowing && it.title != APP } as ComposeWindow?

    /** The window of the test before keeps the focus for a moment after it was closed, and its title is this one's too. */
    private fun focusedTitle() = (KeyboardFocusManager.getCurrentKeyboardFocusManager().focusedWindow as? Frame)?.takeIf { it.isDisplayable }?.title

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
        const val SEED = 6
        const val STEPS = 40
    }
}
