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
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_info_attachments
import com.pandulapeter.campfire.presentation.resources.song_details_info_languages
import com.pandulapeter.campfire.presentation.resources.song_details_info_links
import com.pandulapeter.campfire.presentation.resources.song_details_info_tags
import com.pandulapeter.campfire.screenshots.AppTestScope

/**
 * Scrolls the editor's Visual pane past the song's card at its head (the preview's), so that the song's parts stand
 * where a test presses them in a window as short as the tests'. The card ends with its last titled tile.
 */
internal fun AppTestScope.scrollPastSongCard() {
    val titles = listOf(
        Res.string.song_details_info_tags,
        Res.string.song_details_info_languages,
        Res.string.song_details_info_links,
        Res.string.song_details_info_attachments,
    ).map { string(it) }
    repeat(MAX_SCROLLS) {
        val panes = onAllNodes(hasScrollAction() and hasAnyDescendant(hasText(titles[0], substring = true)))
        val pane = panes.fetchSemanticsNodes().lastOrNull() ?: return
        val bottom = titles.flatMap { title -> onAllNodes(hasText(title, substring = true)).fetchSemanticsNodes() }
            .map { it.boundsInRoot }
            .filter { it.height > 0f }
            .maxOfOrNull { it.bottom } ?: return
        val by = bottom - pane.boundsInRoot.top
        if (by <= 1f) return
        panes.onLast().performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, by) }
        waitForIdle()
    }
}

/** A card taller than the window is scrolled past a window at a time. */
private const val MAX_SCROLLS = 4
