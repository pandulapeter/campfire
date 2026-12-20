/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.labels

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_languages_edit
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openAboutTheSongTile
import com.pandulapeter.campfire.screenshots.runAppTest
import java.io.File
import kotlin.test.Test

/** The Languages sheet's field: the keyboard's Search ticks the only language left by what is typed, and never unticks it. */
@OptIn(ExperimentalTestApi::class)
internal class LanguagesSheetFlowTest {

    @Test
    fun `Search ticks the only language matching and leaves it ticked the second time`() = runAppTest {
        openAboutTheSongTile(Res.string.song_details_languages_edit)
        val field = onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog())).onLast()
        field.performTextInput("Hungarian")
        field.performImeAction()
        val song = File(songsFolder, HOUSE_OF_THE_RISING_SUN)
        waitForLibrary { "hu}" in song.readText() }
        field.performImeAction()
        waitForIdle()
        waitForLibrary { "hu}" in song.readText() }
    }
}
