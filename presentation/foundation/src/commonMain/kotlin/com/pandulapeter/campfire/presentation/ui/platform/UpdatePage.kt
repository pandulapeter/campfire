/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

/** Where every Update button goes: the build's own store, or the GitHub release on Linux, which has none. Null on the web, which updates itself. */
fun updatePageUrl(build: AppBuild): String? = when (build) {
    AppBuild.ANDROID -> Distribution.PLAY_STORE.listingUrl
    AppBuild.IOS -> Distribution.APP_STORE.listingUrl
    AppBuild.MACOS -> Distribution.MAC_APP_STORE.listingUrl
    AppBuild.WINDOWS -> Distribution.MICROSOFT_STORE.listingUrl
    AppBuild.LINUX -> LINUX_RELEASE_URL
    AppBuild.WEB -> null
}

private const val LINUX_RELEASE_URL = "https://github.com/pandulapeter/campfire/releases/latest"
