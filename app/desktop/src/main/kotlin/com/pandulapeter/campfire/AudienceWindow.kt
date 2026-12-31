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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowDecoration
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.audience_screen
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.screens.audience.AudienceWindowContent
import java.awt.Color
import java.awt.GraphicsEnvironment
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.KeyEvent
import java.awt.image.BufferedImage
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

/**
 * The audience screen while there is one, in a window beside the app's ([appWindow]): over the screen picked, filling it, or
 * to be dragged to wherever it is wanted, which it fills when asked to.
 *
 * **It is a window like any other**: it can be focused, so that the system lists it, switches to it, and lets go of it as it
 * does with every window, and it is never kept on top. What keeps the performer's pedal turning the pages is that the keys
 * pressed over it go to the app ([PassKeysToApp]), never that it refuses them.
 */
@Composable
internal fun AudienceWindow(controller: AudienceController, icon: Painter?, appWindow: ComposeWindow?) {
    val target by controller.target.collectAsState()
    val shownOn = target ?: return
    val place = remember { AudienceWindowPlace() }
    if (place.target != shownOn) place.pick(shownOn)
    key(place.pickCount) {
        AudienceWindow(
            controller = controller,
            icon = icon,
            appWindow = appWindow,
            escape = place.escape,
            target = shownOn,
            pickedScreenId = remember { (shownOn as? AudienceTarget.Screen)?.id },
            onMoved = { target ->
                place.target = target
                controller.onTargetMoved(target)
            },
        )
    }
}

/**
 * Where the audience's window is, as the app was last told: a [target] of the controller's that is another one is a pick of
 * the user's, which has a window of its own, rather than the window's own way in or out of a full screen.
 */
private class AudienceWindowPlace {
    var target: AudienceTarget? = null
    var pickCount = 0
        private set
    val escape = HeldEscape()

    fun pick(target: AudienceTarget) {
        this.target = target
        pickCount++
    }
}

/**
 * The Escape that left a full screen, for as long as it is down. What it repeats until then is that press going on, though
 * another window may be the one to hear it by now, and never the app's, which would leave the song. Its release may never
 * arrive (another program in front by then), so one pressed later than a key held down repeats is a press of its own.
 */
private class HeldEscape {
    private var heardAt: Long? = null

    fun press(event: KeyEvent) {
        heardAt = event.`when`
    }

    /** Whether [event], an Escape's, is that press going on or ending. */
    fun holds(event: KeyEvent): Boolean {
        val isHeld = heardAt?.let { event.`when` - it <= LONGEST_REPEAT_MILLIS } == true
        heardAt = event.`when`.takeIf { isHeld && event.id != KeyEvent.KEY_RELEASED }
        return isHeld
    }

    private companion object {
        /** The longest delay before the first repeat that a system's keyboard settings offer is just under this. */
        const val LONGEST_REPEAT_MILLIS = 2000L
    }
}

