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

import com.pandulapeter.campfire.presentation.localization.AppLocale
import kotlin.test.Test
import kotlin.test.assertEquals

class BackgroundSyncTest {

    @Test
    fun `the sync sentence groups its counts by the language given`() {
        assertEquals("1,200 of 30,000", "{completed} of {total}".withSyncCounts(1200, 30000, AppLocale.DEFAULT))
        assertEquals("1.200 of 30.000", "{completed} of {total}".withSyncCounts(1200, 30000, AppLocale.DE))
        assertEquals("1200 of 30\u00A0000", "{completed} of {total}".withSyncCounts(1200, 30000, AppLocale.HU))
        assertEquals("3 of 10", "{completed} of {total}".withSyncCounts(3, 10, AppLocale.DE))
    }
}
