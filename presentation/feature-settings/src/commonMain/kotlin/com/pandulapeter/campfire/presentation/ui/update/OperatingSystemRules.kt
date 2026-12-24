/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import com.pandulapeter.campfire.presentation.ui.platform.AppBuild

/**
 * Whether a version whose oldest operating system is [minimum] installs on the [running] one. Anything not known or not
 * readable counts as supported: an update that turns out not to install costs less than one never offered.
 */
internal fun isOperatingSystemSupported(minimum: String?, running: String?) =
    minimum == null || running == null || !isNewerVersion(candidate = minimum, current = running)

/** The name users know the operating system by whose version [build]'s answer numbers as [minimum]: iOS 16, Android 11. */
internal fun operatingSystemName(build: AppBuild, minimum: String): String = when (build) {
    AppBuild.ANDROID -> "Android ${minimum.toIntOrNull()?.let(::androidVersionOf) ?: minimum}"
    AppBuild.IOS -> "iOS ${minimum.removeSuffix(".0")}"
    AppBuild.MACOS -> "macOS ${minimum.removeSuffix(".0")}"
    AppBuild.WINDOWS -> windowsNameOf(minimum)
    AppBuild.LINUX, AppBuild.WEB -> minimum
}

/** From API level 33 on, Android 13, every yearly version has been one level; the ones before are listed. */
private fun androidVersionOf(apiLevel: Int) = when {
    apiLevel >= 33 -> "${apiLevel - 20}"
    apiLevel == 32 -> "12L"
    apiLevel == 31 -> "12"
    apiLevel in 28..30 -> "${apiLevel - 19}"
    else -> null
}

/** Windows 11 is still numbered 10.0, told apart by its build alone; any build but its first is named as well. */
private fun windowsNameOf(minimum: String): String {
    val build = minimum.split('.').getOrNull(2)?.toIntOrNull() ?: return "Windows $minimum"
    return when {
        build == FIRST_WINDOWS_11_BUILD -> "Windows 11"
        build > FIRST_WINDOWS_11_BUILD -> "Windows 11 ($build)"
        else -> "Windows 10 ($build)"
    }
}

private const val FIRST_WINDOWS_11_BUILD = 22_000
