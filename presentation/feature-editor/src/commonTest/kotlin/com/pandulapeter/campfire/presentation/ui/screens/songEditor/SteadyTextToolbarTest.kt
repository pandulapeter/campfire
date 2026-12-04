/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SteadyTextToolbarTest {

    @Test
    fun `a menu the system closed by itself is still hidden by the field`() {
        val system = SelfClosingToolbar()
        val toolbar = SteadyTextToolbar(system)
        toolbar.showMenu(rect = Rect.Zero, onPasteRequested = {})
        system.status = TextToolbarStatus.Hidden

        // What a text field does as its text changes.
        if (toolbar.status == TextToolbarStatus.Shown) toolbar.hide()

        assertTrue(system.isForgotten)
        assertEquals(TextToolbarStatus.Hidden, toolbar.status)
    }

    private class SelfClosingToolbar : TextToolbar {

        override var status = TextToolbarStatus.Hidden
        var isForgotten = false

        override fun showMenu(
            rect: Rect,
            onCopyRequested: (() -> Unit)?,
            onPasteRequested: (() -> Unit)?,
            onCutRequested: (() -> Unit)?,
            onSelectAllRequested: (() -> Unit)?,
        ) {
            status = TextToolbarStatus.Shown
        }

        override fun hide() {
            status = TextToolbarStatus.Hidden
            isForgotten = true
        }
    }
}
