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

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_above
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_above_background
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_message
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_title
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_within
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_within_background
import com.pandulapeter.campfire.presentation.ui.components.ChoiceCard

/**
 * "How should chords look?": the four ways a song's chords can be drawn, each card showing the same words in its own, so
 * that the page is one question with one answer rather than the two switches of Settings that make them up. Only asked with
 * the chords on. The chords are written as [look] says, whose notation is the next page's question.
 */
@Composable
internal fun ChordsStep(
    modifier: Modifier = Modifier,
    markModifier: Modifier,
    look: OnboardingChordLook,
    isCompact: Boolean,
    onLookSelected: (areChordsInline: Boolean, areChordBackgroundsShown: Boolean) -> Unit,
) = OnboardingPage(
    modifier = modifier,
    markModifier = markModifier,
    title = stringResource(Res.string.onboarding_chords_title),
    message = stringResource(Res.string.onboarding_chords_message),
    isCompact = isCompact,
) {
    BoxWithConstraints {
        OnboardingChoiceGrid(
            modifier = Modifier.selectableGroup(),
            columns = if (maxWidth >= CHORDS_TWO_COLUMN_WIDTH) 2 else 1,
            count = CHORD_LOOKS.size,
        ) { index, itemModifier ->
            val (title, isInline, isOnBackground) = CHORD_LOOKS[index]
            ChoiceCard(
                modifier = itemModifier,
                title = stringResource(title),
                picture = {
                    OnboardingSongPhrase(
                        modifier = Modifier.padding(bottom = 4.dp),
                        look = look.copy(areChordsInline = isInline, areChordBackgroundsShown = isOnBackground),
                    )
                },
                isSelected = look.areChordsInline == isInline && look.areChordBackgroundsShown == isOnBackground,
                role = Role.RadioButton,
                onClick = { onLookSelected(isInline, isOnBackground) },
            )
        }
    }
}

/** Each look's name, whether its chords are among the words, and whether they are on a background: a row of two for each place. */
private val CHORD_LOOKS = listOf(
    Triple(Res.string.onboarding_chords_above, false, false),
    Triple(Res.string.onboarding_chords_above_background, false, true),
    Triple(Res.string.onboarding_chords_within, true, false),
    Triple(Res.string.onboarding_chords_within_background, true, true),
)

/** The least width the answers are laid out in two columns at: the words of the preview on one line in each. */
private val CHORDS_TWO_COLUMN_WIDTH = 480.dp
