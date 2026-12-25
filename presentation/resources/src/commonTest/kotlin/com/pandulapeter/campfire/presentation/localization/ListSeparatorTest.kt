/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.localization

import kotlin.test.Test
import kotlin.test.assertEquals

class ListSeparatorTest {

    @Test
    fun `a list in Persian is parted by the Persian comma and in every other language by the Latin one`() {
        AppLocale.entries.forEach { language ->
            assertEquals(if (language == AppLocale.FA) "\u060C " else ", ", listSeparator(language), language.code)
        }
    }
}
