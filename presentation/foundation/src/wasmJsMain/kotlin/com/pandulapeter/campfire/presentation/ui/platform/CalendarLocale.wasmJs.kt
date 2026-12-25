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
import androidx.compose.ui.text.intl.Locale

actual fun calendarLocale(languageCode: String): CalendarLocale = Locale(languageCode)

/** The picker reads the browser's own locale for the week here, wherever the browser tells it. */
actual fun weekLocale(languageCode: String): CalendarLocale = calendarLocale(languageCode)
