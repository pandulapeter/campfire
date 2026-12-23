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
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

actual val isDesktopPlatform = false

actual val isLaunchScreenWholeStartup = false

actual val isStartupScreenHeldUntilAppReady = false

actual val isImportBoundToPage = false

// Info.plist declares UIFileSharingEnabled and LSSupportsOpeningDocumentsInPlace, so the documents directory the
// library lives in shows up under "On My iPhone".
actual val isBackGestureFollowedMidTransition = false

actual val isLibraryEditableOutsideApp = true

actual val appIconSurface: AppIconSurface? = AppIconSurface.HOME_SCREEN

actual val platformStore: Distribution? = Distribution.APP_STORE

actual fun PointerEvent.wheelNotches() = changes.fold(Offset.Zero) { total, change -> total + change.scrollDelta }

actual fun PointerEvent.pressedWith(change: PointerInputChange) = change.type

actual val wheelNotchDistance = 64.dp

actual val appBuild = AppBuild.IOS

/** Xcode's Debug configuration links the debug framework, Release (and so the App Store) the release one. */
@OptIn(ExperimentalNativeApi::class)
actual val isDebugBuild = Platform.isDebugBinary
