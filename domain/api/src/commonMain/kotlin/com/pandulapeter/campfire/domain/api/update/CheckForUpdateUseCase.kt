/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.update

import com.pandulapeter.campfire.data.model.update.UpdatePlatform

/**
 * The update check: asks the website which version [UpdatePlatform]'s channel serves now, **at most once per UTC
 * calendar day per installation**, since the website counts each request as one active device that day.
 *
 * Nothing is asked while `UserPreferences.isUpdateCheckEnabled` is off, or once the stored day
 * (`UpdateCheck.lastEpochDay`) is [todayEpochDay]. Any answer stores it, one naming no version too (the website has
 * counted the request all the same); only a request no answer reached does not, so the next return to the app asks
 * again. The caller keeps more than one from being in flight and keeps debug builds from calling at all.
 */
interface CheckForUpdateUseCase {

    /** @param todayEpochDay The UTC date now, in days since 1970-01-01. */
    suspend operator fun invoke(platform: UpdatePlatform, versionName: String, todayEpochDay: Long): UpdateCheckOutcome
}

/** What one call of [CheckForUpdateUseCase] came to, which the caller logs by its kind. */
sealed interface UpdateCheckOutcome {

    /** The switch is off, or the preferences could not be read: nothing was asked. */
    data object SwitchedOff : UpdateCheckOutcome

    /** Today's request has had its answer already: nothing was asked. */
    data object CheckedToday : UpdateCheckOutcome

    /** Asked, and no answer arrived (a transport failure or a timeout); the day is not stored. */
    data object Unanswered : UpdateCheckOutcome

    /** Asked, and the answer named no version (a refusal, an error, or an unreadable body); the day is stored. */
    data object NoVersion : UpdateCheckOutcome

    /** Asked, and the answer named [version], which installs on [minimumOs] and later (`LatestVersionAnswer.Version`). */
    data class Answered(val version: String, val minimumOs: String? = null) : UpdateCheckOutcome
}
