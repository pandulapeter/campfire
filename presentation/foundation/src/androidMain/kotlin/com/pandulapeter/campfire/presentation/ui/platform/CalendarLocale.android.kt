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

/** Without a region Android takes the one the language is mostly spoken in by itself. */
actual fun weekLocale(languageCode: String): CalendarLocale =
    Locale.Builder().setLanguage(languageCode).setRegion(Locale.getDefault().country).build()
