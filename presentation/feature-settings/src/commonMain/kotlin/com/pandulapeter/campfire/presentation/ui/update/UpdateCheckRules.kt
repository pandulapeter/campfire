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
import kotlin.time.Duration.Companion.days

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
 * The version the update prompt offers, or null: [latest] when it is newer than the running [current], and than the
 * version the user last said Later to unless that was [DISMISSAL_LIFETIME] ago, so that a dismissed version rests for
 * three days and a newer one is offered at once. A dismissal with no time stored (one from before it was kept) has
 * expired.
 */
internal fun offeredUpdateVersion(
    latest: String?,
    current: String,
    dismissed: String?,
    dismissedAtEpochMillis: Long?,
    nowEpochMillis: Long,
) = latest?.takeIf { version ->
    val isDismissalInForce = dismissed != null &&
        dismissedAtEpochMillis != null &&
        nowEpochMillis - dismissedAtEpochMillis < DISMISSAL_LIFETIME.inWholeMilliseconds
    isNewerVersion(version, current) && (!isDismissalInForce || isNewerVersion(version, dismissed))
}

/** How long Later keeps a version from being offered again. */
internal val DISMISSAL_LIFETIME = 3.days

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

/**
 * Whether the update check's prompt is shown now, where the build shows it at all ([isAllowed], [isUpdatePromptAllowed]):
 * once the app is on screen rather than over the launch screen, and never with another dialog (What's new), an
 * onboarding being gone through, or an editor holding unsaved text in front of it. Each only puts it off.
 */
internal fun isNewVersionPromptShown(
    isAppOnScreen: Boolean,
    isDialogShown: Boolean,
    isOnboardingOpen: Boolean,
    hasUnsavedEditorChanges: Boolean,
    isAllowed: Boolean,
) = isAppOnScreen && !isDialogShown && !isOnboardingOpen && !hasUnsavedEditorChanges && isAllowed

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
 * Whether the prompt asks to close Campfire before updating: the Microsoft Store, where [updatePageUrl] sends every
 * Windows build, cannot finish an update while the app is running, and Campfire cannot tell from the outside when the
 * Store's page is really open to close itself safely.
 */
internal fun isClosingBeforeUpdateAsked(build: AppBuild) = build == AppBuild.WINDOWS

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
