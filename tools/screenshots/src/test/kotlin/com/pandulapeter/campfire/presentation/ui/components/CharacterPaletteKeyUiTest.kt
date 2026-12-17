/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_new_setlist_title
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A field that hears Ctrl + Cmd + Space ends the app on iOS alone. What tells that it heard the key on any machine is the
 * character the press carries, which the field would type.
 */
@OptIn(ExperimentalTestApi::class)
internal class CharacterPaletteKeyUiTest {

    @Test
    fun `on iOS a field on a screen never hears Ctrl and Cmd and Space`() = runAppTest(platform = ImpersonatedPlatform.IOS) {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.F) } }
        waitUntil { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertPaletteKeyIsNotHeardBy(onNode(hasSetTextAction()))
    }

    @Test
    fun `on iOS a field in a sheet never hears Ctrl and Cmd and Space`() = runAppTest(platform = ImpersonatedPlatform.IOS) {
        runOnIdle { viewModel.dialogHost.setVisibleDialog(DialogType.NewSetlist) }
        val title = hasText(string(Res.string.setlists_new_setlist_title)) and hasSetTextAction() and hasAnyAncestor(isDialog())
        waitUntil { onAllNodes(title).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertPaletteKeyIsNotHeardBy(onNode(title))
    }

    private fun AppTestScope.assertPaletteKeyIsNotHeardBy(field: SemanticsNodeInteraction) {
        field.performTextInput("a")
        typeSpace(isCtrlPressed = true, isMetaPressed = true)
        assertEquals("a", textOf(field))
        // The same press without Ctrl and Cmd is typed, so the one above would have been.
        typeSpace()
        assertEquals("a ", textOf(field))
    }

    private fun textOf(field: SemanticsNodeInteraction) = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
}
