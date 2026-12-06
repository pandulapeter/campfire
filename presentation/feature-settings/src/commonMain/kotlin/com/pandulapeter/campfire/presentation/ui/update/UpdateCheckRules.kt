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

import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.presentation.ui.platform.AppBuild
import com.pandulapeter.campfire.presentation.ui.platform.Distribution

/**
 * Whether [candidate] is a later version than [current], comparing the dotted parts as numbers (`5.10.0` is after
 * `5.9.2`), a missing part counting as 0. A version with a part that does not start with a digit is never newer, so an
 * answer nobody can read offers nothing; a part's suffix after its digits (`3-beta`) is ignored.
 */
internal fun isNewerVersion(candidate: String, current: String): Boolean {
    val candidateParts = versionParts(candidate) ?: return false
    val currentParts = versionParts(current) ?: return false
    for (index in 0 until maxOf(candidateParts.size, currentParts.size)) {
        val difference = candidateParts.getOrElse(index) { 0 }.compareTo(currentParts.getOrElse(index) { 0 })
        if (difference != 0) return difference > 0
    }
    return false
}

private fun versionParts(version: String): List<Int>? = version.trim().split('.').map { part ->
    part.takeWhile(Char::isDigit).toIntOrNull() ?: return null
}

/**
 * The version the update prompt offers, or null: [latest] when it is newer than the running [current] and than the
 * version the user last dismissed, so that a dismissed version is never offered again and a newer one is.
 */
internal fun offeredUpdateVersion(latest: String?, current: String, dismissed: String?) = latest?.takeIf { version ->
    isNewerVersion(version, current) && (dismissed == null || isNewerVersion(version, dismissed))
}

/**
 * Whether this build shows the update check's prompt at all. The web build never does: it switches to a new build by
 * itself (`app/web`), and only sends the request. Android shows it only where Play's own check answered with an error
 * (a build Play did not install), since a build Play installed is offered its updates by Play, and one update is never
 * offered twice.
 */
internal fun isUpdatePromptAllowed(build: AppBuild, hasStoreCheckFailed: Boolean) = when (build) {
    AppBuild.WEB -> false
    AppBuild.ANDROID -> hasStoreCheckFailed
    AppBuild.IOS, AppBuild.MACOS, AppBuild.WINDOWS, AppBuild.LINUX -> true
}

/** Where the prompt's Update goes: the build's own store, or the GitHub release on Linux, which has none. */
internal fun updatePageUrl(build: AppBuild): String? = when (build) {
    AppBuild.ANDROID -> Distribution.PLAY_STORE.listingUrl
    AppBuild.IOS -> Distribution.APP_STORE.listingUrl
    AppBuild.MACOS -> Distribution.MAC_APP_STORE.listingUrl
    AppBuild.WINDOWS -> Distribution.MICROSOFT_STORE.listingUrl
    AppBuild.LINUX -> LINUX_RELEASE_URL
    AppBuild.WEB -> null
}

/**
 * How the request names the build: iPadOS is `ios`, and the desktop build is the system it runs on. Null for the web
 * build, which sends no update check: it already asks its own deployment which build is current (`app/web`).
 */
internal fun updatePlatformOf(build: AppBuild): UpdatePlatform? = when (build) {
    AppBuild.ANDROID -> UpdatePlatform.ANDROID
    AppBuild.IOS -> UpdatePlatform.IOS
    AppBuild.MACOS -> UpdatePlatform.MACOS
    AppBuild.WINDOWS -> UpdatePlatform.WINDOWS
    AppBuild.LINUX -> UpdatePlatform.LINUX
    AppBuild.WEB -> null
}

/**
 * Whether Settings → Features offers the Update check switch: only where the build sends the check. Never on the web,
 * whose own daily `build.json` check is how it updates itself and is not optional.
 */
internal fun hasUpdateCheckSwitch(build: AppBuild) = updatePlatformOf(build) != null

private const val LINUX_RELEASE_URL = "https://github.com/pandulapeter/campfire/releases/latest"
