/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import kotlin.test.Test
import kotlin.test.assertEquals

internal class CoveredTextToolbarTest {

    private val platform = PlatformToolbar()
    private var isCovered = false
    private val toolbar = CoveredTextToolbar(platform) { isCovered }

    @Test
    fun `a menu asked for while nothing covers it is shown`() {
        toolbar.showMenu(rect = FIRST, onCopyRequested = {})
        assertEquals(FIRST, platform.shownAt)
        assertEquals(TextToolbarStatus.Shown, toolbar.status)
    }

    @Test
    fun `a menu is put away while covered and comes back where it was last asked for`() {
        toolbar.showMenu(rect = FIRST, onCopyRequested = {})
        cover(true)
        assertEquals(null, platform.shownAt)
        assertEquals(TextToolbarStatus.Shown, toolbar.status)

        toolbar.showMenu(rect = SECOND, onCopyRequested = {})
        assertEquals(null, platform.shownAt)
        assertEquals(TextToolbarStatus.Shown, toolbar.status)

        cover(false)
        assertEquals(SECOND, platform.shownAt)
    }

    @Test
    fun `a menu hidden by the field while covered does not come back`() {
        toolbar.showMenu(rect = FIRST, onCopyRequested = {})
        cover(true)
        toolbar.hide()
        assertEquals(TextToolbarStatus.Hidden, toolbar.status)
        cover(false)
        assertEquals(null, platform.shownAt)
    }

    private fun cover(isCovered: Boolean) {
        this.isCovered = isCovered
        toolbar.onCoveredChanged(isCovered)
    }

    /** The platform's toolbar: where its menu is shown, null while it is hidden. */
    private class PlatformToolbar : TextToolbar {

        var shownAt: Rect? = null
            private set

        override val status get() = if (shownAt == null) TextToolbarStatus.Hidden else TextToolbarStatus.Shown

        override fun showMenu(
            rect: Rect,
            onCopyRequested: (() -> Unit)?,
            onPasteRequested: (() -> Unit)?,
            onCutRequested: (() -> Unit)?,
            onSelectAllRequested: (() -> Unit)?,
        ) {
            shownAt = rect
        }

        override fun hide() {
            shownAt = null
        }
    }

    private companion object {
        val FIRST = Rect(0f, 0f, 10f, 10f)
        val SECOND = Rect(20f, 0f, 30f, 10f)
    }
}
