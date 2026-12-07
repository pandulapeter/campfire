/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.phrase

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import com.pandulapeter.campfire.presentation.ui.chords.chordPhraseOf
import com.pandulapeter.campfire.presentation.ui.scales.SCALE_NOTE_LEAD_MILLIS
import com.pandulapeter.campfire.presentation.ui.scales.scalePhraseOf
import com.pandulapeter.campfire.tuner.api.Pitch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the scale and chord sheets play, through the metronome engine as one-shot phrases of plucked notes at the tuner's
 * reference pitch: one at a time, starting either stopping the other. The one place their playing is started, stopped,
 * followed to its end, and logged. Nothing of it outlives its sheet: [stop] is called as the sheet closes or is covered
 * () and as the app goes out of sight.
 */
class PhrasePlayer(
    private val scope: CoroutineScope,
    private val metronome: Metronome,
    private val userPreferences: StateFlow<UserPreferences?>,
) {

    private enum class Kind { SCALE, CHORD }

    private var playing: Kind? = null

    /** Set until the engine has said the phrase asked for plays, so that the end of the one before is not taken for its own. */
    private var isAwaitingStart = false

    private val _playingScaleNote = MutableStateFlow<Int?>(null)

    /**
     * Which of the scale sheet's notes is about to sound, as an index into those [toggleScale] plays, or null between
     * runs: each comes [SCALE_NOTE_LEAD_MILLIS] before its note is heard, the time the sheet's circle takes to reach it.
     */
    val playingScaleNote = _playingScaleNote.asStateFlow()

    private val _isChordPlaying = MutableStateFlow(false)

    /** Whether a chord sheet's chord sounds, from [toggleChord] until it has rung out. */
    val isChordPlaying = _isChordPlaying.asStateFlow()

    /** Plays [notes] (MIDI note numbers) once up as a scale, or stops them where a scale is already playing. */
    fun toggleScale(notes: List<Int>) {
        if (playing == Kind.SCALE) return stop()
        play(Kind.SCALE, scalePhraseOf(notes), cueLeadMillis = SCALE_NOTE_LEAD_MILLIS)
        // Shown before the engine answers, so that a second tap in the same frame already finds a scale to stop.
        _playingScaleNote.value = 0
    }

    /** Plays [notes] (a shape's, in strum order) as an arpeggio and then together, or stops them where a chord plays. */
    fun toggleChord(notes: List<Int>) {
        if (playing == Kind.CHORD) return stop()
        if (notes.isEmpty()) return
        play(Kind.CHORD, chordPhraseOf(notes), cueLeadMillis = 0)
        _isChordPlaying.value = true
    }

    /** Fades out whatever a sheet is playing. */
    fun stop() {
        if (playing == null) return
        println("Phrase stopped")
        metronome.stopPhrase()
        end()
    }

    private fun play(kind: Kind, hits: List<PhraseHit>, cueLeadMillis: Int) {
        end()
        playing = kind
        isAwaitingStart = true
        println("Phrase played: ${kind.name.lowercase()}, ${hits.size} hits")
        metronome.play(hits, referencePitch = referencePitch(), cueLeadMillis = cueLeadMillis)
    }

    private fun end() {
        playing = null
        isAwaitingStart = false
        _playingScaleNote.value = null
        _isChordPlaying.value = false
    }

    private fun referencePitch() = (userPreferences.value?.tunerSettings?.referencePitch ?: Pitch.DEFAULT_REFERENCE_PITCH).coerceIn(Pitch.REFERENCE_PITCH_RANGE)

    /**
     * Follows the engine's phrase: a note cued moves the scale's circle on, and an ending (played out, refused, or taken
     * by the click or a call) puts the sheet's button back to Play.
     */
    private fun startFollowingPhrase() = scope.launch {
        metronome.phrase.collect { phrase ->
            val kind = playing ?: return@collect
            when (phrase) {
                is PhrasePlayback.Playing -> {
                    isAwaitingStart = false
                    if (kind == Kind.SCALE) _playingScaleNote.value = phrase.cuedHit.coerceAtLeast(0)
                }
                is PhrasePlayback.Stopped -> if (phrase.reason != null || !isAwaitingStart) {
                    println(phrase.reason?.let { "Phrase ended ($it)" } ?: "Phrase ended")
                    end()
                }
            }
        }
    }

    init {
        startFollowingPhrase()
    }
}
