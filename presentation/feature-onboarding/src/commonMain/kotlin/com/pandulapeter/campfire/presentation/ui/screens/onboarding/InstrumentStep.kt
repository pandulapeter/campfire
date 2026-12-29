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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.onboarding_instrument_message
import com.pandulapeter.campfire.presentation.resources.onboarding_instrument_strings
import com.pandulapeter.campfire.presentation.resources.onboarding_instrument_title
import com.pandulapeter.campfire.presentation.resources.onboarding_only_sing
import com.pandulapeter.campfire.presentation.resources.onboarding_only_sing_description
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.instrument.InstrumentPill
import com.pandulapeter.campfire.presentation.ui.instrument.model.tuningStringsLabel
import com.pandulapeter.campfire.presentation.ui.state.SingerTools
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning

/**
 * "What do you play?", the one instrument the chord diagrams and the tuner are set up for ([UserPreferences.instrument])
 * and its tuning, picked through the same pill and sheets the song details screen, the Tuner, the Chords, and the
 * Scales tabs offer, so that the onboarding teaches the control the player will meet again rather than one of its own.
 * The pill shows what the app is set to now, a fresh installation's six-string guitar included.
 *
 * Under them the answer is shown on what it changes: a few chords drawn for it in [chordTuning], where it has diagrams,
 * and the open strings the tuner will listen for, where it has a tuning, crossfading as either is picked again.
 *
 * Whoever only sings says so above them ([isOnlySinging]): that is the chords switched off, no preference of its own and
 * no instrument of the list, which the tools pick from too. The instrument then makes way for the tools a singer may not
 * need ([SingerToolsChoice]). Both are always laid out, one over the other: the page is centered by its height, so the
 * switch would otherwise move from under the finger that flips it.
 */
@Composable
internal fun InstrumentStep(
    modifier: Modifier = Modifier,
    markModifier: Modifier,
    instrument: UserPreferences.Instrument,
    tuning: InstrumentTuning?,
    chordTuning: ChordTuning?,
    notation: ChordNotation,
    isOnlySinging: Boolean,
    singerTools: SingerTools,
    isCompact: Boolean,
    onInstrumentClicked: () -> Unit,
    onTuningClicked: () -> Unit,
    onOnlySingingChanged: (Boolean) -> Unit,
    onMetronomeChanged: (Boolean) -> Unit,
    onTunerChanged: (Boolean) -> Unit,
    onScalesChanged: (Boolean) -> Unit,
) = OnboardingPage(
    modifier = modifier,
    markModifier = markModifier,
    title = stringResource(Res.string.onboarding_instrument_title),
    message = stringResource(Res.string.onboarding_instrument_message),
    isCompact = isCompact,
) {
    SwitchListItem(
        title = stringResource(Res.string.onboarding_only_sing),
        description = stringResource(Res.string.onboarding_only_sing_description),
        isChecked = isOnlySinging,
        onCheckedChange = onOnlySingingChanged,
    )
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().shownWhen(!isOnlySinging),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                InstrumentPill(
                    instrument = instrument,
                    tuning = tuning,
                    notation = notation,
                    isEnabled = !isOnlySinging,
                    onInstrumentClicked = onInstrumentClicked,
                    onTuningClicked = onTuningClicked,
                )
            }
            InstrumentPreview(
                chordTuning = chordTuning,
                tuning = tuning,
                notation = notation,
            )
        }
        SingerToolsChoice(
            modifier = Modifier.shownWhen(isOnlySinging),
            tools = singerTools,
            isEnabled = isOnlySinging,
            onMetronomeChanged = onMetronomeChanged,
            onTunerChanged = onTunerChanged,
            onScalesChanged = onScalesChanged,
        )
    }
}

/**
 * Fades what it is on in and out, over whatever else is in its place, whose height it keeps while it is out. Once out it is
 * measured but not placed: a control that is invisible and even disabled still takes the touches meant for what is under it.
 */
@Composable
private fun Modifier.shownWhen(isShown: Boolean): Modifier {
    val alpha = animateFloatAsState(if (isShown) 1f else 0f)
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (isShown || alpha.value > 0f) placeable.placeWithLayer(x = 0, y = 0, zIndex = if (isShown) 1f else 0f) { this.alpha = alpha.value }
        }
    }.then(if (isShown) Modifier else Modifier.clearAndSetSemantics {})
}

/**
 * The chords and the open strings under the pill, as wide as the page whatever it holds, so that a change only animates
 * its height.
 */
@Composable
private fun InstrumentPreview(
    chordTuning: ChordTuning?,
    tuning: InstrumentTuning?,
    notation: ChordNotation,
) = AnimatedContent(
    modifier = Modifier.fillMaxWidth(),
    targetState = InstrumentPreviewState(chordTuning = chordTuning, tuning = tuning),
    transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
    contentAlignment = Alignment.TopCenter,
) { state ->
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.chordTuning?.let { OnboardingChordPreview(tuning = it) }
        state.tuning?.let {
            Text(
                text = stringResource(Res.string.onboarding_instrument_strings, tuningStringsLabel(it, notation)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private data class InstrumentPreviewState(
    val chordTuning: ChordTuning?,
    val tuning: InstrumentTuning?,
)
