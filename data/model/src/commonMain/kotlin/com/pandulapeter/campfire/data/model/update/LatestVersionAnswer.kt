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
 * What the update check's request came to. The website counts a request once it answers it, whatever it answers, so
 * [NoVersion] and [Version] both mean that the day's request has been made; only [Unreachable] leaves it unmade.
 */
sealed interface LatestVersionAnswer {

    /** No answer reached the app: a transport failure or a timeout. */
    data object Unreachable : LatestVersionAnswer

    /** The website answered, but not with a version: a refusal (no file for the version yet), an error, or a body that does not parse. */
    data object NoVersion : LatestVersionAnswer

    /**
     * The website answered with the [version] to offer: what the platform's channel serves now, or, for a running version
     * whose operating systems that one has left behind, the last release that still installs on all of them.
     *
     * @param minimumOs The oldest operating system [version] installs on, as the platform itself numbers it (iOS `16.0`,
     *   macOS `12.0`, Windows `10.0.19041.0`, Android's API level `28`), or null where the answer names none, as on Linux.
     */
    data class Version(val version: String, val minimumOs: String? = null) : LatestVersionAnswer
}
