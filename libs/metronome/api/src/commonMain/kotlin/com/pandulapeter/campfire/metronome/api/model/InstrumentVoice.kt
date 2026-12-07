/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

/**
 * An instrument the engine synthesizes, beside the click: what an [InstrumentHit] is played on. Nothing is sampled or
 * downloaded; each voice is computed, the same on every platform.
 */
public enum class InstrumentVoice {

    /** A plucked string: struck hard, ringing out, and damped where its hit ends. */
    GUITAR,
}
