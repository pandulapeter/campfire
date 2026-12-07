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

/**
 * A moment of a phrase the stream has handed to the output, for the engine to release once the output has played it:
 * the hit at [index] of the phrase [phraseId] struck at [frame], or, with [index] [LAST_STRUCK], the frame its last hit is
 * struck, and with [END] the frame its last sound ends.
 */
internal data class HitEvent(
    val phraseId: Int,
    val index: Int,
    val frame: Long,
) {
    companion object {
        const val END = -1
        const val LAST_STRUCK = -2
    }
}
