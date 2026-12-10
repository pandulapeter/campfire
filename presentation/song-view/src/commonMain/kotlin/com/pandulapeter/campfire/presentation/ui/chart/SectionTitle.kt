/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled

/**
 * What a section is called on screen: its label, else the name of the song section holding it ([gridTitles], by
 * environment, [gridTitlesOf]; empty for a draft, whose grids stand in no song section), else its number among the
 * sections.
 */
@Composable
fun sectionTitleOf(section: GridSection, index: Int, gridTitles: Map<Int, String>) =
    section.label ?: gridTitles[section.environment] ?: stringResource(Res.string.backing_section_untitled, index + 1)
