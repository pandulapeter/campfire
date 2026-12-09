/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.panes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EditorPanesTest {

    @Test
    fun `split shows as edit where two panes do not fit`() =
        assertEquals(EditorPanes.EDIT, shownPanes(selected = EditorPanes.SPLIT, hasRoomForSplitPanes = false, isBackingOffered = true))

    @Test
    fun `split comes back where they fit again`() =
        assertEquals(EditorPanes.SPLIT, shownPanes(selected = EditorPanes.SPLIT, hasRoomForSplitPanes = true, isBackingOffered = true))

    @Test
    fun `a single pane is shown whatever the room`() =
        assertEquals(EditorPanes.PREVIEW, shownPanes(selected = EditorPanes.PREVIEW, hasRoomForSplitPanes = false, isBackingOffered = true))

    @Test
    fun `the backing shows while it is offered and the text in its place once it is not`() {
        assertEquals(EditorPanes.BACKING, shownPanes(selected = EditorPanes.BACKING, hasRoomForSplitPanes = false, isBackingOffered = true))
        assertEquals(EditorPanes.EDIT, shownPanes(selected = EditorPanes.BACKING, hasRoomForSplitPanes = true, isBackingOffered = false))
    }

    @Test
    fun `saved panes restore without enum reflection`() {
        assertEquals(EditorPanes.EDIT, EditorPanes.Saver.restore("EDIT"))
        assertEquals(EditorPanes.PREVIEW, EditorPanes.Saver.restore("PREVIEW"))
        assertEquals(EditorPanes.SPLIT, EditorPanes.Saver.restore("SPLIT"))
        assertEquals(EditorPanes.BACKING, EditorPanes.Saver.restore("BACKING"))
    }

    @Test
    fun `an obsolete saved pane starts fresh`() = assertNull(EditorPanes.Saver.restore("THREE_PANES"))
}
