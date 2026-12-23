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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowDecoration
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.screens.audience.AudienceScreen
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

/**
 * The audience screen while there is one, in a window beside the app's ([appWindow]): on the screen picked, filling it, or a
 * window to drag to wherever it is wanted. Neither ever takes the keyboard, which is the performer's pedal, so that no click
 * in the wrong place and no window coming up can stop the pages from turning.
 *
 * **It never holds the user**: wherever it fills a screen, the system's own ways out of it (switching apps, the menu bar,
 * the window's buttons) keep working, and Escape ends it on the screen the app is on.
 */
@Composable
internal fun AudienceWindow(controller: AudienceController, icon: Painter?, appWindow: Window?) {
    val target by controller.target.collectAsState()
    when (val shownOn = target) {
        is AudienceTarget.Screen -> key(shownOn.id) {
            if (remember { canFillWithSystemFullScreen() }) {
                TitledWindow(controller = controller, icon = icon, appWindow = appWindow, filledScreenId = shownOn.id)
            } else {
                val frame by controller.frame.collectAsState()
                CoveredScreen(screenId = shownOn.id, icon = icon, appWindow = appWindow, onLeave = controller::stop, onScreenGone = controller::onTargetGone) {
                    AudienceScreen(modifier = Modifier.fillMaxSize().pointerHoverIcon(NO_POINTER), frame = frame)
                }
            }
        }

        AudienceTarget.NewWindow -> TitledWindow(controller = controller, icon = icon, appWindow = appWindow, filledScreenId = null)
        null -> Unit
    }
}

/**
 * Whether a screen is filled with the system's own full screen, which the user knows the ways out of: on macOS, but where
 * all screens share one space, since it would then take the performer's screen with it (only the main one has a menu bar
 * then), and on Wayland, whose compositor fills the screen a window is on without telling it which that is. Elsewhere AWT's
 * is exclusive, and throws as it is left on a screen unplugged.
 */
private fun canFillWithSystemFullScreen(): Boolean {
    val screens = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
    return isWayland || isMacOs && (screens.size == 1 || screens.all { Toolkit.getDefaultToolkit().getScreenInsets(it.defaultConfiguration).top > 0 })
}

/**
 * All of the screen [screenId] names, over its task bar, in a window with no frame. Kept on top only while the app is on
 * another screen: over the app itself it would leave nothing to switch to.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CoveredScreen(screenId: String, icon: Painter?, appWindow: Window?, onLeave: () -> Unit, onScreenGone: () -> Unit, content: @Composable () -> Unit) {
    val bounds = remember { screenBounds(screenId) }
    if (bounds == null) {
        LaunchedEffect(Unit) { onScreenGone() }
        return
    }
    var isAppHere by remember { mutableStateOf(appWindow?.screenId == screenId) }
    SwingWindow(
        onCloseRequest = onLeave,
        state = remember { bounds.toWindowState() },
        title = WINDOW_TITLE,
        icon = icon,
        decoration = WindowDecoration.Undecorated(resizerThickness = 0.dp),
        resizable = false,
        focusable = false,
        alwaysOnTop = !isAppHere,
        init = { window -> window.background = Color.BLACK },
    ) {
        LaunchedEffect(window) {
            // The system rearranges windows as screens come, go, and change their size, and tells none of them.
            while (true) {
                delay(1.seconds)
                val current = screenBounds(screenId)
                if (current == null) onScreenGone() else if (window.bounds != current) window.bounds = current
                isAppHere = appWindow?.screenId == screenId
            }
        }
        LeaveOnEscape(isAppHere = { appWindow?.screenId == screenId }, onLeave = onLeave)
        content()
    }
}

/** A window with a title bar: over [filledScreenId], filling it, or on whichever screen it is dragged to, which it fills when asked to. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TitledWindow(controller: AudienceController, icon: Painter?, appWindow: Window?, filledScreenId: String?) {
    val frame by controller.frame.collectAsState()
    var coveredScreenId by remember { mutableStateOf<String?>(null) }
    val state = remember {
        val size = DpSize(960.dp, 540.dp)
        val bounds = filledScreenId?.let(::screenBounds)
        WindowState(
            position = if (bounds == null) WindowPosition(Alignment.BottomEnd) else WindowPosition(bounds.centerX.dp - size.width / 2, bounds.centerY.dp - size.height / 2),
            size = size,
        )
    }
    when (val screenId = coveredScreenId) {
        null -> SwingWindow(
            onCloseRequest = controller::stop,
            state = state,
            title = WINDOW_TITLE,
            icon = icon,
            focusable = false,
            init = { window -> window.background = Color.BLACK },
        ) {
            val isFilled = rememberIsFullscreen(window = window, windowState = state)
            // Of the window rather than of its state, which macOS may leave as it was (see rememberIsFullscreen).
            fun fillScreen(isFilled: Boolean) {
                window.placement = if (isFilled) WindowPlacement.Fullscreen else WindowPlacement.Floating
            }
            LaunchedEffect(window) { if (filledScreenId != null) fillScreen(true) }
            if (isFilled) {
                LaunchedEffect(window) {
                    // Unplugged, its screen would hand the window to the performer's, filling that.
                    val shownOn = window.screenId
                    while (!isWayland && shownOn != null) {
                        delay(1.seconds)
                        if (screenBounds(shownOn) == null) controller.onTargetGone()
                    }
                }
                LeaveOnEscape(isAppHere = { appWindow?.screenId == window.screenId }, onLeave = { fillScreen(false) })
            }
            AudienceWindowContent(
                frame = frame,
                isScreenFilled = isFilled,
                hiddenPointer = NO_POINTER,
                onFillScreenChange = { if (canFillWithSystemFullScreen()) fillScreen(it) else coveredScreenId = window.screenId },
            )
        }

        else -> CoveredScreen(
            screenId = screenId,
            icon = icon,
            appWindow = appWindow,
            onLeave = { coveredScreenId = null },
            onScreenGone = controller::onTargetGone,
        ) {
            AudienceWindowContent(
                frame = frame,
                isScreenFilled = true,
                hiddenPointer = NO_POINTER,
                onFillScreenChange = { coveredScreenId = null },
            )
        }
    }
}

/**
 * Has Escape call [onLeave] while the app is on the filled screen too ([isAppHere]): the app under it still holds the
 * keyboard, and would go back unseen. On a screen of the audience's own Escape stays the performer's.
 */
@Composable
private fun LeaveOnEscape(isAppHere: () -> Boolean, onLeave: () -> Unit) {
    val latestIsAppHere by rememberUpdatedState(isAppHere)
    val latestOnLeave by rememberUpdatedState(onLeave)
    DisposableEffect(Unit) {
        val dispatcher = KeyEventDispatcher { event ->
            val isLeaving = event.keyCode == KeyEvent.VK_ESCAPE && event.id == KeyEvent.KEY_PRESSED && latestIsAppHere()
            if (isLeaving) latestOnLeave()
            isLeaving
        }
        val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
        focusManager.addKeyEventDispatcher(dispatcher)
        onDispose { focusManager.removeKeyEventDispatcher(dispatcher) }
    }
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

private const val WINDOW_TITLE = "Campfire"
