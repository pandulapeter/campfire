/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * What this installation remembers of the update check (`CheckForUpdateUseCase`). Never exported or synced: the day is
 * what keeps the check to one request per installation and day, which the website counts as one active device.
 *
 * @param lastEpochDay The UTC date the check last had an answer, in days since 1970-01-01; null before the first one.
 *   A failed request does not set it, so the next return to the app asks again.
 * @param latestVersion The version the last answer named, so that a prompt put away without an answer (a tap outside it)
 *   is offered again by the next launch, even one on a day the check sends nothing.
 * @param latestMinimumOs The oldest operating system [latestVersion] installs on, as the last answer named it
 *   (`LatestVersionAnswer.Version`), or null where it named none.
 * @param dismissedVersion The newest version the user said Later to: it, and any version not newer, is not offered again
 *   until [dismissedAtEpochMillis] is three days past.
 * @param dismissedAtEpochMillis When [dismissedVersion] was said Later to, in milliseconds since 1970-01-01 UTC.
 */
data class UpdateCheck(
    val lastEpochDay: Long? = null,
    val latestVersion: String? = null,
    val latestMinimumOs: String? = null,
    val dismissedVersion: String? = null,
    val dismissedAtEpochMillis: Long? = null,
)
