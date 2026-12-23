/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import com.pandulapeter.campfire.presentation.ui.screens.audience.AudienceScreen

/**
 * The audience screen on a display connected to the device, by cable or by the system's own casting, in the platform's
 * [Presentation]: which displays those are is the system's to say, and it says so whenever one comes or goes. Until one is
 * picked the display goes on mirroring the device, as it does without the app.
 */
@Composable
internal fun AudiencePresentationEffect(controller: AudienceController) {
    val context = LocalContext.current
    val appView = LocalView.current
    DisposableEffect(controller, context, appView) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val report = { controller.onTargetsChanged(displayManager.audienceDisplays(appView).map { it.toTarget() }) }
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = report()
            override fun onDisplayRemoved(displayId: Int) = report()
            override fun onDisplayChanged(displayId: Int) = report()
        }
        displayManager.registerDisplayListener(listener, null)
        report()
        onDispose { displayManager.unregisterDisplayListener(listener) }
    }
    val target by controller.target.collectAsState()
    val screenId = (target as? AudienceTarget.Screen)?.id
    // Counted up to show it again: Android up to 11 closes the window of a display whose resolution changes.
    var showCount by remember(controller, context, screenId) { mutableIntStateOf(0) }
    DisposableEffect(controller, context, screenId, showCount) {
        val display = context.getSystemService(DisplayManager::class.java).audienceDisplays(appView).firstOrNull { it.displayId.toString() == screenId }
        val presentation = display?.let { AudiencePresentation(context = context, display = it, controller = controller, appView = appView) }
        val shownAt = SystemClock.uptimeMillis()
        var isOver = false
        presentation?.setOnDismissListener {
            if (isOver) return@setOnDismissListener
            val isThere = context.getSystemService(DisplayManager::class.java).audienceDisplays(appView).any { it.displayId.toString() == screenId }
            println("Audience screen: the system closed the window, its display ${if (isThere) "still there" else "gone"}")
            // One closed as soon as it is shown would only be closed again.
            if (isThere && SystemClock.uptimeMillis() - shownAt > SHORTEST_SHOWN_MILLIS) showCount++ else controller.onTargetGone()
        }
        try {
            if (presentation != null) presentation.show() else if (screenId != null) controller.onTargetGone()
        } catch (exception: RuntimeException) {
            // The display may be gone already, the activity on its way out, or the system may refuse the window: none of it
            // is worth the performer's song.
            println("Audience screen: the display could not be used: $exception")
            controller.onTargetGone()
        }
        // The system has dismissed it already where its display is gone.
        onDispose {
            isOver = true
            presentation?.dismiss()
        }
    }
}

private const val SHORTEST_SHOWN_MILLIS = 1000L

/** Without the one the app itself is on, which since Android 16 may be the connected one rather than the device's own. */
private fun DisplayManager.audienceDisplays(appView: View) =
    getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).filter { it.displayId != (appView.display?.displayId ?: Display.DEFAULT_DISPLAY) }

private fun Display.toTarget() = AudienceTarget.Screen(id = displayId.toString(), name = name.orEmpty(), size = mode.physicalWidth to mode.physicalHeight)

/**
 * A window on [display] with the audience's page in it, living by the activity's window ([appView]), and keeping its display
 * lit for as long as it is up.
 *
 * It can take the focus, since only a window that can is let hide the bars a display with a desktop of its own has (Android
 * 16). The keys that brings it, a pedal's, are handed to the performer's window until a touch there takes the focus back.
 */
private class AudiencePresentation(
    context: Context,
    display: Display,
    private val controller: AudienceController,
    private val appView: View,
) : Presentation(context, display, android.R.style.Theme_Black_NoTitleBar_Fullscreen) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Back is the performer's too, never a way to close this.
        setCancelable(false)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowCompat.getInsetsController(window, window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        window?.decorView?.let { decorView ->
            decorView.setViewTreeLifecycleOwner(appView.findViewTreeLifecycleOwner())
            decorView.setViewTreeViewModelStoreOwner(appView.findViewTreeViewModelStoreOwner())
            decorView.setViewTreeSavedStateRegistryOwner(appView.findViewTreeSavedStateRegistryOwner())
        }
        setContentView(
            ComposeView(context).apply {
                setContent {
                    val frame by controller.frame.collectAsState()
                    // A bar the system will not hide takes its room from the page rather than lying over its words.
                    AudienceScreen(modifier = Modifier.background(Color.Black).systemBarsPadding(), frame = frame)
                }
            },
        )
    }

    override fun dispatchKeyEvent(event: KeyEvent) = appView.rootView.dispatchKeyEvent(event)

    // Back reaches the window with the focus as a call of its own rather than as a key since Android 13.
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        appView.findViewTreeOnBackPressedDispatcherOwner()?.onBackPressedDispatcher?.onBackPressed()
    }
}
