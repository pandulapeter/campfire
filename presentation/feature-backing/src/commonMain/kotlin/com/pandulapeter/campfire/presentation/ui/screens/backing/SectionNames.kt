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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_intro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_outro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_pre_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_solo
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse

/**
 * The names offered for a section, in the order a song runs: the editor's section names, in the reader's language,
 * since a label is the player's own words, written into the file as any typed label would be.
 */
@Composable
internal fun sectionNameChoices() = listOf(
    stringResource(Res.string.song_editor_section_intro),
    stringResource(Res.string.song_editor_section_verse),
    stringResource(Res.string.song_editor_section_pre_chorus),
    stringResource(Res.string.song_editor_section_chorus),
    stringResource(Res.string.song_editor_section_bridge),
    stringResource(Res.string.song_editor_section_solo),
    stringResource(Res.string.song_editor_section_outro),
)

/** What a section is called on screen: its label, or its number among the sections where it has none. */
@Composable
internal fun sectionTitleOf(section: GridSection, index: Int) = section.label ?: stringResource(Res.string.backing_section_untitled, index + 1)
