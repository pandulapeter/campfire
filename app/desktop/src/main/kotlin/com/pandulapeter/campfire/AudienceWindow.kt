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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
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
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.image.BufferedImage
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * The audience screen while there is one, in a window beside the app's: all of the screen picked, or a window to drag to
 * wherever it is wanted. Neither ever takes the keyboard, which is the performer's pedal, so that no click in the wrong
 * place and no window coming up can stop the pages from turning.
 */
@Composable
internal fun AudienceWindow(controller: AudienceController, icon: Painter?) {
    val target by controller.target.collectAsState()
    when (val shownOn = target) {
        is AudienceTarget.Screen -> key(shownOn.id) {
            val frame by controller.frame.collectAsState()
            FilledScreen(screenId = shownOn.id, icon = icon, onStop = controller::stop, onScreenGone = controller::onTargetGone) {
                AudienceScreen(modifier = Modifier.fillMaxSize().pointerHoverIcon(NO_POINTER), frame = frame)
            }
        }

        AudienceTarget.NewWindow -> DraggedWindow(controller, icon)
        null -> Unit
    }
}

/**
 * All of the screen [screenId] names, over its menu bar or task bar. Not the system's own full screen: on macOS that is a
 * space of its own, which can take the performer's screen with it, and AWT's exclusive one throws as it is left on a
 * screen unplugged.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun FilledScreen(screenId: String, icon: Painter?, onStop: () -> Unit, onScreenGone: () -> Unit, content: @Composable () -> Unit) {
    val bounds = remember { screenBounds(screenId) }
    if (bounds == null) {
        LaunchedEffect(Unit) { onScreenGone() }
        return
    }
    SwingWindow(
        onCloseRequest = onStop,
        state = remember { bounds.toWindowState() },
        title = WINDOW_TITLE,
        icon = icon,
        decoration = WindowDecoration.Undecorated(resizerThickness = 0.dp),
        resizable = false,
        focusable = false,
        alwaysOnTop = true,
        init = { window -> window.background = Color.BLACK },
    ) {
        LaunchedEffect(window) {
            window.raiseOverMacMenuBar()
            // The system rearranges windows as screens come, go, and change their size, and tells none of them.
            while (true) {
                delay(1.seconds)
                val current = screenBounds(screenId)
                if (current == null) onScreenGone() else if (window.bounds != current) window.bounds = current
            }
        }
        content()
    }
}

/** A window with a title bar, on whichever screen it is dragged to, which it then fills when asked to. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DraggedWindow(controller: AudienceController, icon: Painter?) {
    val frame by controller.frame.collectAsState()
    var filledScreenId by remember { mutableStateOf<String?>(null) }
    val state = remember { WindowState(position = WindowPosition(Alignment.BottomEnd), size = DpSize(960.dp, 540.dp)) }
    when (val screenId = filledScreenId) {
        null -> SwingWindow(
            onCloseRequest = controller::stop,
            state = state,
            title = WINDOW_TITLE,
            icon = icon,
            focusable = false,
            init = { window -> window.background = Color.BLACK },
        ) {
            AudienceWindowContent(
                frame = frame,
                isScreenFilled = state.placement == WindowPlacement.Fullscreen,
                hiddenPointer = NO_POINTER,
                onFillScreenChange = { isFilled ->
                    // On Wayland a window does not know its screen, but the compositor can fill the one it is on.
                    when {
                        !isWayland -> filledScreenId = window.graphicsConfiguration.device.iDstring
                        isFilled -> state.placement = WindowPlacement.Fullscreen
                        else -> state.placement = WindowPlacement.Floating
                    }
                },
                onStop = controller::stop,
            )
        }

        else -> FilledScreen(screenId = screenId, icon = icon, onStop = controller::stop, onScreenGone = controller::onTargetGone) {
            AudienceWindowContent(
                frame = frame,
                isScreenFilled = true,
                hiddenPointer = NO_POINTER,
                onFillScreenChange = { filledScreenId = null },
                onStop = controller::stop,
            )
        }
    }
}

private fun screenBounds(id: String) = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
    .firstOrNull { it.iDstring == id }
    ?.defaultConfiguration
    ?.bounds

private fun Rectangle.toWindowState() = WindowState(position = WindowPosition(x.dp, y.dp), size = DpSize(width.dp, height.dp))

/**
 * Puts the window above the menu bar, which macOS draws on every screen and over every window that is only always on top.
 * AWT raises only its menus that far, with a call it exports to nobody, so the macOS build starts with the `--add-opens`
 * that lets it through. Without it the page is still there, its first lines under the menu bar.
 */
private fun ComposeWindow.raiseOverMacMenuBar() {
    if (!isMacOs) return
    try {
        val nsWindow = Class.forName("sun.lwawt.macosx.CWrapper\$NSWindow")
        val popUpMenuLevel = nsWindow.getDeclaredField("NSPopUpMenuWindowLevel").apply { isAccessible = true }.getInt(null)
        nsWindow.getDeclaredMethod("setLevel", Long::class.java, Int::class.java).apply { isAccessible = true }.invoke(null, windowHandle, popUpMenuLevel)
    } catch (exception: Exception) {
        println("Audience screen: the menu bar stays over it: $exception")
    }
}

/** The pointer left on the audience's screen is not theirs to look at. */
private val NO_POINTER by lazy {
    PointerIcon(Toolkit.getDefaultToolkit().createCustomCursor(BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), Point(0, 0), "none"))
}

private const val WINDOW_TITLE = "Campfire"
