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

import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeAudioIssue
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.PhraseHit
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The click's state machine behind [MetronomeImpl], built with the [scope] it runs in, the [dispatcher] its calls are
 * confined to and the output a click falls back on where there is no audio, so that a test can drive it on virtual time.
 *
 * Every call is handed to one coroutine at a time ([confined]), whichever thread it came from - the UI's, a platform
 * callback's, a media button's - so the state below needs no lock and calls take effect in the order they were made.
 * Each start is a session of its own, and what a listener reports about an earlier session is ignored, since an
 * output that was just stopped may still be finishing a callback.
 *
 * A phrase ([play]) is a layer of whichever session is open: a playing click's, or one opened as a preview's for it. Its
 * hits are rendered here, on the engine's thread, and handed to the stream whole; the stream reports each one back as it
 * hands it to the output, and the same loop that releases the beats releases them as they are heard. [phrase] stops as
 * the last hit is heard, but the phrase sounds on ([isPhraseSounding]) until it has rung out, which is what keeps the
 * output open and what [stopPhrase] still fades.
 *
 * An accompaniment is part of the pattern, not a call of its own: it comes and goes with [start] and [update], so a
 * backing and its clicks share one session, one clock, and one stop, and either is switched off by an update that leaves
 * it out (or mutes the clicks). The stream renders it as the pattern reaches it, on this thread, with the engine's one
 * renderer, whose sounds outlive the session: a backing stopped and played again renders nothing.
 *
 * **No session ends mid-waveform** ([closeOutput]): its stream falls silent from the next frame it renders, ringing out
 * under a stop and fading where there is no time to, and the output is stopped only once that silence is heard, the
 * session itself having ended at once (no beat, cue, or click after it). A start, phrase, or preview asked for meanwhile
 * ends a ringing out in a fade and waits for that close, the output being one device: a
 * start shows as playing at once and opens the output once it is free, whatever it has been updated to since reaching
 * it as any update reaches a session, which keeps the start's count-in and place.
 */
