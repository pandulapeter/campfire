/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_development_note

/**
 * What stands above the Visual pane's song: while [hint] shows, one card, the development note its first paragraph and
 * the hint under it ([VisualHintCard]); once dismissed, the development note alone ([VisualDevelopmentNote]). Two cards
 * in a row took a phone's first screen from the song.
 */
@Composable
internal fun VisualPaneNotes(
    hint: VisualHint,
    modifier: Modifier = Modifier,
) = AnimatedContent(
    modifier = modifier,
    targetState = hint.isShown,
    transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
    label = "visualPaneNotes",
) { isHintShown ->
    if (isHintShown) {
        VisualHintCard(
            note = stringResource(Res.string.visual_development_note),
            onDismiss = hint.onDismissed,
        )
    } else {
        VisualDevelopmentNote()
    }
}
