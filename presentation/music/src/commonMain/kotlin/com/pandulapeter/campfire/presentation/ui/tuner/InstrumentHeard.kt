/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tuner

import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning

/**
 * Whether the instrument picked changes what the tuner shows, and so whether its pill is enabled: Chromatic reads every
 * note whatever is picked. An instrument without strings hides the choice of [mode], and a microphone not allowed disables
 * it ([isModeEnabled]), so neither ever leaves the pill dimmed with no way back.
 */
fun isInstrumentHeard(mode: TunerSettings.Mode, instrumentTuning: InstrumentTuning?, isModeEnabled: Boolean) =
    mode == TunerSettings.Mode.STRINGS || instrumentTuning == null || !isModeEnabled
