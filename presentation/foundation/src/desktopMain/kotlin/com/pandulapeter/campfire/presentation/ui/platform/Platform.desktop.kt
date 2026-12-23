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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.library.isDesktopDebugRun

actual val isDesktopPlatform
    get() = when (PlatformImpersonation.platform) {
        null, ImpersonatedPlatform.MACOS, ImpersonatedPlatform.WINDOWS -> true
        ImpersonatedPlatform.ANDROID, ImpersonatedPlatform.IOS -> false
    }

actual val isLaunchScreenWholeStartup = true

actual val isStartupScreenHeldUntilAppReady = false

actual val isImportBoundToPage = false

// The library is in the platform's application data folder, which the user can open and edit files in.
actual val isBackGestureFollowedMidTransition = false

actual val isLibraryEditableOutsideApp get() = PlatformImpersonation.platform != ImpersonatedPlatform.ANDROID

// Windows and macOS have none. The taskbar button of a packaged app (the Microsoft Store's) is drawn from the package's
// logos, which a running app cannot change, so a switch there would only work in a build nobody is handed; and an image
// given to the Dock at runtime is a flat picture macOS cannot draw in its clear, tinted or dark icon styles.
actual val appIconSurface: AppIconSurface?
    get() = when (PlatformImpersonation.platform) {
        ImpersonatedPlatform.ANDROID -> AppIconSurface.LAUNCHER
        ImpersonatedPlatform.IOS -> AppIconSurface.HOME_SCREEN
        ImpersonatedPlatform.MACOS, ImpersonatedPlatform.WINDOWS -> null
        null -> if (isMacOs || isWindows) null else AppIconSurface.WINDOW
    }

// The store of the machine, not of the build: a Mac build made by hand answers to the Mac App Store's rules and sends
// a review there like the one the store hands out. Linux has no store.
actual val platformStore: Distribution?
    get() = when (PlatformImpersonation.platform) {
        ImpersonatedPlatform.ANDROID -> Distribution.PLAY_STORE
        ImpersonatedPlatform.IOS -> Distribution.APP_STORE
        ImpersonatedPlatform.MACOS -> Distribution.MAC_APP_STORE
        ImpersonatedPlatform.WINDOWS -> Distribution.MICROSOFT_STORE
        null -> when {
            isMacOs -> Distribution.MAC_APP_STORE
            isWindows -> Distribution.MICROSOFT_STORE
            else -> null
        }
    }

actual fun PointerEvent.wheelNotches() = changes.fold(Offset.Zero) { total, change -> total + change.scrollDelta }

actual fun PointerEvent.pressedWith(change: PointerInputChange) = change.type

actual val wheelNotchDistance get() = if (isMacOs) 10.dp else 100.dp

private val operatingSystem get() = System.getProperty("os.name").orEmpty().lowercase()

internal val isMacOs get() = operatingSystem.contains("mac") || operatingSystem.contains("darwin")

// "darwin" has a "win" in it as well, so the two are not independent questions.
internal val isWindows get() = !isMacOs && operatingSystem.contains("win")

actual val appBuild: AppBuild
    get() = when (PlatformImpersonation.platform) {
        ImpersonatedPlatform.ANDROID -> AppBuild.ANDROID
        ImpersonatedPlatform.IOS -> AppBuild.IOS
        ImpersonatedPlatform.MACOS -> AppBuild.MACOS
        ImpersonatedPlatform.WINDOWS -> AppBuild.WINDOWS
        null -> when {
            isMacOs -> AppBuild.MACOS
            isWindows -> AppBuild.WINDOWS
            else -> AppBuild.LINUX
        }
    }

actual val isDebugBuild get() = isDesktopDebugRun
