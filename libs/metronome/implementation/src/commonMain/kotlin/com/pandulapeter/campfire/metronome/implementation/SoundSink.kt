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

import com.pandulapeter.campfire.metronome.api.model.MetronomeSound

/**
 * Where [ClickStream.schedule] hands what is due: the mixer for an output fed PCM, the audio clock for the web, nothing
 * for the silent output. Only the clicks are a must; an output that plays no phrase or accompaniment ignores the rest.
 */
internal fun interface SoundSink {

    fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float)

    /** A phrase's hits, each due at [frame] plus its own offset. */
    fun hits(frame: Long, hits: List<RenderedHit>) = Unit

    /** Fades out every hit handed over so far, from the earliest moment the sink can. */
    fun fadeOutHits() = Unit

    /**
     * Every sound an accompaniment may still play, handed over before the first hit of a loop coming in, for an output
     * that copies each sound once before it is due rather than as its first hit is, and lets go of any other it copied
     * (a hit already started keeps its own).
     */
    fun prepare(sounds: Collection<RenderedSound>) = Unit

    /**
     * An accompaniment's hit due at [frame], its [RenderedSound.samples] damped over [RenderedSound.releaseFrames] from
     * [dampFrames] after it and its [RenderedSound.reverb] dying away from there as [Reverb.dampingCurve] does; played as
     * rendered where [dampFrames] is null.
     */
    fun accompaniment(frame: Long, sound: RenderedSound, gain: Float, dampFrames: Int?) = Unit

    /**
     * Ends the accompaniment at [frame], or the earliest moment the sink can if that is later: hits not started by then are
     * dropped, and those that sound ring out, each damped from there as from its own end.
     */
    fun ringOutAccompaniment(frame: Long) = Unit

    /**
     * Fades out everything handed over so far from [frame], or the earliest moment the sink can if that is later, and
     * answers the frame from which nothing more is heard: the output closes only once that frame has been heard.
     */
    fun fadeOutAll(frame: Long): Long = frame

    /**
     * Ends everything handed over so far from [frame], or the earliest moment the sink can if that is later, as a band
     * stops: what has not started is dropped, the accompaniment rings out, and the whole is brought down over
     * [limitFrames] besides. Answers the frame from which nothing more is heard, as [fadeOutAll] does, which may follow it
     * to end the ringing sooner.
     */
    fun ringOutAll(frame: Long, limitFrames: Int): Long = frame
}
