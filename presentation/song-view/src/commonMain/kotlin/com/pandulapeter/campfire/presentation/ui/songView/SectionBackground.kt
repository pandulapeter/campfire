/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colour behind a section's lines: a chorus card's, or unspecified where the section stands on the page's surface.
 * What is drawn in the background's colour to cut a line (an engraved tablature's frets) reads it, or it would show as
 * a box on a card.
 */
internal val LocalSectionBackground = compositionLocalOf { Color.Unspecified }

/**
 * The fill of what a song raises off its page: a chorus's card and every section's header pill, one color so that a
 * folded chorus matches the folded sections around it. A step below the dock's `surfaceContainer`, which has no divider
 * or shadow and would run into a card scrolled against it.
 */
internal val sectionContainerColor: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
