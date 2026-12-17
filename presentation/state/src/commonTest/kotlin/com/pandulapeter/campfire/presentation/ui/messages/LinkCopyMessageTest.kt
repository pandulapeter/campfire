/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import com.pandulapeter.campfire.presentation.ui.platform.isCopyConfirmedBySystem
import kotlin.test.Test
import kotlin.test.assertEquals

class LinkCopyMessageTest {

    @Test
    fun `a link the clipboard refused is said not to be copied on every platform`() {
        assertEquals(Message.LinkNotCopied, linkCopyMessageOf(isCopied = false))
    }

    @Test
    fun `a link copied is said to be copied where the platform does not say it itself`() {
        assertEquals(if (isCopyConfirmedBySystem) null else Message.LinkCopied, linkCopyMessageOf(isCopied = true))
    }
}
