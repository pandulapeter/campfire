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
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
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
 * pressed over it go to the app ([PassKeysToAppEffect]), never that it refuses them.
 */
@Composable
internal fun AudienceWindow(controller: AudienceController, icon: Painter?, appWindow: ComposeWindow?) {
    val target by controller.target.collectAsState()
    val place = remember { AudienceWindowPlace() }
    PassKeysToAppEffect(keys = place.keys, appWindow = appWindow, audience = { place.keyWindow })
    val shownOn = target
    if (shownOn == null) {
        place.target = null
        return
    }
    if (place.target != shownOn) place.pick(shownOn)
    key(place.pickCount) {
        AudienceWindow(
            controller = controller,
            icon = icon,
            appWindow = appWindow,
            place = place,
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
    private var hasOpened = false
    val keys = AudienceKeys()
    var keyWindow: AudienceKeyWindow? = null

    fun pick(target: AudienceTarget) {
        this.target = target
        pickCount++
        hasOpened = false
    }

    /**
     * Readies [window], about to open over [screenId], or anywhere for null. One the user has picked another screen than the
     * app's for leaves the focus where it is: they go on in the app. One that takes the place of another on the way in or out
     * of a full screen was asked for over the audience's window itself, and has the focus as that had. Not asked of macOS, which
     * gives it to either window whatever it is asked, nor of Windows, where it is not proven.
     */
    fun open(window: ComposeWindow, screenId: String?, appWindow: ComposeWindow?) {
        window.background = Color.BLACK
        window.isAutoRequestFocus = isMacOs || isWindows || hasOpened || screenId == null || appWindow == null || screenId == appWindow.screenId
        hasOpened = true
    }
}

/** @param onMoved Says that the window fills a screen now, or none, so that the app never names a screen it has left. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AudienceWindow(
    controller: AudienceController,
    icon: Painter?,
    appWindow: ComposeWindow?,
    place: AudienceWindowPlace,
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
        CoveredScreen(controller = controller, screenId = target.id, title = title, icon = icon, appWindow = appWindow, place = place, onLeave = { onMoved(AudienceTarget.NewWindow) })
        return
    }
    SwingWindow(
        onCloseRequest = controller::stop,
        state = state,
        title = title,
        icon = icon,
        init = { window -> place.open(window, screenId = pickedScreenId, appWindow = appWindow) },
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
        KeyWindowEffect(window = window, appWindow = appWindow, place = place, isFilled = isFilled, onLeave = { fillScreen(false) }, onClose = controller::stop)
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
private fun CoveredScreen(controller: AudienceController, screenId: String, title: String, icon: Painter?, appWindow: ComposeWindow?, place: AudienceWindowPlace, onLeave: () -> Unit) {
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
        init = { window -> place.open(window, screenId = screenId, appWindow = appWindow) },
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
        KeyWindowEffect(window = window, appWindow = appWindow, place = place, isFilled = true, onLeave = onLeave, onClose = controller::stop)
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

/** Has the keys pressed over [window] go where they belong ([PassKeysToAppEffect]) for as long as it is shown. */
@Composable
private fun KeyWindowEffect(window: ComposeWindow, appWindow: ComposeWindow?, place: AudienceWindowPlace, isFilled: Boolean, onLeave: () -> Unit, onClose: () -> Unit) {
    val latestIsFilled by rememberUpdatedState(isFilled)
    val latestOnLeave by rememberUpdatedState(onLeave)
    val latestOnClose by rememberUpdatedState(onClose)
    DisposableEffect(window) {
        val keyWindow = AudienceKeyWindow(window = window, isFilled = { latestIsFilled }, leaveFullScreen = { latestOnLeave() }, close = { latestOnClose() })
        place.keyWindow = keyWindow
        onDispose { if (place.keyWindow === keyWindow) place.keyWindow = null }
    }
    ReleaseKeysWithFocusEffect(keys = place.keys, window = window, appWindow = appWindow)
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

internal val Window.screenId get() = graphicsConfiguration?.device?.iDstring

private fun screenBounds(id: String) = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
    .firstOrNull { it.iDstring == id }
    ?.defaultConfiguration
    ?.bounds

private fun Rectangle.toWindowState() = WindowState(position = WindowPosition(x.dp, y.dp), size = DpSize(width.dp, height.dp))

/** The pointer left on the audience's screen is not theirs to look at. */
private val NO_POINTER by lazy {
    PointerIcon(Toolkit.getDefaultToolkit().createCustomCursor(BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), Point(0, 0), "none"))
}
