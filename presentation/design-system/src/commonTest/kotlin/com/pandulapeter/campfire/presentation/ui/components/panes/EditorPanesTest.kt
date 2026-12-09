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
    fun `saved panes restore without enum reflection`() {
        assertEquals(EditorPanes.EDIT, EditorPanes.Saver.restore("EDIT"))
        assertEquals(EditorPanes.PREVIEW, EditorPanes.Saver.restore("PREVIEW"))
        assertEquals(EditorPanes.VISUAL, EditorPanes.Saver.restore("VISUAL"))
    }

    @Test
    fun `an obsolete saved pane starts fresh`() = assertNull(EditorPanes.Saver.restore("SPLIT"))
}
