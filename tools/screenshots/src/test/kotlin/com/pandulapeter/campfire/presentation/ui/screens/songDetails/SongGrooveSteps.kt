/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.groove_starting_point
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.edit_groove
import com.pandulapeter.campfire.presentation.resources.rename_groove
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.tap

/**
 * From a section's open grooves sheet, a new groove started from the starting point [startingPoint] (New groove, then
 * the start-from picker), the name it is offered kept, and its groove sheet closed once it is up, which writes it into
 * the song as the section's.
 */
internal fun AppTestScope.startGrooveFrom(startingPoint: String) {
    openNewGrooveSheetFrom(startingPoint)
    tap(hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog()))
}

/** As [startGrooveFrom], the groove sheet left open once it is up alone. */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.openNewGrooveSheetFrom(startingPoint: String) {
    tap(hasText(string(Res.string.backing_new_groove)) and hasClickAction() and hasAnyAncestor(isDialog()))
    val row = hasText(startingPoint) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(row).fetchSemanticsNodes().isNotEmpty() }
    onNode(row).performScrollTo()
    tap(row)
    // The new groove asks for its name at once, the one offered kept by Done.
    val done = hasText(string(Res.string.done)) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(done).fetchSemanticsNodes().isNotEmpty() }
    tap(done)
    // The groove sheet is up once its Starting point pill is, and alone once the picker and the name sheet have slid away.
    val close = hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodes(hasText(string(Res.string.groove_starting_point)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() &&
            onAllNodes(close).fetchSemanticsNodes().size == 1
    }
}

/**
 * From the song's screen, the groove [from] a section plays opened through its grooves sheet's pencil, renamed [to]
 * through the groove sheet's title, and the sheet closed, which writes the rename into the song.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.renameGroove(from: String, to: String) {
    openGrooveSheet(from)
    renameInGrooveSheet(to)
    tap(hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog()))
}

/** From the song's screen, the groove sheet of the groove [groove] a section plays, opened through its grooves sheet's pencil. */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.openGrooveSheet(groove: String) {
    val chip = hasContentDescription(text(Res.string.song_details_backing_groove, groove)) and hasClickAction()
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(chip).fetchSemanticsNodes().isNotEmpty() }
    onAllNodes(chip)[0].performClick()
    val pencil = hasContentDescription(string(Res.string.edit_groove)) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pencil).fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.Disabled) == null } }
    tap(pencil)
}

/** The open groove sheet's rename sheet, opened through its title, its field up. */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.openGrooveRenaming() {
    val title = hasContentDescription(string(Res.string.rename_groove)) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(title).fetchSemanticsNodes().isNotEmpty() }
    tap(title)
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
}

/** The groove of the open groove sheet renamed [to] through its title, the sheet left open and alone again. */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.renameInGrooveSheet(to: String) {
    openGrooveRenaming()
    onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement(to)
    tap(hasText(string(Res.string.done)) and hasClickAction() and hasAnyAncestor(isDialog()))
    // The groove sheet is alone again, titled by the new name, once the name sheet has slid away.
    val close = hasContentDescription(string(Res.string.close)) and hasClickAction() and hasAnyAncestor(isDialog())
    waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        onAllNodes(hasText(to) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() && onAllNodes(close).fetchSemanticsNodes().size == 1
    }
}

private const val TIMEOUT_MILLIS = 10_000L
