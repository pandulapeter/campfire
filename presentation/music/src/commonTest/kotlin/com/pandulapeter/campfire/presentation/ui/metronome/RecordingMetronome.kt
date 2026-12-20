/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.HeldPauseState
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import com.pandulapeter.campfire.metronome.api.model.SessionRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The engine as the click's callers see it: what was started, updated (and how), and stopped, its playback following each
 * at once, or, while [isLagging], only once the engine catches up ([catchUp], [settled]), as the real one does on a
 * thread of its own. The test sets the playback itself for what the engine does on its own (a stop from the media
 * session, a call).
 */
internal class RecordingMetronome : Metronome {
    val starts = mutableListOf<MetronomePattern>()
    val updates = mutableListOf<Pair<MetronomePattern, Boolean>>()
    var stops = 0
    override val playback = MutableStateFlow<MetronomePlayback>(MetronomePlayback.Stopped(reason = null))
    override val beats = MutableSharedFlow<MetronomeBeat>(extraBufferCapacity = 16)
    override val phrase = MutableStateFlow<PhrasePlayback>(PhrasePlayback.Stopped())
    override val accompanimentEnds = MutableStateFlow(0)

    /** Whether a call reaches the playback only once the engine catches up, the calls before it first. */
    var isLagging = false

    /** Why every start is refused, as during a call, or null where each one plays. */
    var refusal: MetronomeStopReason? = null

    private val lagging = mutableListOf<() -> Unit>()

    /** The pattern heard last, whatever handed it over. */
    val pattern get() = (playback.value as? MetronomePlayback.Playing)?.pattern

    override fun start(pattern: MetronomePattern) {
        starts += pattern
        takeEffect { playback.value = refusal?.let { MetronomePlayback.Stopped(it) } ?: MetronomePlayback.Playing(pattern) }
    }

    override fun update(pattern: MetronomePattern, fromNextBar: Boolean) {
        updates += pattern to fromNextBar
        takeEffect { if (playback.value is MetronomePlayback.Playing) playback.value = MetronomePlayback.Playing(pattern) }
    }

    override fun stop() {
        stops++
        takeEffect { playback.value = MetronomePlayback.Stopped(reason = null) }
    }

    /** A Pause from the media session: a stop, as the engine's, that says why where it played. */
    override fun pause() {
        stops++
        takeEffect { if (playback.value is MetronomePlayback.Playing) playback.value = MetronomePlayback.Stopped(MetronomeStopReason.PAUSED_REMOTELY) }
    }

    override suspend fun settled() = catchUp()

    /** Makes every call waiting while [isLagging] take effect, in the order it was made. */
    fun catchUp() {
        while (lagging.isNotEmpty()) lagging.removeAt(0)()
    }

    private fun takeEffect(effect: () -> Unit) {
        if (isLagging) lagging += effect else effect()
    }

    /**
     * A loop played once heard reaching its end, as the engine reports it: counted first, then the click stopped, or, where
     * [isClickSounding], played on without the loop; an update a reader of the count makes meanwhile
     * being the engine's next, which a stop overtakes.
     */
    fun endAccompaniment(isClickSounding: Boolean) {
        val playing = playback.value as? MetronomePlayback.Playing ?: return
        val pattern = playing.pattern
        accompanimentEnds.value++
        when {
            !isClickSounding -> playback.value = MetronomePlayback.Stopped(reason = null)
            playback.value === playing -> playback.value = MetronomePlayback.Playing(pattern.copy(accompaniment = null))
        }
    }

    override fun preview(sound: MetronomeSound, level: BeatLevel) = Unit
    override fun play(hits: List<PhraseHit>, referencePitch: Int, cueLeadMillis: Int) = Unit
    override fun stopPhrase() = Unit
    override fun setStartable(isStartable: Boolean) = Unit

    override val pauseState = MutableStateFlow(HeldPauseState.NONE)

    override fun setPauseState(state: HeldPauseState) {
        pauseState.value = state
    }

    override val sessionRequests = MutableSharedFlow<SessionRequest>(extraBufferCapacity = 16)

    /** A press of the media session's, heard by whoever collects [sessionRequests] at once. */
    override fun request(request: SessionRequest) {
        sessionRequests.tryEmit(request)
    }
}
