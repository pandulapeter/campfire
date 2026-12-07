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

import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.chordpro.voicings.soundingNotes
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import com.pandulapeter.campfire.presentation.ui.chords.chordPhraseOf
import com.pandulapeter.campfire.presentation.ui.instrument.model.courses
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning
import com.pandulapeter.campfire.presentation.ui.scales.SCALE_NOTE_LEAD_MILLIS
import com.pandulapeter.campfire.presentation.ui.scales.scalePhraseOf
import com.pandulapeter.campfire.tuner.api.Pitch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the scale and chord sheets play, through the metronome engine as one-shot phrases at the tuner's reference pitch,
 * in the voice of the player's instrument: one at a time, starting either fading out the other, even while it only
 * rings. The one place their playing is started, stopped, followed, and logged. A sheet's button shows Play again as
 * the last note is struck, the note left to ring; nothing of it outlives its sheet: [stop] is called as the sheet closes
 * or is covered (`SoundLifetime`) and as the app goes out of sight, ringing included.
 */
class PhrasePlayer(
    private val scope: CoroutineScope,
    private val metronome: Metronome,
    private val userPreferences: StateFlow<UserPreferences?>,
) {

    private enum class Kind { SCALE, CHORD }

    /** What is playing: set until its last note has been struck. */
    private var playing: Kind? = null

    /** Whether something played since the last [stop] may still ring, which a stop then fades too. */
    private var mayBeRinging = false

    /** Set until the engine has said the phrase asked for plays, so that the end of the one before is not taken for its own. */
    private var isAwaitingStart = false

    private val _playingScaleNote = MutableStateFlow<Int?>(null)

    /**
     * Which of the scale sheet's notes is about to sound, as an index into those [toggleScale] plays, or null between
     * runs: each comes [SCALE_NOTE_LEAD_MILLIS] before its note is heard, the time the sheet's circle takes to reach it.
     */
    val playingScaleNote = _playingScaleNote.asStateFlow()

    private val _isChordPlaying = MutableStateFlow(false)

    /** Whether a chord sheet's chord is being played, from [toggleChord] until its last strike is heard. */
    val isChordPlaying = _isChordPlaying.asStateFlow()

    /**
     * Plays [scaleNotes] (MIDI note numbers) once up as a scale, moved to the instrument's octave (`scaleOctaveShift`), or
     * stops them where a scale is still being played.
     */
    fun toggleScale(scaleNotes: List<Int>) {
        if (playing == Kind.SCALE) return stop()
        val preferences = userPreferences.value
        val instrument = preferences?.instrument ?: UserPreferences.Instrument.GUITAR
        val notes = scaleNotes.map { it + instrument.scaleOctaveShift }
        val partners = scalePartnersOf(notes, instrument.courses, preferences?.instrumentTuning)
        val voice = instrument.phraseVoice
        play(Kind.SCALE, voice, scalePhraseOf(notes, partners, voice), cueLeadMillis = SCALE_NOTE_LEAD_MILLIS)
        // Shown before the engine answers, so that a second tap in the same frame already finds a scale to stop.
        _playingScaleNote.value = 0
    }

    /**
     * Plays [shape] as it sounds on [tuning]'s strings above [capo], as an arpeggio and then together, or stops it where
     * a chord is still being played.
     */
    fun toggleChord(shape: ChordVoicing, tuning: ChordTuning, capo: Int) {
        if (playing == Kind.CHORD) return stop()
        val notes = shape.soundingNotes(tuning, capo)
        if (notes.isEmpty()) return
        val instrument = userPreferences.value?.instrument ?: UserPreferences.Instrument.GUITAR
        val voice = instrument.phraseVoice
        play(Kind.CHORD, voice, chordPhraseOf(notes, shape.soundingPartners(tuning, capo, instrument.courses), voice), cueLeadMillis = 0)
        _isChordPlaying.value = true
    }

    /** Fades out whatever a sheet is playing or has left ringing. */
    fun stop() {
        if (playing != null) println("Phrase stopped")
        if (playing != null || mayBeRinging) metronome.stopPhrase()
        mayBeRinging = false
        end()
    }

    private fun play(kind: Kind, voice: InstrumentVoice, hits: List<PhraseHit>, cueLeadMillis: Int) {
        end()
        playing = kind
        mayBeRinging = true
        isAwaitingStart = true
        println("Phrase played: ${kind.name.lowercase()}, ${voice.name.lowercase()} voice, ${hits.size} hits")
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
     * Follows the engine's phrase: a note cued moves the scale's circle on, and an ending (the last note struck, a refusal,
     * or the output taken by the click or a call) puts the sheet's button back to Play.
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
                    println(phrase.reason?.let { "Phrase ended ($it)" } ?: "Phrase played out")
                    if (phrase.reason != null) mayBeRinging = false
                    end()
                }
            }
        }
    }

    init {
        startFollowingPhrase()
    }
}
