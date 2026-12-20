/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api

import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The click: one per app, owned by the app rather than by the screen that started it, so that it carries on while the
 * user moves around, locks the phone or (on Android) lets the activity go.
 *
 * An implementation places every click by its position in the output's sample stream, never by a timer, so the tempo
 * is exactly as steady as the sound card's clock. Where no output can be opened it keeps the same clock running
 * silently against the monotonic time source and says so in [MetronomePlayback.Playing.audioIssue], so that the
 * visual beat has one source either way.
 *
 * Every function may be called from any thread, returns at once and never throws: a start that cannot happen ends in
 * [MetronomePlayback.Stopped] with the reason, rather than in an exception. [playback] therefore lags behind the calls
 * made: a caller choosing its next call by it waits for [settled] first.
 */
public interface Metronome : HeldPause {

    /**
     * Whether the click plays, with what and on whose behalf. [MetronomePlayback.Stopped.reason] says why a click
     * ended (or did not start) on its own - focus taken by another app, a call, headphones pulled - and is null after
     * [stop].
     */
    public val playback: StateFlow<MetronomePlayback>

    /**
     * One item per click, emitted when that click is heard rather than when it is rendered: the output's reported
     * playback position (latency included where the platform reports it) decides, so a flash driven by this flow
     * agrees with the ear. Carries the subdivisions too, flagged as such. No replay: a collector that starts late has
     * missed the beats before it.
     */
    public val beats: SharedFlow<MetronomeBeat>

    /**
     * How many accompaniments played once (`Accompaniment.isPlayedOnce`) have been heard reaching their end since the
     * engine was made. It is counted on as the end is heard, before [playback] and [beats] show anything of it (the click
     * stopped, or its pattern without the accompaniment and the click of the bar line after it), so that a reader woken
     * by either sees it already and can tell an end of the song from a stop.
     */
    public val accompanimentEnds: StateFlow<Int>

    /**
     * Returns once every call made before it has taken effect, so that [playback] read then answers for all of them: a
     * start whose output is still opening shows as playing, a stop as stopped. Never throws, and does nothing else.
     */
    public suspend fun settled()

    /** Starts the click with [pattern] on its first beat. Starting while it already plays is [update] from the next bar. */
    public fun start(pattern: MetronomePattern)

    /**
     * Replaces the pattern of a playing click; ignored when it is stopped. What decides the timing - the tempo, the
     * time signature and the subdivision - changes on the next beat, or, with [fromNextBar], once the bar being played
     * has ended, its first click beat one of a new count of bars (another song, another stretch of one); the sound, the
     * volume and the accents change from the next click either way. A change from the next bar stays one: an update
     * without it that arrives before that bar has ended waits with it.
     */
    public fun update(pattern: MetronomePattern, fromNextBar: Boolean)

    /**
     * Plays the one click [sound] makes at [level], for choosing a sound while the click is stopped. A playing click
     * ignores it, since the sound picked reaches it from the next click with [update], and a preview mixed in as well
     * would be heard as a beat played twice. Changes nothing about [playback].
     */
    public fun preview(sound: MetronomeSound, level: BeatLevel)

    /**
     * Stops the click at once, dropping whatever was queued for the output rather than letting it play out. A phrase
     * sounding meanwhile ([play]) plays on to its end on the same output, which only the click's clicks leave.
     */
    public fun stop()

    /**
     * Stops the click as [stop] does, for Pause pressed on headphones, the lock screen, or the notification, leaving
     * `Stopped(PAUSED_REMOTELY)` where it played, so that a caller can keep its place; nothing where it is stopped.
     */
    public fun pause()

    /**
     * What [play] is sounding, and which of its hits has been heard: released as [beats] are, when the output's playback
     * position passes them, never when they are scheduled. It stops as the last hit is heard, before that rings out.
     */
    public val phrase: StateFlow<PhrasePlayback>

    /**
     * Plays [hits] once, at [referencePitch] (A4 in Hz), on the click's clock: mixed into a playing click's stream, else
     * through the output opened as [preview] opens it (taking the audio for a moment, and held open briefly after the
     * last hit has rung out). A phrase still sounding fades out under the new one. Changes nothing about [playback]; a
     * click started meanwhile takes the output from the phrase, which then ends.
     *
     * The hits are rendered whole as they are asked for, so a phrase is meant to be seconds long, not a song.
     *
     * @param cueLeadMillis How long before a hit is heard [PhrasePlayback.Playing.cuedHit] reaches it, for a highlight
     *   that takes that long to travel to its note and should arrive as the note sounds.
     */
    public fun play(hits: List<PhraseHit>, referencePitch: Int, cueLeadMillis: Int = 0)

    /**
     * Fades out a phrase that is sounding, from the next frame the output has not been handed yet: one with hits still to
     * strike, or one ringing out after its last, which [phrase] already shows as stopped. Does nothing once it is silent.
     */
    public fun stopPhrase()

    /**
     * Whether a screen from which a click can be started is showing. Only the web uses it: a page may only start its
     * audio inside a user gesture, so the output listens for presses while this is true and leaves the audio device
     * alone otherwise. Elsewhere it does nothing.
     */
    public fun setStartable(isStartable: Boolean)
}