/** @param onMoved Says that the window fills a screen now, or none, so that the app never names a screen it has left. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AudienceWindow(
    controller: AudienceController,
    icon: Painter?,
    appWindow: ComposeWindow?,
    escape: HeldEscape,
    target: AudienceTarget,
    pickedScreenId: String?,
    onMoved: (AudienceTarget) -> Unit,
) {
    val title = stringResource(Res.string.audience_screen)
    val isSystemFullScreen = remember { canFillWithSystemFullScreen() }
    val state = remember {
        val size = DpSize(960.dp, 540.dp)
        val bounds = pickedScreenId?.let(::screenBounds)
        // Said here rather than asked of the window once it is composed, which its first update would take back.
        WindowState(
            placement = if (isSystemFullScreen && pickedScreenId != null) WindowPlacement.Fullscreen else WindowPlacement.Floating,
            position = if (bounds == null) WindowPosition(Alignment.BottomEnd) else WindowPosition(bounds.centerX.dp - size.width / 2, bounds.centerY.dp - size.height / 2),
            size = size,
        )
    }
    if (!isSystemFullScreen && target is AudienceTarget.Screen) {
        CoveredScreen(controller = controller, screenId = target.id, title = title, icon = icon, appWindow = appWindow, escape = escape, onLeave = { onMoved(AudienceTarget.NewWindow) })
        return
    }
    SwingWindow(
        onCloseRequest = controller::stop,
        state = state,
        title = title,
        icon = icon,
        init = { window -> window.background = Color.BLACK },
    ) {
        val isFilled = rememberIsFullscreen(window = window, windowState = state)
        fun onFilledScreen() {
            // On Wayland no window knows its screen, nor is one offered by name.
            if (!isWayland) window.graphicsConfiguration?.device?.let { onMoved(it.toAudienceTarget()) }
        }
        // Of the window rather than of its state, which macOS may leave as it was (see rememberIsFullscreen).
        fun fillScreen(isFilled: Boolean) = when {
            isMacOs && isSystemFullScreen -> window.fullscreen()?.fill(isFilled) ?: Unit
            isSystemFullScreen -> window.placement = if (isFilled) WindowPlacement.Fullscreen else WindowPlacement.Floating
            else -> onFilledScreen()
        }
        if (isSystemFullScreen) {
            val latestIsFilled by rememberUpdatedState(isFilled)
            LaunchedEffect(window) {
                // The system's own controls fill a screen and leave it too. The window starts out filling none, on its way to one.
                snapshotFlow { latestIsFilled }.drop(1).collect { if (it) onFilledScreen() else onMoved(AudienceTarget.NewWindow) }
            }
        }
        if (isFilled) {
            LaunchedEffect(window) {
                // Unplugged, its screen would hand the window to the performer's, filling that.
                val shownOn = window.screenId
                while (!isWayland && shownOn != null) {
                    delay(1.seconds)
                    if (screenBounds(shownOn) == null) controller.onTargetGone()
                }
            }
        }
        SwitchFullScreenWindowsEffect(window = window, appWindow = appWindow)
        PassKeysToApp(window = window, appWindow = appWindow, escape = escape, onEscape = if (isFilled) ({ fillScreen(false) }) else null, onClose = controller::stop)
        AudienceContent(window = window, controller = controller, isFilled = isFilled, onFillScreenChange = ::fillScreen)
    }
}

/**
 * Whether a screen is filled with the system's own full screen: on macOS, but where all screens share one space, since it
 * would then take the performer's screen with it (only the main one has a menu bar then), and on Wayland, whose compositor
 * fills the screen a window is on without telling it which that is. On Windows and X11 AWT's is exclusive, and throws as it
 * is left on a screen unplugged: there a window with no frame as large as the screen is what the system takes for a full
 * screen, as a browser's is ([CoveredScreen]).
 */
internal fun canFillWithSystemFullScreen(): Boolean {
    val screens = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
    return isWayland || isMacOs && (screens.size == 1 || screens.all { Toolkit.getDefaultToolkit().getScreenInsets(it.defaultConfiguration).top > 0 })
}

