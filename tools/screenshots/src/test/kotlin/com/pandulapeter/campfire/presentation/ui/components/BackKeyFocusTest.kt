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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.openNewSong
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test

/** Back as Android before 13 sends it: a key, which goes back only where Compose does not answer it by moving the focus. */
@OptIn(ExperimentalTestApi::class)
internal class BackKeyFocusTest {

    @Test
    fun `the Back key leaves the focus in the editor's text`() = runAppTest {
        openEditor()
        assertBackKeyMovesNoFocus()
    }

    @Test
    fun `the Back key leaves the focus in a sheet's field`() = runAppTest {
        openNewSong()
        assertBackKeyMovesNoFocus()
    }

    private fun AppTestScope.assertBackKeyMovesNoFocus() {
        val field = onAllNodes(hasSetTextAction()).onFirst()
        field.performClick()
        waitForIdle()
        field.performKeyInput { pressKey(Key.Back) }
        waitForIdle()
        field.assertIsFocused()
    }
}
