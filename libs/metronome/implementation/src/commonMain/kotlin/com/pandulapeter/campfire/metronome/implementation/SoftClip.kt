/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import kotlin.math.abs
import kotlin.math.atanh
import kotlin.math.tanh
import kotlin.math.withSign

/**
 * The mix's soft knee: a sample passes unchanged up to [KNEE], and above it bends towards full scale, reaching it only
 * asymptotically, where a hard clip would flatten the peaks of a dense backing's accented beats into crackle. Memoryless,
 * so the mix is the same however it is chunked, and its slope never above 1, so it adds no step to a fade. The web
 * shapes its output by the same curve ([webCurve]).
 */
internal object SoftClip {

    const val KNEE = 0.8f

    /** The points of the web's `WaveShaperNode` curve, which spans -2 to 2. */
    const val WEB_CURVE_POINTS = 4_097
    const val WEB_CURVE_SPAN = 2f

    fun of(sample: Float): Float {
        val magnitude = abs(sample)
        if (magnitude <= KNEE) return sample
        return (KNEE + (1 - KNEE) * tanh((magnitude - KNEE) / (1 - KNEE))).withSign(sample)
    }

    /** The sample [of] shapes into [shaped], which is below 1 in magnitude. */
    fun inverseOf(shaped: Float): Float {
        val magnitude = abs(shaped)
        if (magnitude <= KNEE) return shaped
        return (KNEE + (1 - KNEE) * atanh((magnitude - KNEE) / (1 - KNEE))).withSign(shaped)
    }

    fun webCurve() = FloatArray(WEB_CURVE_POINTS) { of(-WEB_CURVE_SPAN + 2 * WEB_CURVE_SPAN * it / (WEB_CURVE_POINTS - 1)) }
}