/** All of the screen [screenId] names, in a window with no frame, until [onLeave]. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CoveredScreen(controller: AudienceController, screenId: String, title: String, icon: Painter?, appWindow: ComposeWindow?, escape: HeldEscape, onLeave: () -> Unit) {
    val bounds = remember { screenBounds(screenId) }
    if (bounds == null) {
        LaunchedEffect(Unit) { controller.onTargetGone() }
        return
    }
    SwingWindow(
        onCloseRequest = controller::stop,
        state = remember { bounds.toWindowState() },
        title = title,
        icon = icon,
        decoration = WindowDecoration.Undecorated(resizerThickness = 0.dp),
        resizable = false,
        init = { window -> window.background = Color.BLACK },
    ) {
        LaunchedEffect(window) {
            window.coverScreenToThePixel()
            // The system rearranges windows as screens come, go, and change their size, and tells none of them.
            while (true) {
                delay(1.seconds)
                val current = screenBounds(screenId)
                if (current == null) {
                    // By now on another screen, the performer's, which it is not to cover.
                    controller.onTargetGone()
                } else {
                    if (window.bounds != current) window.bounds = current
                    window.coverScreenToThePixel()
                }
            }
        }
        PassKeysToApp(window = window, appWindow = appWindow, escape = escape, onEscape = onLeave, onClose = controller::stop)
        AudienceContent(window = window, controller = controller, isFilled = true, onFillScreenChange = { onLeave() })
    }
}

@Composable
private fun AudienceContent(window: ComposeWindow, controller: AudienceController, isFilled: Boolean, onFillScreenChange: (Boolean) -> Unit) {
    val frame by controller.frame.collectAsState()
    // Seen beside the page as the window is resized.
    val background = if (frame?.isLight == true) Color.WHITE else Color.BLACK
    LaunchedEffect(window, background) { window.background = background }
    LaunchedEffect(window, controller) { controller.repeatedPicks.collect { window.raise() } }
    AudienceWindowContent(frame = frame, isScreenFilled = isFilled, hiddenPointer = NO_POINTER, onFillScreenChange = onFillScreenChange)
}

/**
 * Hands every key pressed over the audience's [window] to whatever of the app's holds the focus in [appWindow], so that a
 * pedal turns the pages wherever the last click went. The window keeps only what every window answers itself: Escape, where it
 * fills a screen ([onEscape]), and on macOS Cmd+W ([onClose]) and Cmd+`, which switches windows
 * ([SwitchFullScreenWindowsEffect]).
 */
@Composable
private fun PassKeysToApp(window: ComposeWindow, appWindow: ComposeWindow?, escape: HeldEscape, onEscape: (() -> Unit)?, onClose: () -> Unit) {
    val latestOnEscape by rememberUpdatedState(onEscape)
    val latestOnClose by rememberUpdatedState(onClose)
    DisposableEffect(window, appWindow) {
        val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
        val dispatcher = KeyEventDispatcher { event ->
            val leave = latestOnEscape
            val isPressed = event.id == KeyEvent.KEY_PRESSED
            when {
                event.keyCode == KeyEvent.VK_ESCAPE && escape.holds(event) -> Unit
                focusManager.focusedWindow != window -> return@KeyEventDispatcher false
                event.keyCode == KeyEvent.VK_ESCAPE && leave != null -> if (isPressed) {
                    escape.press(event)
                    leave()
                }
                isMacOs && event.isMetaDown && event.keyCode == KeyEvent.VK_W -> if (isPressed) latestOnClose()
                // Handed to the app's window, Alt+F4 would close nothing: the system closes only the window it was pressed over.
                !isMacOs && event.isAltDown && event.keyCode == KeyEvent.VK_F4 -> if (isPressed) latestOnClose()
                isMacOs && event.isMetaDown && event.keyCode == KeyEvent.VK_BACK_QUOTE -> return@KeyEventDispatcher false
                else -> (appWindow?.mostRecentFocusOwner ?: appWindow)?.let { target ->
                    event.source = target
                    focusManager.redispatchEvent(target, event)
                }
            }
            true
        }
        focusManager.addKeyEventDispatcher(dispatcher)
        onDispose { focusManager.removeKeyEventDispatcher(dispatcher) }
    }
}

/**
 * AWT's bounds are in whole units of the display's scaling, which at some of them end a line of pixels short of the screen on
 * Windows, or past it.
 */
private fun ComposeWindow.coverScreenToThePixel() {
    if (!WindowsHelper.isLoaded) return
    WindowsHelper.fillScreen(windowHandle, isFilled = true)
    WindowsHelper.coverScreen(windowHandle)
}

private val Window.screenId get() = graphicsConfiguration?.device?.iDstring

private fun screenBounds(id: String) = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
    .firstOrNull { it.iDstring == id }
    ?.defaultConfiguration
    ?.bounds

private fun Rectangle.toWindowState() = WindowState(position = WindowPosition(x.dp, y.dp), size = DpSize(width.dp, height.dp))

/** The pointer left on the audience's screen is not theirs to look at. */
private val NO_POINTER by lazy {
    PointerIcon(Toolkit.getDefaultToolkit().createCustomCursor(BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), Point(0, 0), "none"))
}
