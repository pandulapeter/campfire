/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.firstRun

import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/** Whether the stored preferences still owe the onboarding, null before the first run has written any. */
internal fun AppTestScope.isOnboardingPending() = preferencesOrNull()?.let { it["isOnboardingPending"]?.jsonPrimitive?.boolean ?: false }

internal fun AppTestScope.seenWhatsNewVersions() =
    preferencesOrNull()?.get("seenWhatsNewVersions")?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()

internal fun AppTestScope.preferencesOrNull() = if (File(dataDirectory, "preferences/preferences.json").isFile) storedPreferences() else null

/** Every file of the library, as its path inside the library folder. */
internal fun AppTestScope.libraryFiles() =
    library.walk().filter { it.isFile }.map { it.relativeTo(library).invariantSeparatorsPath }.toSet()

internal val DEMO_LIBRARY = setOf(
    "songs/$HOUSE_OF_THE_RISING_SUN",
    "songs/$HOME_ON_THE_RANGE",
    "setlists/getting_started.setlist.json",
)
internal const val HOUSE_TITLE = "House of the Rising Sun"
internal const val HOME_TITLE = "Home on the Range"
internal const val SONGS_TIMEOUT_MILLIS = 10_000L