internal class MetronomeEngine(
    private val output: AudioOutput,
    private val scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
    createSilentOutput: (CoroutineScope) -> AudioOutput = ::SilentAudioOutput,
    createRenderer: (sampleRate: Int) -> AccompanimentRenderer = ::AccompanimentRenderer,
) : Metronome, com.pandulapeter.campfire.metronome.api.HeldPause by HeldPauseImpl() {

    private val confined = dispatcher.limitedParallelism(1)
    private val silentOutput = createSilentOutput(scope)
    private val _playback = MutableStateFlow<MetronomePlayback>(MetronomePlayback.Stopped())
    override val playback = _playback.asStateFlow()
    private val _beats = MutableSharedFlow<MetronomeBeat>(extraBufferCapacity = BEAT_BUFFER, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    override val beats = _beats.asSharedFlow()
    private val _accompanimentEnds = MutableStateFlow(0)
    override val accompanimentEnds = _accompanimentEnds.asStateFlow()
    private var activeOutput: AudioOutput? = null
    private var stream: ClickStream? = null
    private var session = 0
    private var releaseJob: Job? = null
    private var holdJob: Job? = null
    private var closingJob: Job? = null

    /** What [closingJob] waits on, hastened by whatever asks for the output meanwhile. */
    private var closing: OutputClose? = null
    private var renderJob: Job? = null
    private val renderers = RendererKeeper(scope, confined, createRenderer)

    /** The pattern of a start asked for while an output was closing, which its session opens with once it has closed. */
    private var pendingStart: MetronomePattern? = null

    /** A phrase asked for while an output was closing, played once it has closed. */
    private var pendingPhrase: (() -> Unit)? = null
    private var lastBarChangeId = 0
    private val _phrase = MutableStateFlow<PhrasePlayback>(PhrasePlayback.Stopped())
    override val phrase = _phrase.asStateFlow()
    private var phraseId = 0
    private var isPhraseSounding = false
    private var cueLeadFrames = 0L

    /** The changes from the next bar not heard yet, oldest first: their ids, and the pattern each one brings. */
    private val pendingBarChanges = ArrayDeque<Pair<Int, MetronomePattern>>()

    override fun start(pattern: MetronomePattern) = onEngine {
        if (_playback.value is MetronomePlayback.Playing) {
            updatePlaying(pattern, fromNextBar = true)
            return@onEngine
        }
        // A preview's session gives the output to the click, faded out first like any other.
        if (activeOutput != null) closeOutput()
        if (closingJob == null) return@onEngine startSession(pattern)
        closing?.hasten()
        pendingStart = pattern
        _playback.value = MetronomePlayback.Playing(pattern)
    }

    private fun startSession(pattern: MetronomePattern) {
        endSession()
        renderers.keep()
        val sessionId = session
        val listener = listenerFor(sessionId)
        _playback.value = try {
            when (val result = output.start(isPreview = false, createStream = streamFor(pattern), listener = listener)) {
                is AudioOutputStart.Started -> {
                    activeOutput = output
                    MetronomePlayback.Playing(pattern, result.audioIssue)
                }
                is AudioOutputStart.Refused -> {
                    stream = null
                    MetronomePlayback.Stopped(result.reason)
                }
                AudioOutputStart.Unavailable -> {
                    silentOutput.start(isPreview = false, createStream = streamFor(pattern), listener = listener)
                    activeOutput = silentOutput
                    MetronomePlayback.Playing(pattern, MetronomeAudioIssue.UNAVAILABLE)
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (throwable: Throwable) {
            // The stream's first loop could not be rendered (on the JVM, out of memory among the rest; elsewhere an
            // allocation failure is not catchable): the output has released what it took, and the click does not start.
            println("Metronome: the backing could not be rendered to start (${throwable::class.simpleName})")
            stream = null
            activeOutput = null
            MetronomePlayback.Stopped(MetronomeStopReason.OUTPUT_FAILED)
        }
        if (_playback.value is MetronomePlayback.Playing) releaseJob = releaseHeard() else renderers.releaseLater()
    }

    override fun update(pattern: MetronomePattern, fromNextBar: Boolean) = onEngine { updatePlaying(pattern, fromNextBar) }

    /** Queued where every call is, on the confined dispatcher, which runs them in the order they came. */
    override suspend fun settled() = withContext(confined) {}

    /**
     * A change from the next bar is [MetronomePlayback.Playing.pendingPattern] until its first click is heard, and a
     * change from the next beat made meanwhile replaces it there, since it waits with it. A second change from the next
     * bar made before the first is heard queues behind it, each becoming [MetronomePlayback.Playing.pattern] with its own
     * first heard click. While the start still waits for an output to close there is no bar to finish: a change from the
     * next bar is what it starts with instead.
     */
    private fun updatePlaying(pattern: MetronomePattern, fromNextBar: Boolean) {
        val playing = _playback.value as? MetronomePlayback.Playing ?: return
        when {
            closingJob != null -> {
                if (fromNextBar) pendingStart = pattern
                _playback.value = playing.copy(pattern = pattern)
            }
            fromNextBar -> {
                val barChangeId = ++lastBarChangeId
                pendingBarChanges.addLast(barChangeId to pattern)
                updateStream(pattern, barChangeId)
                _playback.value = playing.copy(pendingPattern = pattern)
            }
            playing.pendingPattern != null -> {
                if (playing.pendingPattern == pattern) return
                updateStream(pattern, barChangeId = null)
                pendingBarChanges.lastOrNull()?.let { (id, _) -> pendingBarChanges[pendingBarChanges.lastIndex] = id to pattern }
                _playback.value = playing.copy(pendingPattern = pattern)
            }
            else -> {
                if (playing.pattern == pattern) return
                updateStream(pattern, barChangeId = null)
                _playback.value = playing.copy(pattern = pattern)
            }
        }
    }

    /**
     * Queues a change on the stream and renders it after whatever else is already waiting on the engine's thread, so that
     * of several changes queued meanwhile only the last one's accompaniment is rendered. One render runs at a time, a
     * sound at a time, the engine's other calls running between two sounds: a newer change abandons it at its next sound
     * and is rendered next, and a stop ends the stream, which abandons it, and cancels it ([endSession]).
     */
    private fun updateStream(pattern: MetronomePattern, barChangeId: Int?) {
        val stream = stream ?: return
        stream.update(pattern, barChangeId)
        if (renderJob?.isActive == true) return
        renderJob = scope.launch(confined) {
            // A stop queued before it closes the stream: its loop would be rendered for nobody.
            while (this@MetronomeEngine.stream === stream && stream.hasQueuedUpdate) {
                try {
                    stream.renderUpdate(isLive = { this@MetronomeEngine.stream === stream })
                } catch (exception: CancellationException) {
                    throw exception
                } catch (throwable: Throwable) {
                    // The loop playing sounds on until the session's fade, as at any other stop.
                    println("Metronome: a backing update could not be rendered (${throwable::class.simpleName})")
                    closeOutput()
                    _playback.value = MetronomePlayback.Stopped(MetronomeStopReason.OUTPUT_FAILED)
                    return@launch
                }
            }
        }
    }

    override fun preview(sound: MetronomeSound, level: BeatLevel) = onEngine {
        // A playing click is the preview: the sound picked reaches it from the next click, and one more mixed in between
        // two would be heard as a beat played twice.
        // One asked for under a stop's ringing out is not heard either, but ends it, so that the next one is.
        if (_playback.value is MetronomePlayback.Playing || closingJob != null) return@onEngine run { closing?.hasten() }
        if (openPreviewSession() !is AudioOutputStart.Started) return@onEngine
        stream?.preview(sound, level)
        if (!isPhraseSounding) holdOutput()
    }

    override fun stop() = onEngine { stopPlaying() }

    override fun pause() = onEngine { stopPlaying(reason = MetronomeStopReason.PAUSED_REMOTELY) }

    /** Ends the click, ringing out for [ringOutSeconds], with [reason] where it played (a pause's), else none. */
    private fun stopPlaying(ringOutSeconds: Double = OutputClose.STOP_RING_OUT_SECONDS, reason: MetronomeStopReason? = null) {
        if (_playback.value is MetronomePlayback.Playing && isPhraseSounding) {
            // The phrase is the sheet's, not the click's: it plays on to its end on the output it shares with the
            // clicks, and the session is left to it, closed as a preview's is once it has rung out.
            stream?.stopClicks()
            pendingBarChanges.clear()
            _playback.value = MetronomePlayback.Stopped(reason)
            return
        }
        closeOutput(ringOutSeconds)
        // Every screen left stops an engine mostly stopped already, which is no stop to tell anyone of.
        val playback = _playback.value
        if (playback !is MetronomePlayback.Stopped || playback.reason != null) {
            _playback.value = MetronomePlayback.Stopped(reason.takeIf { playback is MetronomePlayback.Playing })
        }
    }

    /**
     * An accompaniment played once heard reaching its end, at the bar line after its last bar ([isClickSounding] being
     * whether the clicks sound on it): what a stop made then would do, with longer to ring out in. Clicks
     * that sound play on without the loop, which an update from the next beat takes away; otherwise the click stops. None
     * where a change from the next bar rendered after it (a late press) brings the loop again at the bar line after: it wins.
     */
    private fun endPlayedOnce(isClickSounding: Boolean) {
        if (pendingBarChanges.lastOrNull()?.second?.accompaniment != null) return
        val playing = _playback.value as? MetronomePlayback.Playing ?: return
        _accompanimentEnds.value++
        if (isClickSounding) {
            updatePlaying((playing.pendingPattern ?: playing.pattern).copy(accompaniment = null), fromNextBar = false)
        } else {
            stopPlaying(OutputClose.END_RING_OUT_SECONDS)
        }
    }

    override fun play(hits: List<PhraseHit>, referencePitch: Int, cueLeadMillis: Int) = onEngine { playPhrase(hits, referencePitch, cueLeadMillis) }

    private fun playPhrase(hits: List<PhraseHit>, referencePitch: Int, cueLeadMillis: Int) {
        if (closingJob != null) {
            closing?.hasten()
            pendingPhrase = { playPhrase(hits, referencePitch, cueLeadMillis) }
            return
        }
        if (_playback.value !is MetronomePlayback.Playing) {
            when (val result = openPreviewSession()) {
                is AudioOutputStart.Started -> Unit
                is AudioOutputStart.Refused -> return run { _phrase.value = PhrasePlayback.Stopped(result.reason) }
                AudioOutputStart.Unavailable -> return run { _phrase.value = PhrasePlayback.Stopped(MetronomeStopReason.OUTPUT_FAILED) }
            }
        }
        val stream = stream ?: return
        val sampleRate = stream.sampleRate
        cueLeadFrames = cueLeadMillis.toLong() * sampleRate / 1_000
        stream.playHits(
            phraseId = ++phraseId,
            hits = hits.map { (atMillis, hit) ->
                RenderedHit(
                    offsetFrames = atMillis.toLong() * sampleRate / 1_000,
                    samples = InstrumentSynthesizer.render(hit, referencePitch, sampleRate),
                    gain = hit.level * hit.level,
                )
            },
        )
        _phrase.value = PhrasePlayback.Playing()
        isPhraseSounding = true
        // The output stays open while the phrase sounds; its end, once heard, starts the hold.
        holdJob?.cancel()
        holdJob = null
        if (releaseJob == null) releaseJob = releaseHeard()
    }

    override fun stopPhrase() = onEngine {
        pendingPhrase = null
        if (!isPhraseSounding) return@onEngine
        phraseId++
        isPhraseSounding = false
        stream?.fadeOutHits()
        if (_phrase.value is PhrasePlayback.Playing) _phrase.value = PhrasePlayback.Stopped()
        if (_playback.value !is MetronomePlayback.Playing) holdOutput()
    }

    /**
     * Opens the output for previews and phrases where nothing holds it yet, and answers [AudioOutputStart.Started] where
     * a session for them is open already.
     */
    private fun openPreviewSession(): AudioOutputStart {
        if (activeOutput != null) return AudioOutputStart.Started()
        endSession()
        val result = output.start(
            isPreview = true,
            createStream = streamFor(pattern = null),
            listener = listenerFor(session),
        )
        if (result is AudioOutputStart.Started) activeOutput = output else stream = null
        return result
    }

    /**
     * Keeps the output of a session with no click for a moment after its last sound rather than closing it with its last
     * sample, so that trying the sounds one after the other, or playing one phrase after another, does not take and give
     * back the audio for every tap.
     */
    private fun holdOutput() {
        holdJob?.cancel()
        holdJob = scope.launch(confined) {
            delay(PREVIEW_HOLD_MILLIS)
            holdJob = null
            if (_playback.value !is MetronomePlayback.Playing && !isPhraseSounding) closeOutput()
        }
    }

    override fun setStartable(isStartable: Boolean) = onEngine { output.setGestureListening(isStartable) }

    /** Builds the stream an output pulls from for [pattern], or for previews alone where it is null, and keeps it. */
    private fun streamFor(pattern: MetronomePattern?): (Int) -> ClickStream = { sampleRate -> ClickStream(sampleRate, pattern, renderers.rendererFor(sampleRate)).also { stream = it } }

    private fun onEngine(action: () -> Unit) {
        scope.launch(confined) { action() }
    }

    private fun listenerFor(sessionId: Int) = object : AudioOutputListener {

        override fun onLost(reason: MetronomeStopReason) = onEngine {
            if (sessionId != session) return@onEngine
            val wasPlaying = _playback.value is MetronomePlayback.Playing
            val wasPhrasePlaying = _phrase.value is PhrasePlayback.Playing
            // A failed output has nothing left to fade on; any other loss (focus, a route, an interruption) still plays
            // the fade where the platform lets it, and the close's time limit covers one that does not.
            if (reason == MetronomeStopReason.OUTPUT_FAILED) cutOutput() else closeOutput()
            if (wasPlaying) _playback.value = MetronomePlayback.Stopped(reason)
            if (wasPhrasePlaying) _phrase.value = PhrasePlayback.Stopped(reason)
        }

        override fun onAudioIssueChanged(issue: MetronomeAudioIssue?) = onEngine {
            if (sessionId != session) return@onEngine
            (_playback.value as? MetronomePlayback.Playing)?.let { _playback.value = it.copy(audioIssue = issue) }
        }
    }

    /**
     * Releases the ticks and a phrase's hits the output has been handed as its playback position passes them. Polled,
     * since no platform calls back at a sound's moment; a few milliseconds is far below what the eye notices in a flash. It polls closely
     * only near the next tick and once a chunk otherwise, since a click plays for minutes on a locked phone, where every
     * wake keeps a core out of its idle states.
     */
    private fun releaseHeard() = scope.launch(confined) {
        val stream = stream ?: return@launch
        val output = activeOutput ?: return@launch
        val pending = ArrayDeque<MetronomeSequencer.Tick>()
        val pendingHits = ArrayDeque<HitEvent>()
        var hasReleased = false
        while (isActive) {
            while (true) pending.addLast(stream.renderedTicks.tryReceive().getOrNull() ?: break)
            while (true) pendingHits.addLast(stream.renderedHits.tryReceive().getOrNull() ?: break)
            val heardFrame = output.heardFrame()
            if (releaseHits(pendingHits, heardFrame)) hasReleased = true
            while (pending.isNotEmpty() && pending.first().frame <= heardFrame) {
                val tick = pending.removeFirst()
                val heardIndex = tick.barChangeId?.let { id -> pendingBarChanges.indexOfFirst { it.first == id } } ?: -1
                if (heardIndex >= 0) {
                    val heard = pendingBarChanges[heardIndex].second
                    repeat(heardIndex + 1) { pendingBarChanges.removeFirst() }
                    (_playback.value as? MetronomePlayback.Playing)?.let { playing ->
                        _playback.value = playing.copy(pattern = heard, pendingPattern = pendingBarChanges.lastOrNull()?.second)
                    }
                }
                if (tick.endsPlayedOnce) endPlayedOnce(tick.isSounding)
                // A click stopped under a phrase, or by the end of a loop played once, leaves its last rendered ticks
                // behind it, which nobody is to see.
                if (_playback.value is MetronomePlayback.Playing) _beats.tryEmit(tick.toBeat())
                hasReleased = true
            }
            val nextFrame = listOfNotNull(pending.firstOrNull()?.frame, pendingHits.firstOrNull()?.let(::releaseFrameOf)).minOrNull()
            val remainingMillis = nextFrame?.let { (it - heardFrame) * 1_000 / stream.sampleRate }
            delay(releaseWaitMillis(heardFrame = heardFrame, hasReleased = hasReleased, remainingMillis = remainingMillis))
        }
    }

    /**
     * Releases the hits of [pending] the ear has reached by [heardFrame], each [cueLeadFrames] early, the phrase's stop as
     * its last hit is heard, and its end once it has rung out; a stopped or replaced phrase's are dropped. Answers whether
     * anything was released.
     */
    private fun releaseHits(pending: ArrayDeque<HitEvent>, heardFrame: Long): Boolean {
        var hasReleased = false
        while (pending.isNotEmpty() && releaseFrameOf(pending.first()) <= heardFrame) {
            val event = pending.removeFirst()
            hasReleased = true
            if (event.phraseId != phraseId || !isPhraseSounding) continue
            when (event.index) {
                HitEvent.END -> {
                    isPhraseSounding = false
                    if (_playback.value !is MetronomePlayback.Playing) holdOutput()
                }
                HitEvent.LAST_STRUCK -> if (_phrase.value is PhrasePlayback.Playing) _phrase.value = PhrasePlayback.Stopped()
                else -> if (_phrase.value is PhrasePlayback.Playing) _phrase.value = PhrasePlayback.Playing(cuedHit = event.index)
            }
        }
        return hasReleased
    }

    private fun releaseFrameOf(event: HitEvent) = if (event.index < 0) event.frame else event.frame - cueLeadFrames

    /**
     * Ends the session at once and closes its output once its stream has been heard falling silent ([OutputClose]): ringing
     * out within [ringOutSeconds] for a stop that has the time, in a fade from the next frame where that is null. Then
     * opens whatever was asked for meanwhile. The silent output has nothing to fade and closes at once.
     */
    private fun closeOutput(ringOutSeconds: Double? = null) {
        val output = activeOutput
        val stream = stream
        endSession()
        activeOutput = null
        this.stream = null
        if (output == null) return
        if (output === silentOutput || stream == null) {
            output.stop()
            return renderers.releaseLater()
        }
        val close = OutputClose(output, stream, ringOutSeconds).also { closing = it }
        closingJob = scope.launch(confined) {
            close.awaitSilence()
            output.stop()
            closingJob = null
            closing = null
            renderers.releaseLater()
            val start = pendingStart
            pendingStart = null
            (_playback.value as? MetronomePlayback.Playing)?.let { playing ->
                startSession(start ?: playing.pattern)
                updatePlaying(playing.pattern, fromNextBar = false)
            }
            pendingPhrase?.let { phrase ->
                pendingPhrase = null
                phrase()
            }
        }
    }

    /** Stops the output at once, for one that failed and can no longer play a fade. */
    private fun cutOutput() {
        endSession()
        activeOutput?.stop()
        activeOutput = null
        stream = null
        renderers.releaseLater()
    }

    /** Ends what belongs to the session: the late callbacks of its output, its hold, its phrase, and its beats. */
    private fun endSession() {
        session++
        holdJob?.cancel()
        holdJob = null
        if (_phrase.value is PhrasePlayback.Playing) _phrase.value = PhrasePlayback.Stopped()
        isPhraseSounding = false
        pendingBarChanges.clear()
        releaseJob?.cancel()
        releaseJob = null
        renderJob?.cancel()
        renderJob = null
    }

    private companion object {
        const val BEAT_BUFFER = 16
        const val PREVIEW_HOLD_MILLIS = 1_500L
    }
}
