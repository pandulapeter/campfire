/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.launch

import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkRefusalTest {

    private val review = ImportReport.Review(plan = ImportPlan(), choices = ImportChoices(), isDemoLibrary = false)

    @Test
    fun `an import being read or reviewed is lost and one being written or over is not`() {
        assertEquals(LinkRefusal.IMPORT, lossOf(report = ImportReport.Loading(sourceName = null)))
        assertEquals(LinkRefusal.IMPORT, lossOf(report = review))
        assertNull(lossOf(report = ImportReport.Importing))
        assertNull(lossOf(report = ImportReport.Finished(result = null)))
        assertNull(lossOf(report = null))
    }

    @Test
    fun `a form with something unsaved in it is lost`() {
        assertEquals(LinkRefusal.FORM, lossOf(hasUnsavedForm = true))
        assertNull(lossOf(hasUnsavedForm = false))
    }

    @Test
    fun `what the reader has let go of is no reason to refuse again`() {
        assertEquals(LinkRefusal.FORM, lossOf(report = review, hasUnsavedForm = true, accepted = setOf(LinkRefusal.IMPORT)))
        assertNull(lossOf(report = review, hasUnsavedForm = true, accepted = setOf(LinkRefusal.IMPORT, LinkRefusal.FORM)))
    }

    private fun lossOf(report: ImportReport? = null, hasUnsavedForm: Boolean = false, accepted: Set<LinkRefusal> = emptySet()) =
        linkLossOf(report = report, hasUnsavedForm = hasUnsavedForm, accepted = accepted)
}
