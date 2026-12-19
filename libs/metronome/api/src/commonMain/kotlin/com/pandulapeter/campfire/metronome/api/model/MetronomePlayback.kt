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

/** What the click is doing. */
public sealed interface MetronomePlayback {

    /**
     * Not a data class: every stop is an event of its own, so that a second refusal reaches a collector of the state as
     * the first did, rather than being taken for the same value and dropped.
     *
     * @param reason Why the click stopped (or never started) on its own; null when it was stopped on purpose.
     */
    public class Stopped(public val reason: MetronomeStopReason? = null) : MetronomePlayback {
        override fun toString(): String = "Stopped($reason)"
    }

    /**
     * @param pattern What is heard: its tempo, time signature and subdivision are those of the clicks reaching the ear.
     * @param audioIssue Set where nothing can be heard although the click runs, the beats included: no output could
     *   be opened, or the browser has not let the page start its audio yet.
     * @param pendingPattern What takes over once the bar being heard has ended (see [com.pandulapeter.campfire.metronome.api.Metronome.update]'s
     *   `fromNextBar`), becoming [pattern] with the first click of the next bar that reaches the ear; null when nothing
     *   waits. Its sound, volume and accents are already heard.
     */
    public data class Playing(
        val pattern: MetronomePattern,
        val audioIssue: MetronomeAudioIssue? = null,
        val pendingPattern: MetronomePattern? = null,
    ) : MetronomePlayback
}

/** Why a click ended other than by [com.pandulapeter.campfire.metronome.api.Metronome.stop]. */
public enum class MetronomeStopReason {

    /** The audio could not be taken (on a phone, usually a call in progress), so the click did not start. */
    AUDIO_REFUSED,

    /** Another app took the audio, or a call or an alarm interrupted it. */
    AUDIO_INTERRUPTED,

    /** The headphones or the speaker it was playing through went away. */
    OUTPUT_DISCONNECTED,

    /** The output stopped working while it played. */
    OUTPUT_FAILED,

    /**
     * Pause pressed on headphones, the lock screen, or the notification
     * ([com.pandulapeter.campfire.metronome.api.Metronome.pause]): asked for, so nothing to tell the user of.
     */
    PAUSED_REMOTELY,
}

/** Why a running click cannot be heard. */
public enum class MetronomeAudioIssue {

    /** There is no audio output to open, or it refused to open. */
    UNAVAILABLE,

    /** The browser keeps the page's audio suspended until the next tap or key press. */
    WAITING_FOR_GESTURE,
}
