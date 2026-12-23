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

import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.presentation.ui.print.PrintSource

/**
 * The Include drawings switch of the Link format: [isOffered] where there is anything to choose, [isIncluded] what it
 * shows, and [isEnabled] while it can be changed.
 */
internal class LinkDrawings(
    val isOffered: Boolean,
    val isIncluded: Boolean,
    val isEnabled: Boolean,
    val onIncluded: (Boolean) -> Unit,
)

/**
 * Whether anything is drawn on a song of [source], as its file has it. The Drawings switch in Settings does not matter
 * here: it hides the strokes from this reader, while the file, and so the link, carries them all the same.
 */
internal fun hasDrawings(source: PrintSource) = source.songs.any { song -> song.text?.let(ChordProLyricMarks::hasMarks) == true }

/** Whether a PDF of [source] has drawings to leave out, which it never has with the Drawings switch off: that prints none. */
internal fun offersPrintedDrawings(source: PrintSource) = source.areDrawingsShown && hasDrawings(source)

/**
 * What the switch shows in [state]: what is being changed to ([changingTo]), else what the share says, which is what its
 * link gives. Before there is a share it is what was [picked] on this screen, else what the share lost with its copy
 * ([lostChoice]) said, and included where there was none.
 */
internal fun areDrawingsIncluded(state: LinkExportState, changingTo: Boolean?, picked: Boolean?, lostChoice: Boolean?) = when (state) {
    is LinkExportState.Shared -> changingTo ?: state.share.includesDrawings
    else -> picked ?: lostChoice ?: true
}

/** Whether the switch can be changed in [state], which it cannot while the link it speaks of is being made, changed, or stopped. */
internal fun canChangeDrawings(state: LinkExportState, isChanging: Boolean) = when (state) {
    LinkExportState.NotShared, LinkExportState.CopyMissing, is LinkExportState.Failed -> true
    is LinkExportState.Shared -> !isChanging
    else -> false
}
