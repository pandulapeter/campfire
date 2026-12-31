/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_new_setlist
import com.pandulapeter.campfire.presentation.resources.songs_choose_setlists
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.typeIntoField
import com.pandulapeter.campfire.screenshots.typedField
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A field keeps the focus of its own window under a sheet opened over it, so two fields can have one at once: what is typed goes
 * into the sheet's alone, from a keyboard's keys and from an input method.
 */
@OptIn(ExperimentalTestApi::class)
internal class TypingOverFocusedFieldTest {

    @Test
    fun `what is typed goes into the new setlist's title, not into the search of the sheet under it`() = assertTypedOverSearch(isLanguageChanged = false)

    @Test
    fun `what is typed goes into the new setlist's title after the search under it changed its language`() = assertTypedOverSearch(isLanguageChanged = true)

    @Test
    fun `what is typed goes into the new song's title, not into the search of the songs under it`() = runAppTest {
        openSongSearch()
        runOnIdle { viewModel.dialogHost.showDialog(DialogType.NewSong) }
        assertTypedIntoTop()
    }

    @Test
    fun `no field is typed into while a sheet with none focused covers one`() = runAppTest {
        openSongSearch()
        runOnIdle { viewModel.dialogHost.showDialog(DialogType.SongFilters) }
        waitForIdle()
        assertEquals(1, focusedTexts().size)
        "Gig".forEach { typeCharacter(it) }
        waitForIdle()
        assertEquals(listOf(""), focusedTexts())
        assertNull(typedField())
    }

    private fun assertTypedOverSearch(isLanguageChanged: Boolean) = runAppTest(setlists = listOf(DATED_SETLIST)) {
        tap(hasContentDescription(string(Res.string.songs_choose_setlists)) and hasAnyAncestor(hasText(RISING_SUN_TITLE)))
        tap(hasSetTextAction() and hasAnyAncestor(isDialog()))
        // Found while it reads in the test's language, which its text leaves as the language changes.
        val newSetlist = onNode(newSetlistRow()).fetchSemanticsNode().id
        if (isLanguageChanged) {
            runOnIdle { viewModel.preferencesController.setLanguage(AppLanguage.SLOVAK) }
            waitForIdle()
        }
        tap(SemanticsMatcher("the New setlist row") { it.id == newSetlist })
        assertTypedIntoTop()
    }

    private fun AppTestScope.newSetlistRow() = hasText(string(Res.string.setlists_new_setlist)) and hasClickAction() and hasAnyAncestor(isDialog())

    private fun AppTestScope.openSongSearch() {
        tap(hasContentDescription(string(Res.string.songs_search)))
        waitUntil { focusedTexts().size == 1 }
    }

    /** Types into the sheet on top, which has a field focused as the one under it has, each way there is. */
    private fun AppTestScope.assertTypedIntoTop() {
        waitForIdle()
        assertEquals(listOf("", ""), focusedTexts())
        "Gig".forEach { typeCharacter(it) }
        waitForIdle()
        assertEquals(listOf("", "Gig"), focusedTexts())
        runOnIdle { inputMethod.type(composing = "´") }
        runOnIdle { inputMethod.type(committed = "é") }
        waitForIdle()
        assertEquals(listOf("", "Gigé"), focusedTexts())
        typeIntoField(" 2")
        assertEquals(listOf("", "Gigé 2"), focusedTexts())
    }

    /** What each focused field holds, those of the sheets on top last. */
    private fun AppTestScope.focusedTexts() =
        onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().map { it.config[SemanticsProperties.EditableText].text }
}
