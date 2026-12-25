/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.drawnLineHeight

/**
 * Above and below a section's name, and so, with the name's own line, the whole of a header pill's height — which is
 * what the controls of the song's own first section are drawn at (see [songControlHeight]).
 */
val HEADER_VERTICAL_PADDING = 6.dp

/**
 * How tall those same controls are drawn in a song's own first section, where they stand among its sections: exactly a
 * section's header pill, which is built the other way round from a bar's button — the [titleStyle] of its name grows
 * with the song while the padding around it stays as it is (`SectionHeaderPill`). Scaling a whole
 * 40dp pill instead left the four controls towering over the page they are part of at a large text size.
 */
@Composable
fun songControlHeight(titleStyle: TextStyle) = with(LocalDensity.current) { drawnLineHeight(titleStyle) } +
    HEADER_VERTICAL_PADDING * 2
