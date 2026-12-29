/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_audience_screen
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.resources.ic_palette
import com.pandulapeter.campfire.presentation.resources.ic_songs
import com.pandulapeter.campfire.presentation.ui.chords.ChordsIcon
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIcon
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.ui.dialogs.PreferencesPage

/**
 * The icon of the screen a page is about, the one its navigation item has; General, mostly the looks, has the palette, as
 * onboarding's look step does, since the gear is Settings itself.
 */
@Composable
fun PreferencesPageIcon(
    page: PreferencesPage,
    isKeyboard: Boolean,
) = when (page) {
    PreferencesPage.GENERAL -> Icon(painter = painterResource(Res.drawable.ic_palette), contentDescription = null)
    PreferencesPage.SONG -> Icon(painter = painterResource(Res.drawable.ic_songs), contentDescription = null)
    PreferencesPage.CHORDS -> ChordsIcon(isKeyboard = isKeyboard)
    // At rest: a page button is no click to follow.
    PreferencesPage.METRONOME -> MetronomeIcon(
        beat = remember { MetronomeIconBeat(swingState = Animatable(0f), pulseState = Animatable(0f)) },
        contentDescription = null,
    )
    PreferencesPage.BACKING -> Icon(painter = painterResource(Res.drawable.ic_backing), contentDescription = null)
    PreferencesPage.AUDIENCE -> Icon(painter = painterResource(Res.drawable.ic_audience_screen), contentDescription = null)
}
