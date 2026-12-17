/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RestartOfferTest {

    private fun isOffered(
        hasUnsavedEditorChanges: Boolean = false,
        isSyncing: Boolean = false,
        isImporting: Boolean = false,
        queuedImportCount: Int = 0,
        isMetronomePlaying: Boolean = false,
    ) = isRestartOffered(
        hasUnsavedEditorChanges = hasUnsavedEditorChanges,
        isSyncing = isSyncing,
        isImporting = isImporting,
        queuedImportCount = queuedImportCount,
        isMetronomePlaying = isMetronomePlaying,
    )

    @Test
    fun `a restart is offered over an app at rest`() = assertTrue(isOffered())

    @Test
    fun `a restart waits for an import being written`() = assertFalse(isOffered(isImporting = true))

    @Test
    fun `a restart waits for a review that has not been answered`() = assertFalse(isOffered(queuedImportCount = 1))

    @Test
    fun `a restart waits for unsaved text and a sync run and a playing click`() {
        assertFalse(isOffered(hasUnsavedEditorChanges = true))
        assertFalse(isOffered(isSyncing = true))
        assertFalse(isOffered(isMetronomePlaying = true))
    }
}
