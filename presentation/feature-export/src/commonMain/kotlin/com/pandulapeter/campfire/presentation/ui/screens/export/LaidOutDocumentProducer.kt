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

import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.presentation.ui.print.printNotationsOf
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.print.PrintEngravings
import com.pandulapeter.campfire.presentation.ui.print.PrintLabels
import com.pandulapeter.campfire.presentation.ui.print.PrintRenderer
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import com.pandulapeter.campfire.presentation.ui.print.layoutPrintDocument
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * The document [source] lays out to with [settings], for the PDF only. The last document stays on screen while the next
 * one is laid out, so that a step of an option fades from one page to the next instead of blanking the preview to a
 * spinner each time. Retry is keyed too ([ExportState.attempt]): the source it reads again equals the one that failed
 * to lay out, so without it nothing would. [renderer] is a key alone, the layout measuring with one of [newRenderer]'s
 * of its own on the main thread. The ABC tunes are engraved for the columns ([abcRenderer]) right before each layout,
 * which waits for them, so the preview and the file never show a tune as text that would print as a staff; they are
 * kept per width for the source and renderer, so a step that keeps the column's width engraves nothing.
 */
@Composable
internal fun produceLaidOutDocument(
    state: ExportState,
    source: PrintSource?,
    settings: PrintSettings,
    labels: PrintLabels,
    renderer: PrintRenderer,
    newRenderer: () -> PrintRenderer,
    abcRenderer: AbcRenderer?,
): State<LaidOutDocument?> {
    val engravings = remember(source, abcRenderer) { PrintEngravings() }
    return produceState<LaidOutDocument?>(null, source, settings, labels, renderer, abcRenderer, state.attempt) {
        state.layoutFailed = false
        val input = source
        val inputSettings = settings
        if (input == null || input.songs.isEmpty()) {
            value = null
            return@produceState
        }
        // An export of the library's own files has no pages, and the ones laid out for the PDF are kept for the format being switched back,
        // which then lays out nothing again.
        // One not analysed yet has none either, and the ones on screen stay until it is.
        if (inputSettings.format != PrintSettings.Format.PDF || !input.isAnalysed) return@produceState
        if (value?.isLaidOutFrom(input, inputSettings, labels, renderer) == true) return@produceState
        // A burst of steps is one layout, but the first one, with nothing on screen yet, starts at once.
        if (value != null) delay(LAYOUT_DEBOUNCE)
        try {
            val notations = abcRenderer?.let { printNotationsOf(input, inputSettings, it, engravings) }.orEmpty()
            // On the main thread, which the layout yields often enough to keep drawing: Compose lays every text out through a
            // cache the whole process shares, which on iOS is a map nothing locks, so text measured on another thread crashes.
            val measurements = newRenderer()
            val document = layoutPrintDocument(
                source = input,
                settings = inputSettings,
                labels = labels,
                measureText = measurements::width,
                notations = notations,
                measureLyric = measurements::lyricLayout,
                imageSizes = measurements.imageSizesOf(input),
            )
            value = LaidOutDocument(
                document = document,
                source = input,
                settings = inputSettings,
                labels = labels,
                renderer = renderer,
                generation = (value?.generation ?: 0) + 1,
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            state.layoutFailed = true
        }
    }
}

/** How long the options have to hold still before the pages are laid out again, so that a burst of steps is one layout. */
private val LAYOUT_DEBOUNCE = 120.milliseconds
