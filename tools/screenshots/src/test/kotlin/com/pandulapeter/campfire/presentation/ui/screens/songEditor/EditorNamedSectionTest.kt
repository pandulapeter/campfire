/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_named_section
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/** The editor's Named section: the shared section picker writes the kind picked as the environment and the name as its label. */
internal class EditorNamedSectionTest {

    @Test
    fun `Named section writes the kind picked with the name typed as its label`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openEditor()
        onNode(hasText(string(Res.string.song_editor_insert_named_section)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        val inSheet = hasAnyAncestor(isDialog())
        tap(hasText(string(Res.string.song_editor_section_chorus)) and hasClickAction() and inSheet)
        onNode(hasSetTextAction() and inSheet).performTextInput("Last chorus, loud")
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val text = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        assertTrue("{start_of_chorus: label=\"Last chorus, loud\"}\n" in text, text)
    }
}
