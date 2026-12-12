/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.formats.document.PdfTextExtractor
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.export_pdf_saved
import com.pandulapeter.campfire.presentation.resources.print_format_pdf
import com.pandulapeter.campfire.presentation.resources.print_save
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A song with sheet music saved as a PDF from the export screen, the whole way: laid out for the preview, every page drawn
 * on the main thread and written off it, and the file read back as the import reads any PDF, an accent written as a
 * combining mark kept with its letter.
 */
@OptIn(ExperimentalTestApi::class)
internal class PdfExportFlowTest {

    @Test
    fun `a song with sheet music saved as a PDF reads back with its title and its lyrics`() = runAppTest(songs = listOf(A_TUNE)) {
        tap(hasText(A_TUNE_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.share_or_export)) and hasClickAction())
        awaitNode(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        tap(hasText(string(Res.string.print_format_pdf)) and hasClickAction())
        awaitNode(hasContentDescription(string(Res.string.print_save)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.print_save)) and hasClickAction())

        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { savedFiles.isNotEmpty() }
        awaitNode(hasText(string(Res.string.export_pdf_saved), substring = true))
        val (name, bytes) = savedFiles.entries.single()
        assertTrue(name.endsWith(".pdf"), "Saved as $name")
        val lines = PdfTextExtractor.extract(bytes).pages.flatMap { page -> page.lines.map { line -> line.spans.joinToString(separator = "") { it.text } } }
        assertTrue(lines.any { A_TUNE_TITLE in it }, "No title in $lines")
        assertTrue(lines.any { A_TUNE_LYRIC in it }, "No lyrics in $lines")
        // A letter and its combining accent share one box, which the file maps as one piece of text.
        assertTrue(lines.any { A_TUNE_ACCENTED in Normalizer.normalize(it, Normalizer.Form.NFD) }, "No accented lyric in $lines")
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
}

private const val A_TUNE = "campfire_tests-a_tune.cho"
private const val A_TUNE_TITLE = "A Tune"
private const val A_TUNE_LYRIC = "The first verse stands above the tune"
private const val A_TUNE_ACCENTED = "A cafe\u0301 by the fire"
private const val TIMEOUT_MILLIS = 30_000L
