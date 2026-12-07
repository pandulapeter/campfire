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
 * What a phrase played once is doing, beside the click and apart from it: [Playing] while any of its hits is still to be
 * struck, [Stopped] once the last one is heard, while it rings on by itself (which `Metronome.stopPhrase` still fades out).
 */
public sealed interface PhrasePlayback {

    /**
     * Not a data class: every ending is an event of its own, so that a second refusal reaches a collector of the state
     * as the first did, rather than being taken for the same value and dropped.
     *
     * @param reason Why the phrase ended (or did not start) on its own, the click's reasons; null once its last hit has
     *   been heard or it was stopped on purpose.
     */
    public class Stopped(public val reason: MetronomeStopReason? = null) : PhrasePlayback {
        override fun toString(): String = "Stopped($reason)"
    }

    /**
     * @param cuedHit The index of the last of the phrase's hits whose cue has reached the ear: a hit is cued its play's
     *   cue lead before it is heard, so that what shows it can arrive as it sounds. -1 before the first.
     */
    public data class Playing(val cuedHit: Int = -1) : PhrasePlayback
}
