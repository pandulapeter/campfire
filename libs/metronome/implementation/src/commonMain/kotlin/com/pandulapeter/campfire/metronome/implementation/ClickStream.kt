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

import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import kotlinx.coroutines.channels.Channel

/**
 * One session of an output: the sequencer, the mixer and the way changes reach them.
 *
 * The output pulls from it on a thread of its own, while the engine pushes changes and reads the ticks back from
 * another, so everything that crosses goes through a channel, whose non-suspending ends are safe from any thread:
 * changes are queued by [update], [preview], and the phrase calls and taken at the start of the next pull, and every
 * tick and hit handed to the output is queued in [renderedTicks] or [renderedHits] for the engine to release once it is
 * heard.
 *
 * An accompaniment is rendered where its pattern arrives - here and in [renderUpdate], both on the engine's thread, never the
 * output's - and its loop handed over whole; the hits are placed by the sequencer, a beat at a time.
 *
 * @param pattern Null for a session that only plays previews and phrases.
 * @param renderer The engine's, kept across sessions so that a backing played again renders nothing; of [sampleRate].
 */
internal class ClickStream(
    val sampleRate: Int,
    pattern: MetronomePattern?,
    private val renderer: AccompanimentRenderer = AccompanimentRenderer(sampleRate),
) {
    private var sequencer = pattern?.let { MetronomeSequencer(sampleRate, it, renderer.loopOf(it)) }
    private var isPrepared = false
    private val mixer = ClickMixer(sampleRate)
    private val commands = Channel<Command>(Channel.UNLIMITED)
    private val pending = ArrayList<Command>()
    private var queuedUpdate: Command.Update? = null
    val renderedTicks = Channel<MetronomeSequencer.Tick>(Channel.UNLIMITED)
    val renderedHits = Channel<HitEvent>(Channel.UNLIMITED)

    /** The frame from which the stream is silent once [fadeOut] has been taken by a pull. */
    val silentFrames = Channel<Long>(Channel.CONFLATED)
    private val toMixer = object : SoundSink {
        override fun click(frame: Long, sound: MetronomeSound, voice: ClickVoice, gain: Float) = mixer.add(frame, sound, voice, gain)

        override fun hits(frame: Long, hits: List<RenderedHit>) = hits.forEach { mixer.addHit(frame + it.offsetFrames, it.samples, it.gain) }

        override fun fadeOutHits() = mixer.fadeOutHits()

        override fun accompaniment(frame: Long, sound: RenderedSound, gain: Float, dampFrames: Int?) = mixer.addAccompaniment(frame, sound, gain, dampFrames)

        override fun ringOutAccompaniment(frame: Long) = mixer.ringOutAccompaniment(frame)

        override fun fadeOutAll(frame: Long) = mixer.fadeOutAll()

        override fun ringOutAll(frame: Long, limitFrames: Int) = mixer.ringOutAll(limitFrames)
    }

    /**
     * See [MetronomeSequencer.update]: queues the change for [renderUpdate], which replaces a change queued before it and
     * not rendered yet, keeping the latest change from the next bar among them, as the sequencer itself would.
     */
    fun update(pattern: MetronomePattern, barChangeId: Int?) {
        queuedUpdate = Command.Update(pattern, barChangeId ?: queuedUpdate?.barChangeId, loop = null)
    }

    /** Whether a change [update] queued waits for [renderUpdate]. */
    val hasQueuedUpdate get() = queuedUpdate != null

    /**
     * Renders the accompaniment of the change [update] queued last, if any, a sound at a time, and hands it on once whole.
     * Called on the engine's thread after every [update], so that changes made faster than their loops render (a tempo
     * button held down) render only the latest: the change stays queued while it renders, so a newer one replaces it
     * (keeping its change from the next bar) and abandons its render, as does a stream no longer [isLive]; an abandoned
     * render hands nothing on.
     */
    suspend fun renderUpdate(isLive: () -> Boolean) {
        val update = queuedUpdate ?: return
        val isCurrent = { isLive() && queuedUpdate === update }
        val loop = renderer.loopOfInSteps(update.pattern, isCurrent)
        if (!isCurrent()) return
        queuedUpdate = null
        commands.trySend(Command.Update(update.pattern, update.barChangeId, loop))
    }

    fun preview(sound: MetronomeSound, level: BeatLevel) {
        commands.trySend(Command.Preview(sound, ClickVoice.of(level)))
    }

    /** Plays the hits of the phrase [phraseId] from the next pull, after fading out any still sounding. */
    fun playHits(phraseId: Int, hits: List<RenderedHit>) {
        commands.trySend(Command.FadeOutHits)
        commands.trySend(Command.Hits(phraseId, hits))
    }

    fun fadeOutHits() {
        commands.trySend(Command.FadeOutHits)
    }

    /**
     * Ends the clicks and has their accompaniment ring out from the next pull, leaving a phrase to play on; the session
     * then only plays phrases and previews.
     */
    fun stopClicks() {
        commands.trySend(Command.StopClicks)
    }

    /**
     * Ends the clicks and the accompaniment and fades out everything sounding from the next pull, reporting the frame the
     * fade ends at in [silentFrames]: the end of a session, which nothing is added to afterwards. After a [ringOut] it
     * ends the ringing in that fade, reporting the sooner frame.
     */
    fun fadeOut() {
        commands.trySend(Command.FadeOutAll)
    }

    /**
     * Ends the session as [fadeOut] does, but as a band stops: the accompaniment rings out from the next pull, all of it
     * silent within [limitSeconds], and [silentFrames] reports the frame the last of it ends at.
     */
    fun ringOut(limitSeconds: Double) {
        commands.trySend(Command.RingOut((limitSeconds * sampleRate).toInt()))
    }

    /** The samples of a voice, for an output that plays clicks rather than a mixed stream. */
    fun samplesOf(sound: MetronomeSound, voice: ClickVoice) = mixer.samplesOf(sound, voice)

    /** Mixes the next [frames] frames into [buffer], for an output that is fed PCM. */
    fun renderPcm(buffer: ShortArray, frames: Int) {
        val start = mixer.position
        schedule(nowFrame = start, untilFrame = start + frames, sink = toMixer)
        mixer.render(buffer, frames)
    }

    /**
     * Hands [sink] the sounds of the loop the stream starts with, once, for an output that copies them before it sets its
     * clock going ([SoundSink.prepare]); [schedule] does it otherwise.
     */
    fun prepare(sink: SoundSink) {
        if (isPrepared) return
        isPrepared = true
        sink.prepare(sequencer?.playingLoop?.sounds.orEmpty())
    }

    /**
     * Hands every click due before [untilFrame] to [sink], for an output that schedules clicks on a clock of its own
     * (and for the silent one, which only needs the ticks); a preview is due at [nowFrame], and a phrase starts at it
     * plus [hitLeadFrames], the time an output that has to copy a phrase's samples over first needs for that.
     */
    fun schedule(nowFrame: Long, untilFrame: Long, hitLeadFrames: Long = 0, sink: SoundSink) =
        schedule(clock = { nowFrame }, aheadFrames = untilFrame - nowFrame, hitLeadFrames = hitLeadFrames, sink = sink)

    /**
     * [schedule], with the moment read from [clock] only once the loops that came in are prepared, so that an output whose
     * copying of a long sound takes a while still schedules from the moment it is done, not from one already past.
     */
    fun schedule(clock: () -> Long, aheadFrames: Long, hitLeadFrames: Long, sink: SoundSink) {
        prepare(sink)
        pending.clear()
        while (true) pending += commands.tryReceive().getOrNull() ?: break
        // Every sound that may still play: the loop placing hits now and the ones coming in (each replacing any waiting
        // before it), all copied before the clock is read; whatever else an output keeps is no longer of any loop.
        if (pending.any { it is Command.Update && it.loop != null }) {
            val loops = listOfNotNull(sequencer?.playingLoop) + pending.mapNotNull { (it as? Command.Update)?.loop }
            sink.prepare(loops.flatMap { it.sounds }.distinct())
        }
        val nowFrame = clock()
        pending.forEach { command ->
            when (command) {
                is Command.Update -> {
                    if (sequencer?.update(command.pattern, command.barChangeId, command.loop) == true) sink.ringOutAccompaniment(nowFrame)
                }
                is Command.Preview -> sink.click(nowFrame, command.sound, command.voice, 1f)
                is Command.Hits -> startHits(command, nowFrame + hitLeadFrames, sink)
                Command.FadeOutHits -> sink.fadeOutHits()
                Command.FadeOutAll -> {
                    sequencer = null
                    silentFrames.trySend(sink.fadeOutAll(nowFrame))
                }
                is Command.RingOut -> {
                    sequencer = null
                    silentFrames.trySend(sink.ringOutAll(nowFrame, command.limitFrames))
                }
                Command.StopClicks -> {
                    sequencer = null
                    sink.ringOutAccompaniment(nowFrame)
                }
            }
        }
        // The volume is squared on its way to a gain, since the ear hears the square far closer to a straight line than
        // the amplitude itself: a slider at half is then about half as loud rather than barely quieter.
        sequencer?.ticksUntil(nowFrame + aheadFrames)?.forEach { tick ->
            if (tick.endsAccompaniment) sink.ringOutAccompaniment(tick.frame)
            tick.voice?.let { voice -> sink.click(tick.frame, tick.sound, voice, tick.volume * tick.volume) }
            tick.hits.forEach { sink.accompaniment(it.frame, it.sound, it.gain, it.dampFrames) }
            renderedTicks.trySend(tick)
        }
    }

    private fun startHits(command: Command.Hits, frame: Long, sink: SoundSink) {
        command.hits.forEachIndexed { index, hit -> renderedHits.trySend(HitEvent(command.phraseId, index, frame + hit.offsetFrames)) }
        val lastStruck = command.hits.maxOfOrNull { it.offsetFrames } ?: 0L
        renderedHits.trySend(HitEvent(command.phraseId, HitEvent.LAST_STRUCK, frame + lastStruck))
        val end = command.hits.maxOfOrNull { it.offsetFrames + it.samples.size } ?: 0L
        renderedHits.trySend(HitEvent(command.phraseId, HitEvent.END, frame + end))
        sink.hits(frame, command.hits)
    }

    private sealed interface Command {

        class Update(
            val pattern: MetronomePattern,
            val barChangeId: Int?,
            val loop: AccompanimentLoop?,
        ) : Command

        data class Preview(
            val sound: MetronomeSound,
            val voice: ClickVoice,
        ) : Command

        class Hits(
            val phraseId: Int,
            val hits: List<RenderedHit>,
        ) : Command

        data object FadeOutHits : Command

        data object StopClicks : Command

        data object FadeOutAll : Command

        class RingOut(val limitFrames: Int) : Command
    }
}
