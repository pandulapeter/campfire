/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/**
 * The tools the onboarding asks somebody who only sings about, each a Features switch, on or off, and what the tuner reads
 * what it hears against, which is not asked: a voice has no strings.
 */
data class SingerTools(
    val isMetronomeEnabled: Boolean = true,
    val isTunerEnabled: Boolean = true,
    val tunerMode: TunerSettings.Mode = TunerSettings.Mode.STRINGS,
    val areScalesEnabled: Boolean = true,
)

val UserPreferences?.singerTools
    get() = if (this == null) SingerTools() else SingerTools(
        isMetronomeEnabled = isMetronomeEnabled,
        isTunerEnabled = isTunerEnabled,
        tunerMode = tunerSettings.mode,
        areScalesEnabled = areScalesEnabled,
    )

/**
 * The answer to the onboarding's "I only sing", which stands for the chord diagrams and the Chords tab too. A player is
 * not asked about the tools, so switching it off sets them to [playerTools], where those are known: one dropped while only
 * trying the switch would otherwise be missing with nothing on the page to say so. Null leaves the tools as they are.
 *
 * The tuner reads every note for a singer, and an instrument's strings again for a player whose choice is not known, as the
 * page tells them it will.
 */
internal fun UserPreferences.withOnlySinging(isOnlySinging: Boolean, playerTools: SingerTools?): UserPreferences {
    val tools = playerTools ?: singerTools.copy(
        tunerMode = if (isOnlySinging) TunerSettings.Mode.CHROMATIC else TunerSettings.Mode.STRINGS,
    )
    return copy(
        areChordsEnabled = !isOnlySinging,
        areChordDiagramsEnabled = !isOnlySinging,
        isChordLibraryEnabled = !isOnlySinging,
        isMetronomeEnabled = tools.isMetronomeEnabled,
        isTunerEnabled = tools.isTunerEnabled,
        tunerSettings = tunerSettings.copy(mode = tools.tunerMode),
        areScalesEnabled = tools.areScalesEnabled,
    )
}
