/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_notation_message
import com.pandulapeter.campfire.presentation.resources.onboarding_notation_title
import com.pandulapeter.campfire.presentation.resources.settings_chord_backgrounds
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.presentation.ui.chords.label
import com.pandulapeter.campfire.presentation.ui.components.ChoiceCard

/**
 * "How should chords look?": whether they are among the words, whether they are on a background, and the notations of the
 * settings screen's list as cards named and nothing more, under a few lines of a song redrawn with each pick ([look]),
 * which is what tells them apart to somebody who has only ever read one: the examples and the explanations are left to
 * Settings. The switches come first, next to the lines, since every reader has a taste in them and few need another
 * notation. Only asked with the chords on: it is how they are shown, and the files are always written in the standard
 * notation whatever is picked. The song is spelled with the accidentals Settings has, as every song page is, which the
 * onboarding does not ask about.
 */
@Composable
internal fun NotationStep(
    modifier: Modifier = Modifier,
    markModifier: Modifier,
    look: OnboardingChordLook,
    isCompact: Boolean,
    onNotationSelected: (UserPreferences.Notation) -> Unit,
    onChordsInlineChange: (Boolean) -> Unit,
    onChordBackgroundsShownChange: (Boolean) -> Unit,
) = OnboardingPage(
    modifier = modifier,
    markModifier = markModifier,
    title = stringResource(Res.string.onboarding_notation_title),
    message = stringResource(Res.string.onboarding_notation_message),
    isCompact = isCompact,
) {
    OnboardingSongPreview(look = look)
    val notations = UserPreferences.Notation.entries.map { it to it.label }
    // Two columns where they fit, since so many cards with a name each would otherwise make the longest page of the
    // onboarding out of the shortest answers.
    BoxWithConstraints {
        val columns = if (maxWidth >= NOTATION_TWO_COLUMN_WIDTH) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(QUESTION_GAP)) {
            OnboardingChoiceGrid(
                columns = columns,
                count = 2,
            ) { index, itemModifier ->
                if (index == 0) {
                    ChoiceCard(
                        modifier = itemModifier,
                        title = stringResource(Res.string.settings_show_chords_inline),
                        isSelected = look.areChordsInline,
                        role = Role.Checkbox,
                        onClick = { onChordsInlineChange(!look.areChordsInline) },
                    )
                } else {
                    ChoiceCard(
                        modifier = itemModifier,
                        title = stringResource(Res.string.settings_chord_backgrounds),
                        isSelected = look.areChordBackgroundsShown,
                        role = Role.Checkbox,
                        onClick = { onChordBackgroundsShownChange(!look.areChordBackgroundsShown) },
                    )
                }
            }
            OnboardingChoiceGrid(
                modifier = Modifier.selectableGroup(),
                columns = columns,
                count = notations.size,
            ) { index, itemModifier ->
                val (notation, title) = notations[index]
                ChoiceCard(
                    modifier = itemModifier,
                    title = stringResource(title),
                    isSelected = notation == look.notation,
                    role = Role.RadioButton,
                    onClick = { onNotationSelected(notation) },
                )
            }
        }
    }
}

/** The least width the answers are laid out in two columns at: "Nashville numbers" on one line in each. */
private val NOTATION_TWO_COLUMN_WIDTH = 480.dp

/** The room between the switches and the notations, more than between two cards, so that they read as two questions. */
private val QUESTION_GAP = 20.dp
