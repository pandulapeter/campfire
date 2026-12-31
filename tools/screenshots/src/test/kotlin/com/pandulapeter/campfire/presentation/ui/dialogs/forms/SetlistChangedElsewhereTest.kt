/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** A sheet about a setlist while another device renames the setlist or deletes it, as a sync run brings it: a file gone, and one new. */
@OptIn(ExperimentalTestApi::class)
internal class SetlistChangedElsewhereTest {

    @Test
    fun `a description typed as the setlist is renamed elsewhere is saved into it under its new title`() = runSetlistTest {
        open(DialogType.EditSetlist(setlist()))
        typeDescription()
        renameElsewhere()
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { File(library, NEW_PATH).takeIf { it.exists() }?.readText().orEmpty().let { TYPED in it && NEW_TITLE in it } }
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.dialogHost.visibleDialog.value == null }
    }

    @Test
    fun `what is typed into the details of a setlist deleted elsewhere is still there after a Save that cannot be`() = runSetlistTest {
        open(DialogType.EditSetlist(setlist()))
        typeDescription()
        deleteElsewhere()
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        assertEquals(TYPED, onAllNodes(formField)[DESCRIPTION].fetchSemanticsNode().config[SemanticsProperties.InputText].text)
    }

    @Test
    fun `songs are chosen on for a setlist renamed elsewhere`() = runSetlistTest {
        open(DialogType.SongPicker(setlist()))
        renameElsewhere()
        onAllNodes(row and isOn()).fetchSemanticsNodes().let { assertEquals(1, it.size, "Songs ticked after the rename.") }
        tap(row and isOff() and hasText(HOUSE_TITLE, substring = true))
        waitForLibrary { HOUSE_OF_THE_RISING_SUN in File(library, NEW_PATH).readText() }
        assertEquals(1, onAllNodes(row and isOn() and hasText(HOME_TITLE, substring = true)).fetchSemanticsNodes().size)
    }

    @Test
    fun `the songs of a setlist deleted elsewhere are chosen no more`() = runSetlistTest {
        open(DialogType.SongPicker(setlist()))
        deleteElsewhere()
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.dialogHost.visibleDialog.value == null }
    }

    private val formField = hasSetTextAction() and hasAnyAncestor(isDialog())
    private val row = isToggleable() and hasAnyAncestor(isDialog())

    private fun runSetlistTest(test: AppTestScope.() -> Unit) = runAppTest(libraryFiles = mapOf(OLD_PATH to fileOf(OLD_TITLE).encodeToByteArray())) { test() }

    private fun fileOf(title: String) = """{"title": "$title", "description": "", "date": "2020-01-01", "songs": [{"file": "$HOME_ON_THE_RANGE"}]}"""

    private fun AppTestScope.setlist(): Setlist = viewModel.libraryState.setlists.value.single { it.title == OLD_TITLE }

    private fun AppTestScope.open(dialog: DialogType) {
        runOnIdle { viewModel.dialogHost.showDialog(dialog) }
        waitForIdle()
        mainClock.advanceTimeBy(SHEET_OPENING_MILLIS)
    }

    private fun AppTestScope.typeDescription() {
        onAllNodes(formField)[DESCRIPTION].performTextReplacement(TYPED)
        waitForIdle()
    }

    private fun AppTestScope.renameElsewhere() {
        File(library, NEW_PATH).writeText(fileOf(NEW_TITLE))
        deleteElsewhere()
    }

    private fun AppTestScope.deleteElsewhere() {
        check(File(library, OLD_PATH).delete())
        runOnIdle { viewModel.libraryState.refresh() }
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.libraryState.setlists.value.none { it.title == OLD_TITLE } }
        waitForIdle()
    }

    private companion object {
        const val OLD_TITLE = "Gig"
        const val NEW_TITLE = "Big gig"
        const val OLD_PATH = "setlists/gig.setlist.json"
        const val NEW_PATH = "setlists/big_gig.setlist.json"
        const val HOME_TITLE = "Home on the Range"
        const val HOUSE_TITLE = "House of the Rising Sun"
        const val TYPED = "No encore"

        /** The place of the description among the form's fields. */
        const val DESCRIPTION = 1

        /** After which a press is no longer taken for the second of a double tap. */
        const val SHEET_OPENING_MILLIS = 1_000L
    }
}
