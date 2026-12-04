/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.instrument

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.resources.tuner_mode_chromatic
import com.pandulapeter.campfire.presentation.resources.tuner_strings
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class TunerSheetTitleTest {

    @Test
    fun `a phone's tuner sheet shows its title and its modes whole in every language`() {
        val cut = APP_LANGUAGES.filterNot { language ->
            var isWhole = false
            runAppTest(appearance = TestAppearance(language = language)) {
                openSong()
                viewModel.dialogHost.showDialog(DialogType.Tuner)
                waitForIdle()
                isWhole = listOf(
                    hasText(string(Res.string.tuner)) and isHeading(),
                    hasText(string(Res.string.tuner_strings)) and hasAnyAncestor(isSelectable()),
                    hasText(string(Res.string.tuner_mode_chromatic)) and hasAnyAncestor(isSelectable()),
                ).all { textLayout(it).isWhole }
            }
            isWhole
        }
        assertEquals(emptyList(), cut)
    }
}
