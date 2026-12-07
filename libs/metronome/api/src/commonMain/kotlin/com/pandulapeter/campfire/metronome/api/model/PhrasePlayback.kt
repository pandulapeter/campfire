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

/** What a phrase played once is doing, beside the click and apart from it. */
public sealed interface PhrasePlayback {

    /**
     * @param reason Why the phrase ended (or did not start) on its own, the click's reasons; null once it has played out
     *   or was stopped on purpose.
     */
    public data class Stopped(val reason: MetronomeStopReason? = null) : PhrasePlayback

    /**
     * @param cuedHit The index of the last of the phrase's hits whose cue has reached the ear: a hit is cued its play's
     *   cue lead before it is heard, so that what shows it can arrive as it sounds. -1 before the first.
     */
    public data class Playing(val cuedHit: Int = -1) : PhrasePlayback
}
