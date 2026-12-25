/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.allStringResources
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.breaksAWord
import com.pandulapeter.campfire.screenshots.fitsItsRoom
import com.pandulapeter.campfire.screenshots.offlineFakes
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every stop of the screen tour at the largest system text size on the smallest phone: no text is broken in the middle
 * of a word, and none of the app's own words is cut short. A name somebody typed (a song's, a setlist's) may end in an
 * ellipsis, so only a text that is one of the app's strings is held to being whole; one with a value put into it is not
 * told from a name. German and Hungarian walk it too, for the long words English has none of.
 */
@OptIn(ExperimentalTestApi::class)
class LargeTextTourTest {

    @Test
    fun `no label is broken inside a word or cut short on any screen or dialog at the largest text size`() = tour(AppLanguage.ENGLISH, textScale = 2f)

    @Test
    fun `no German label is broken inside a word or cut short at the largest text size`() = tour(AppLanguage.GERMAN, textScale = 2f)

    @Test
    fun `no Hungarian label is broken inside a word or cut short at the largest text size`() = tour(AppLanguage.HUNGARIAN, textScale = 2f)

    @Test
    fun `no Hungarian label is broken inside a word or cut short at the ordinary text size`() = tour(AppLanguage.HUNGARIAN, textScale = 1f)

    private fun tour(language: AppLanguage, textScale: Float) =
        runAppTest(appearance = TestAppearance(language = language, textScale = textScale), setlists = listOf(DATED_SETLIST), extraFakes = listOf(offlineFakes)) {
            val words = Res.allStringResources.values.mapTo(mutableSetOf()) { string(it) }
            val home = viewModel.navigator.backStack.first()
            val stops = screenTourStops(
                song = viewModel.libraryState.allSongs.value.minBy { it.fileName },
                setlist = viewModel.libraryState.setlists.value.minBy { it.fileName },
            )
            val problems = stops.sortedBy { CampfireDestination.ImportReport in it.stack }.flatMap { stop ->
                if (CampfireDestination.ImportReport in stop.stack && viewModel.importReportState.report == null) reviewImport()
                runOnIdle {
                    viewModel.dialogHost.setVisibleDialog(null)
                    viewModel.navigator.updateBackStack {
                        clear()
                        addAll(listOf(home) + stop.stack.filter { it != home })
                    }
                }
                waitForIdle()
                runOnIdle { viewModel.dialogHost.setVisibleDialog(stop.dialog) }
                waitForIdle()
                val shown = onAllNodes(hasTextLayout, useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced }
                shown.mapNotNull { it.problem(words) }.map { "${stop.name}: $it" }
            }
            assertEquals("", problems.distinct().joinToString("\n"))
        }

    private fun AppTestScope.reviewImport() {
        runOnIdle { viewModel.importController.importFiles(screenTourImport.map { (name, text) -> ImportedFile(name = name, bytes = text.encodeToByteArray()) }) }
        waitUntil(timeoutMillis = IMPORT_TIMEOUT_MILLIS) { viewModel.importReportState.report != null }
    }

    private fun SemanticsNode.problem(words: Set<String>): String? {
        val text = config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }.orEmpty()
        // A text composed and not laid out yet has no layout to answer with.
        val layout = mutableListOf<TextLayoutResult>().also { val _ = config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.singleOrNull() ?: return null
        return when {
            // An e-mail address is one word longer than the phone is wide.
            layout.breaksAWord && '@' !in text -> "\"$text\" is broken in the middle of a word."
            text in words && !layout.fitsItsRoom -> "\"$text\" is cut short."
            else -> null
        }
    }

    private companion object {
        val hasTextLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
        const val IMPORT_TIMEOUT_MILLIS = 10_000L
    }
}
