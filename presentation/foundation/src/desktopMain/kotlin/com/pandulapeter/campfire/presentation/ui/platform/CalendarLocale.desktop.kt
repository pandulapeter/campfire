/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.material3.CalendarLocale
import java.util.Locale

actual fun calendarLocale(languageCode: String): CalendarLocale = Locale.forLanguageTag(languageCode)

actual fun weekLocale(languageCode: String): CalendarLocale = weekLocale(languageCode = languageCode, region = Locale.getDefault().country)

/** Java starts the week of a locale without a region on Sunday whatever its language, so one is always given. */
internal fun weekLocale(languageCode: String, region: String): Locale =
    Locale.Builder().setLanguage(languageCode).setRegion(region.ifEmpty { USUAL_REGIONS[languageCode] ?: WORLD }).build()

/** The regions of the app's languages that do not start the week on Monday, as the world does. */
private val USUAL_REGIONS = mapOf("en" to "US", "fa" to "IR", "he" to "IL", "pt" to "BR")
private const val WORLD = "001"
