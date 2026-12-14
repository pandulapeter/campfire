/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * A chart's section named at the top of its sheet: a kind's chip writes its name as the grid's label, into the field too,
 * and is marked as that kind; a name typed into the field is the label alone, written as it is typed.
 */
internal class BackingSectionNameTest {

    @Test
    fun `a section takes a kind’s name and then a name typed into its field`() = runAppTest {
        openBacking()
        val inSheet = hasAnyAncestor(isDialog())
        val chorus = string(Res.string.song_editor_section_chorus)
        tap(hasContentDescription(text(Res.string.backing_section_edit, string(Res.string.backing_section_untitled, 1))) and hasClickAction())
        tap(hasText(chorus) and hasClickAction() and !hasSetTextAction() and inSheet)
        waitForLibrary { draft()?.contains("{start_of_grid: $chorus}") == true }
        onNode(hasText(chorus) and hasClickAction() and !hasSetTextAction() and inSheet).assertIsSelected()

        // The field holds the name the chip wrote, and what is typed there is the label.
        onNode(hasSetTextAction() and hasText(chorus) and inSheet).performTextReplacement("Last chorus, loud")
        waitForLibrary { draft()?.contains("{start_of_grid: Last chorus, loud}") == true }
        onNode(hasText(chorus) and hasClickAction() and !hasSetTextAction() and inSheet).assertIsNotSelected()
    }

    private fun AppTestScope.draft() = storedBackingDraft()
}
