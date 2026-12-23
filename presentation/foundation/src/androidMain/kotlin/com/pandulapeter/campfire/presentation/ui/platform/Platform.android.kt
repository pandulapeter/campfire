/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.unit.dp
import org.koin.mp.KoinPlatform

actual val isDesktopPlatform = false

actual val isLaunchScreenWholeStartup = false

actual val isStartupScreenHeldUntilAppReady = true

actual val isImportBoundToPage = false

// The files live in the app's private storage, which no file manager will show.
actual val isBackGestureFollowedMidTransition = true

actual val isLibraryEditableOutsideApp = false

actual val appIconSurface: AppIconSurface? = AppIconSurface.LAUNCHER

actual val platformStore: Distribution? = Distribution.PLAY_STORE

actual fun PointerEvent.wheelNotches() = changes.fold(Offset.Zero) { total, change -> total + change.scrollDelta }

actual fun PointerEvent.pressedWith(change: PointerInputChange) = change.type

actual val wheelNotchDistance = 64.dp

actual val appBuild = AppBuild.ANDROID

/** The debug build type's `isDebuggable`, which the release build never has. */
actual val isDebugBuild by lazy {
    KoinPlatform.getKoin().get<Context>().applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
}
