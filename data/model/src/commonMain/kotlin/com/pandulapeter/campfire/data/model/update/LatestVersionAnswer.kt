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

    /** The website answered that [version] is what the platform's channel serves now. */
    data class Version(val version: String) : LatestVersionAnswer
}
