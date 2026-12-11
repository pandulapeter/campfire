/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_track_select
import com.pandulapeter.campfire.presentation.resources.backing_track_settings
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.tap

/** The head of the track named [name]. */
internal fun AppTestScope.trackHead(name: String) = hasText(name) and isTrackHead()

/** A track's head, the node whose click selects its track or, once selected, opens the track's sheet. */
internal fun AppTestScope.isTrackHead(): SemanticsMatcher {
    val labels = setOf(string(Res.string.backing_track_select), string(Res.string.backing_track_settings))
    return SemanticsMatcher("a track's head") { node -> node.config.getOrNull(SemanticsActions.OnClick)?.label in labels }
}

/** Opens the sheet of the track named [name] as a finger does: its head tapped once to select it where it is not yet. */
internal fun AppTestScope.openTrackSheet(name: String) {
    val head = trackHead(name)
    onNode(head).performScrollTo()
    if (onNode(head).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.backing_track_select)) tap(head)
    tap(head)
}
