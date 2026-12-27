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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.print.PrintDocument
import com.pandulapeter.campfire.presentation.ui.print.PrintLabels
import com.pandulapeter.campfire.presentation.ui.print.PrintRenderer
import com.pandulapeter.campfire.presentation.ui.print.PrintSource

/**
 * What the screen keeps while it is open, built by [rememberExportState]. Each field is remembered on its own, as
 * saveable or not as it has to be, rather than the holder being remembered whole, which could not be saved field by
 * field: the page and how it is zoomed outlive a rotation, while the options, the source and the attempt are read
 * again.
 */
internal class ExportState(
    settings: MutableState<PrintSettings>,
    pickedFormat: MutableState<PrintSettings.Format?>,
    source: MutableState<PrintSource?>,
    failed: MutableState<Boolean>,
    attempt: MutableIntState,
    page: MutableIntState,
    pageView: MutableState<PageView>,
    layoutFailed: MutableState<Boolean>,
    leftOut: MutableState<Set<ChordProExtra>>,
    player: MutableState<PrintPlayer>,
    analysedPlayer: MutableState<PrintPlayer>,
) {
    /** The options the preview is laid out with, ahead of the saved preferences until those catch up. */
    var settings by settings

    /**
     * The format picked on this screen, null until one is: saved, since an opening on a format of its own
     * ([DialogType.Export.format]) would otherwise put a rotated screen back on that one, see [openingSettingsOf].
     */
    var pickedFormat by pickedFormat

    /** The snapshot of what is exported, null until it has been read, and with what only the PDF prints once that is on, see [readSource]. */
    var source by source

    /** Whether reading [source] failed, which the screen offers to try again. */
    var failed by failed

    /** Counts the tries of Retry, which both the read of the source and the layout are keyed by. */
    var attempt by attempt

    /** The page of the preview that is open. */
    var page by page

    /** How that page is zoomed and panned, which the preview's pane outlives being laid out again in another place. */
    var pageView by pageView

    /** Whether the last layout failed, which the screen offers to try again the way a failed read is. */
    var layoutFailed by layoutFailed

    /**
     * What the library's own files are exported without. Chosen for this opening alone and never stored: a file missing
     * something is to be asked for each time, not found out about once the songs are read back.
     */
    var leftOut by leftOut

    /** Who the PDF is for. */
    var player by player

    /** The [player] that [source] was analysed for, behind it while the songs are read again for another. */
    var analysedPlayer by analysedPlayer

    /** [source] as the library's own files write it, without [leftOut]. */
    val filesSource get() = source?.without(leftOut)
}

/**
 * The state of the export screen of [dialog]. The [stored] options may change under it, another device's arriving through
 * sync, and an option set on the screen writes them all: what is stored is taken in, all but the format this opening is on,
 * unless something set here is still on its way there ([pendingSettings]).
 */
@Composable
internal fun rememberExportState(
    dialog: DialogType.Export,
    stored: PrintSettings,
    pendingSettings: () -> PrintSettings?,
    initialSettings: (pickedFormat: PrintSettings.Format?) -> PrintSettings,
): ExportState {
    val pickedFormat = rememberSaveable(dialog, stateSaver = FORMAT_SAVER) { mutableStateOf<PrintSettings.Format?>(null) }
    val player = rememberPrintPlayer(dialog)
    val state = ExportState(
        settings = remember(dialog) { mutableStateOf(initialSettings(pickedFormat.value)) },
        pickedFormat = pickedFormat,
        source = remember(dialog) { mutableStateOf<PrintSource?>(null) },
        failed = remember(dialog) { mutableStateOf(false) },
        attempt = remember(dialog) { mutableIntStateOf(0) },
        page = rememberSaveable(dialog) { mutableIntStateOf(0) },
        pageView = rememberSaveable(dialog, stateSaver = PAGE_VIEW_SAVER) { mutableStateOf(PageView()) },
        layoutFailed = remember { mutableStateOf(false) },
        leftOut = rememberLeftOutExtras(dialog),
        player = player,
        analysedPlayer = remember(dialog) { mutableStateOf(player.value) },
    )
    LaunchedEffect(stored) {
        if (pendingSettings() == null) state.settings = stored.copy(format = state.settings.format)
    }
    return state
}

/**
 * A laid out document together with what it was laid out from, which is what tells a document that stands in for the
 * next one while that is laid out from one that may be exported. [generation] tells one document from the next without
 * comparing them, which would walk every text on every page.
 */
internal class LaidOutDocument(
    val document: PrintDocument,
    val source: PrintSource,
    val settings: PrintSettings,
    val labels: PrintLabels,
    val renderer: PrintRenderer,
    val generation: Int,
) {
    /**
     * Whether laying out again would change nothing. The source is compared by identity, since it is remembered and an
     * equality check would walk every song in it, and so is the renderer, a new one standing for new fonts: one that came
     * after the layout changes the widths it was measured by.
     */
    fun isLaidOutFrom(source: PrintSource?, settings: PrintSettings, labels: PrintLabels, renderer: PrintRenderer) =
        this.source === source && this.settings == settings && this.labels == labels && this.renderer === renderer
}

/** The format named by a saved export sheet, or null where it was removed or the saved value is damaged. */
internal fun printFormatNamed(name: String) = PrintSettings.Format.entries.firstOrNull { it.name == name }

/** The format picked on the screen by its name, with null (none picked yet) saved as nothing at all. */
private val FORMAT_SAVER = Saver<PrintSettings.Format?, String>(save = { it?.name }, restore = ::printFormatNamed)
