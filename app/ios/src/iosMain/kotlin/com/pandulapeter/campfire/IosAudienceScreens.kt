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
import androidx.compose.ui.window.ComposeUIViewController
import com.pandulapeter.campfire.presentation.ui.AudienceScreens
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationState
import platform.UIKit.UIColor
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import kotlin.time.Duration.Companion.milliseconds

/**
 * The screen connected to the device, one per process like the scene iOS has for it. Swift's side registers the app for it,
 * from iOS 27 on, and tells of it here; on an older iOS nothing does, and no audience screen is offered.
 *
 * The scene itself would end the screen's mirroring of the device, so it is asked for only once the screen is picked. The window
 * in it is shown without being made key: the key window hears the pedal.
 */
internal object IosAudienceScreens : AudienceScreens {

    /** iOS says neither what the screen is called nor how large it is. */
    private val connected = listOf(AudienceTarget.Screen(id = "external", name = "", size = null))
    private const val STEPS_BEFORE_GONE = 15
    private val step = 100.milliseconds

    private val _screens = MutableStateFlow<List<AudienceTarget.Screen>?>(null)
    override val screens = _screens.asStateFlow()

    private val scope = MainScope()
    private var goneCheck: Job? = null
    private var askForScene: ((Boolean) -> Unit)? = null
    private var scene: UIWindowScene? = null
    private var window: UIWindow? = null
    private var content: (@Composable () -> Unit)? = null

    fun onRegistered(askForScene: (Boolean) -> Unit) {
        this.askForScene = askForScene
        _screens.value = emptyList()
        askForScene(content != null)
    }

    /**
     * A screen is only gone once the app has been in front without it for a moment. iOS also takes it away for as long as
     * the app is left, giving it back after the app has returned, and flickers as one is connected. The moment is counted in
     * steps, since a single delay would run out while the app is suspended.
     */
    fun onAvailable(isAvailable: Boolean) {
        goneCheck?.cancel()
        if (isAvailable) {
            _screens.value = connected
        } else if (_screens.value == connected) {
            goneCheck = scope.launch {
                var stepsWithout = 0
                while (stepsWithout < STEPS_BEFORE_GONE) {
                    delay(step)
                    val isInFront = UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateActive
                    stepsWithout = if (isInFront) stepsWithout + 1 else 0
                }
                _screens.value = emptyList()
            }
        }
    }

    fun onSceneConnected(scene: UIWindowScene) {
        this.scene = scene
        openWindow()
    }

    fun onSceneDisconnected(scene: UIWindowScene) {
        if (this.scene != scene) return
        closeWindow()
        this.scene = null
    }

    override fun show(content: @Composable () -> Unit) {
        this.content = content
        askForScene?.invoke(true)
        openWindow()
    }

    override fun hide() {
        content = null
        closeWindow()
        askForScene?.invoke(false)
    }

    private fun openWindow() {
        val scene = scene ?: return
        val content = content ?: return
        closeWindow()
        window = UIWindow(windowScene = scene).apply {
            backgroundColor = UIColor.blackColor
            rootViewController = ComposeUIViewController { content() }
            hidden = false
        }
    }

    private fun closeWindow() {
        window?.hidden = true
        window?.rootViewController = null
        window?.windowScene = null
        window = null
    }
}

/** The app is told of connected screens, and [askForScene] has iOS give it the one there is, or take it back. */
@Suppress("unused")
fun onAudienceScreenRegistered(askForScene: (Boolean) -> Unit) = IosAudienceScreens.onRegistered(askForScene)

/** Whether there is a screen to ask for. */
@Suppress("unused")
fun onAudienceScreenAvailable(isAvailable: Boolean) = IosAudienceScreens.onAvailable(isAvailable)

/** The answer to having asked: the [scene] to draw on. */
@Suppress("unused")
fun onAudienceSceneConnected(scene: UIWindowScene) = IosAudienceScreens.onSceneConnected(scene)

/** The [scene] is gone, its screen with it or not. */
@Suppress("unused")
fun onAudienceSceneDisconnected(scene: UIWindowScene) = IosAudienceScreens.onSceneDisconnected(scene)
