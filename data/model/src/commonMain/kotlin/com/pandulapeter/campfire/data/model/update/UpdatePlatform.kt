/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.update

/**
 * The builds the update check asks about, each under a folder of its own in the website's `latest/`, which says per
 * build the version its own channel serves now: one release reaches the stores on different days. The web build has
 * none: it asks its own deployment which build is current.
 *
 * @property id The folder's name, which is also how the request names the build. Never renamed: the website's
 *   workflow writes these folders and the usage counts read the requests made for them.
 */
enum class UpdatePlatform(val id: String) {
    ANDROID("android"),
    IOS("ios"),
    MACOS("macos"),
    WINDOWS("windows"),
    LINUX("linux"),
}
