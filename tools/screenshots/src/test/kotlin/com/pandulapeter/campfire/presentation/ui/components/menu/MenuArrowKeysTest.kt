/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_files
import com.pandulapeter.campfire.presentation.resources.songs_create_song
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** A menu opened on the desktop is walked with the arrow keys, as Material's own dropdown is. */
@OptIn(ExperimentalTestApi::class)
internal class MenuArrowKeysTest {

    @Test
    fun `the arrow keys move between the entries of an open menu`() = runAppTest(platform = ImpersonatedPlatform.WINDOWS) {
        tap(hasContentDescription(string(Res.string.songs_new_song)))
        // The songs screen under the menu offers the same in its own hint, before the menu's.
        val create = onAllNodes(hasText(string(Res.string.songs_create_song)) and hasClickAction()).onLast()
        val importFiles = onAllNodes(hasText(string(Res.string.import_files)) and hasClickAction()).onLast()
        create.performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        create.assertIsFocused()
        create.performKeyInput { pressKey(Key.DirectionDown) }
        waitForIdle()
        importFiles.assertIsFocused()
        importFiles.performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
        create.assertIsFocused()
    }
}
