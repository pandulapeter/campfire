/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.panes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The editor's [panes]: the one shown ([visual] for the song edited as it is drawn), crossfading from one to another. */
@Composable
fun EditorPaneLayout(
    modifier: Modifier = Modifier,
    panes: EditorPanes,
    editor: @Composable (Modifier) -> Unit,
    preview: @Composable (Modifier) -> Unit,
    visual: @Composable (Modifier) -> Unit,
) = AnimatedContent(
    modifier = modifier,
    targetState = panes,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
) { shown ->
    when (shown) {
        EditorPanes.EDIT -> editor(Modifier.fillMaxSize())
        EditorPanes.PREVIEW -> preview(Modifier.fillMaxSize())
        EditorPanes.VISUAL -> visual(Modifier.fillMaxSize())
    }
}
