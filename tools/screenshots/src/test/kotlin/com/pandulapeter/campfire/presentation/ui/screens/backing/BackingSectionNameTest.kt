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

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.backing_section_rename
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.tapScrolledTo
import kotlin.test.Test

/**
 * A chart's section named through the shared section picker: a kind picked writes its name as the grid's label and is
 * marked as that kind, Rename changes the name it reads, and a name of the player's own, typed under Other, is the label
 * alone.
 */
internal class BackingSectionNameTest {

    @Test
    fun `a section takes a kind’s name and then is renamed and given a name of its own`() = runAppTest {
        openBacking()
        val inSheet = hasAnyAncestor(isDialog())
        val chorus = string(Res.string.song_editor_section_chorus)
        tapScrolledTo(hasContentDescription(text(Res.string.backing_section_edit, string(Res.string.backing_section_untitled, 1))) and hasClickAction())
        tap(hasText(chorus) and hasClickAction() and inSheet)
        waitForLibrary { draft()?.contains("{start_of_grid: $chorus}") == true }
        onNode(hasText(chorus) and hasClickAction() and inSheet).assertIsSelected()

        // Rename opens on the name as it reads, selected, so that what is typed replaces it.
        tap(hasText(string(Res.string.backing_section_rename)) and hasClickAction() and inSheet)
        onNode(hasSetTextAction() and isFocused() and inSheet).assert(hasText(chorus)).performTextInput("Refrain")
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        waitForLibrary { draft()?.contains("{start_of_grid: Refrain}") == true }

        tap(hasText("Refrain") and hasClickAction() and inSheet)
        // The name picker opens over the section's sheet, whose tempo is typed into too: its field is the one focused.
        onNode(hasSetTextAction() and isFocused() and inSheet).performTextInput("Last chorus, loud")
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        waitForLibrary { draft()?.contains("{start_of_grid: Last chorus, loud}") == true }
        onNode(hasText("Last chorus, loud") and hasClickAction() and inSheet).assertIsSelected()
    }

    private fun AppTestScope.draft() = storedBackingDraft()
}
