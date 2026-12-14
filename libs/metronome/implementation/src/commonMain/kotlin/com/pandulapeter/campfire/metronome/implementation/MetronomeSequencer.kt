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

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentSpan
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * Where in the output's sample stream every click falls, from frame 0 on.
 *
 * A tick's frame is computed from the frame the current timing started at and the number of ticks since, with one
 * integer division, never by adding a rounded interval to the previous tick: a rounded interval is off by up to half a
 * frame every click, which over a long practice session is an audible drift, while this is never more than one frame
 * off however long it runs.
 *
 * A pattern change replaces the pattern of every tick not yet handed out. What sounds - the levels, the sound, the
 * volume - changes from the next tick; what places the ticks - the tempo, the signature, the subdivision - from
 * the next beat, so that a subdivided beat is never cut in two different lengths, and the timing restarts there,
 * counted from that beat's frame as the old timing placed it. A change made from the next bar (one with a bar change
 * id) waits for the bar being played to end, so that a band moving to another song or another stretch of one finishes
 * the bar it is in, and its first click is beat one of bar zero; every tick carries the id of the last such change it
 * was placed by, which is how the engine tells when one is heard.
 *
 * An accompaniment's loop is placed with the timing, a beat at a time: as a beat is handed out, so are the loop's hits
 * within it, each in that beat's tempo, so a tempo change reaches clicks and hits on the same beat. A loop comes and goes
 * with the timing too (a backing started from the next bar starts on its beat one), except that one taken away by a
 * change from the next beat goes at once, a layer switched off rather than a timing changed - unless a change from the
 * next bar waits, which it then waits with.
 *
 * The loop's place is the sequencer's own, a bar of the loop and the count-in bars left, moved on at every bar line,
 * never worked out from the bar count and whichever loop is current: a stream of changes from the next beat (a mixer, a
 * tempo held down, a groovebox's steps) each bringing a loop of their own then carries on where the loop was, wrapped
 * into a loop that got shorter, and keeps the count-in it was in. Only a start, a loop coming in where none played, and
 * a change from the next bar read the count-in and start the loop at its start bar (`Accompaniment.startBar`), which is
 * how a song's backing played from a later section starts there, or jumps there at the next bar line.
 *
 * A loop played once (`Accompaniment.isPlayedOnce`) ends at the bar line after its last bar instead of going round: from
 * there it places no hit and names no bar of the loop, its bars last the signature's beats, and the clicks go on as they
 * were until the engine, hearing the tick of that bar line ([Tick.endsPlayedOnce]), stops them or takes the loop away.
 * Having ended is part of the loop's place, which an update from the next beat keeps.
 *
 * While a loop plays, its tempo and meter map (`Accompaniment.spans`) times the clicks instead of the pattern: the bar's
 * span gives its beats, its tempo, and its accents (the pattern's where the signature is the pattern's), switched at
 * the bar line a span starts at, its count-in counted in the span of the bar it leads to, and the bars after a loop
 * played once in its last span's. The timing restarts at every such switch, from the frame the old one placed the bar
 * line at, as it does for a change from the next beat.
 */
internal class MetronomeSequencer(
    private val sampleRate: Int,
    pattern: MetronomePattern,
    loop: AccompanimentLoop? = null,
) {
    private var pattern = pattern
    private var timing = pattern
    private var loop = loop
    private var pendingTiming: MetronomePattern? = null
    private var pendingLoop: AccompanimentLoop? = null
    private var hasLoopEnded = false
    private var isLoopOver = false
    private var hasLoopJustEnded = false
    private var loopBar = loop?.startBar ?: 0
    private var countInBarsLeft = loop?.countInBars ?: 0
    private var span: AccompanimentSpan? = loop?.spanAt(loopBar)
    private var isClickSounding = pattern.isClickSounding
    private var pendingBarChangeId: Int? = null
    private var appliedBarChangeId: Int? = null
    private var anchorFrame = 0L
    private var ticksSinceAnchor = 0L
    private var beatIndex = 0
    private var subdivisionIndex = 0
    private var barIndex = 0L

    init {
        beatIndex = firstBeat()
    }

    /**
     * @param barChangeId Set for a change made from the next bar, null for one made from the next beat.
     * @param loop [pattern]'s accompaniment, rendered.
     * @return Whether this took away a loop at once, whose hits still sounding are then to be faded.
     */
    fun update(pattern: MetronomePattern, barChangeId: Int?, loop: AccompanimentLoop? = null): Boolean {
        this.pattern = pattern
        pendingTiming = pattern
        pendingLoop = loop
        // A change from the next beat made while one from the next bar waits waits with it: a tempo stepped on the song
        // being moved to is part of that move, not a change of its own that could bring it forward. That holds for the
        // switches of the layers too, the clicks' and the loop's, which would otherwise change in the middle of the bar.
        if (barChangeId != null) pendingBarChangeId = barChangeId
        if (pendingBarChangeId != null) return false
        isClickSounding = pattern.isClickSounding
        if (loop != null || this.loop == null) return false
        this.loop = null
        return true
    }

    /** The loop placing hits now; one waiting to take over from it is replaced by the next update. */
    val playingLoop
        get() = loop

    /** Hands out the ticks before [frame] that have not been handed out yet, in order. */
    fun ticksUntil(frame: Long): List<Tick> {
        val ticks = mutableListOf<Tick>()
        while (true) {
            if (subdivisionIndex == 0) applyPendingTiming()
            val tickFrame = nextTickFrame()
            if (tickFrame >= frame) break
            val loop = loop
            val isCountIn = loop != null && countInBarsLeft > 0
            val loopBar = if (loop == null || isCountIn || isLoopOver) null else loopBar
            ticks += Tick(
                frame = tickFrame,
                beatIndex = beatIndex,
                barIndex = barIndex,
                level = when {
                    isCountIn -> timeSignature().defaultBeatLevels()[beatIndex]
                    pattern.timeSignature == timeSignature() -> pattern.beatLevel(beatIndex)
                    timing.timeSignature == timeSignature() -> timing.beatLevel(beatIndex)
                    else -> timeSignature().defaultBeatLevels()[beatIndex]
                },
                isSubdivision = subdivisionIndex != 0,
                sound = pattern.sound,
                volume = if (isCountIn && pattern.volume <= 0f) 1f else pattern.volume,
                barChangeId = appliedBarChangeId,
                // A count-in is the click's even where the clicks are off, muted, or silent: it is what the player comes in
                // by, so it plays the signature's own accents on the beats alone, whatever the click is set to.
                isSounding = if (isCountIn) subdivisionIndex == 0 else isClickSounding,
                accompanimentBar = loopBar,
                hits = if (loop == null || loopBar == null || subdivisionIndex != 0) emptyList() else placeHits(loop, loopBar, tickFrame),
                endsAccompaniment = hasLoopEnded,
                endsPlayedOnce = hasLoopJustEnded,
                timeSignature = timeSignature(),
                bpm = bpm(),
            )
            hasLoopEnded = false
            hasLoopJustEnded = false
            ticksSinceAnchor++
            subdivisionIndex++
            if (subdivisionIndex >= timing.subdivision.clicksPerBeat) {
                subdivisionIndex = 0
                beatIndex++
                if (beatIndex >= beatsOfBar()) startNextBar()
            }
        }
        return ticks
    }

    /**
     * The beat of the signature the bar being played ends at: a loop's short bar ends early (`Accompaniment.shortBars`),
     * the click's bar line with it, so that the clicks and the loop never part, and a pickup starts late instead
     * ([firstBeat]); the last bar of a count-in before a pickup ends where the pickup starts, and every other bar of a
     * count-in, and every bar without a loop, are the signature's.
     */
    private fun beatsOfBar(): Int {
        val beats = timeSignature().beats
        val loop = loop?.takeIf { !isLoopOver } ?: return beats
        if (countInBarsLeft > 0) return if (countInBarsLeft == 1) loop.firstBeatOfBar(loopBar).takeIf { it > 0 } ?: beats else beats
        return minOf(beats, loop.firstBeatOfBar(loopBar) + loop.beatsOfBar(loopBar))
    }

    /** The beat of the signature the bar being played starts at: a pickup's first beat is the signature's last ones. */
    private fun firstBeat(): Int {
        val loop = loop?.takeIf { countInBarsLeft == 0 && !isLoopOver } ?: return 0
        return loop.firstBeatOfBar(loopBar)
    }

    private fun startNextBar() {
        nextBar()
        beatIndex = firstBeat()
    }

    private fun nextBar() {
        barIndex++
        val loop = loop ?: return
        when {
            countInBarsLeft > 0 -> countInBarsLeft--
            isLoopOver -> Unit
            loop.isPlayedOnce && loopBar + 1 >= loop.bars -> {
                isLoopOver = true
                hasLoopJustEnded = true
            }
            else -> loopBar = (loopBar + 1) % loop.bars
        }
        followSpan()
    }

    /** The tempo the ticks are placed in: the bar's span's while a loop plays, else the pattern's. */
    private fun bpm() = span?.bpm ?: timing.bpm

    /** The signature of the bar being played, likewise. */
    private fun timeSignature(): TimeSignature = span?.timeSignature ?: timing.timeSignature

    /**
     * Takes the span of the bar being played (the loop's last once a loop played once is over), at a tick's boundary:
     * the timing restarts from the frame the old one places the next tick at, so the new tempo counts from there.
     */
    private fun followSpan() {
        val loop = loop
        val next = when {
            loop == null -> null
            isLoopOver -> loop.spanAt(loop.bars - 1)
            else -> loop.spanAt(loopBar)
        }
        if (next == span) return
        anchorFrame = nextTickFrame()
        ticksSinceAnchor = 0
        span = next
    }

    /** The hits of the beat starting at [beatFrame], each placed in this beat's tempo, which the timing keeps for it. */
    private fun placeHits(loop: AccompanimentLoop, loopBar: Int, beatFrame: Long) = loop.hitsOfBeat(loopBar, beatIndex - loop.firstBeatOfBar(loopBar)).map { hit ->
        PlacedHit(
            frame = beatFrame + hit.offsetTicks * sampleRate * SECONDS_PER_MINUTE / (bpm().toLong() * Accompaniment.TICKS_PER_BEAT),
            sound = hit.sound,
            gain = hit.gain,
            dampFrames = hit.dampFrames,
        )
    }

    private fun nextTickFrame() = anchorFrame + ticksSinceAnchor * sampleRate * SECONDS_PER_MINUTE / (bpm() * timing.subdivision.clicksPerBeat)

    private fun applyPendingTiming() {
        val pending = pendingTiming ?: return
        val barChangeId = pendingBarChangeId
        if (barChangeId != null && beatIndex != 0) return
        anchorFrame = nextTickFrame()
        ticksSinceAnchor = 0
        timing = pending
        pendingTiming = null
        // A signature that got shorter can put the beat past its bar: that is a bar line, passed in the loop playing
        // until now, before a loop coming in here starts.
        if (barChangeId == null && beatIndex >= beatsOfBar()) startNextBar()
        val previousLoop = loop
        val nextLoop = pendingLoop
        if (previousLoop != null && nextLoop == null) hasLoopEnded = true
        loop = nextLoop
        pendingLoop = null
        if (nextLoop != null && (barChangeId != null || previousLoop == null)) {
            loopBar = nextLoop.startBar
            countInBarsLeft = nextLoop.countInBars
            isLoopOver = false
        } else if (nextLoop != null) {
            // A loop that has ended stays ended, unless the one taking over goes round, which it would have by now.
            if (isLoopOver && !nextLoop.isPlayedOnce) {
                isLoopOver = false
                loopBar = 0
            }
            // A song edited shorter than the bar heard has no bar left to play: it ends here rather than going round.
            if (nextLoop.isPlayedOnce && !isLoopOver && loopBar >= nextLoop.bars) {
                isLoopOver = true
                hasLoopJustEnded = true
            }
            loopBar %= nextLoop.bars
        } else {
            isLoopOver = false
        }
        // The bar line a loop played once was to end at may be where a change from the next bar starts it again (a section
        // pressed in its last bar), and is then no end.
        if (!isLoopOver) hasLoopJustEnded = false
        if (barChangeId != null) {
            beatIndex = firstBeat()
            barIndex = 0
            appliedBarChangeId = barChangeId
            pendingBarChangeId = null
            isClickSounding = pending.isClickSounding
        }
        followSpan()
        // The loop keeping its place may play the bar in a shorter meter than the one it took over from: that is a bar
        // line too, passed in the loop coming in.
        if (barChangeId == null && beatIndex >= beatsOfBar()) startNextBar()
    }

    /**
     * One click, with everything about how it sounds taken from the pattern of the moment it was handed out.
     *
     * @param level The level of its beat; a subdivision carries its beat's, so that a muted beat mutes them too.
     * @param barChangeId The last change made from the next bar that placed it, null before the first.
     * @param isSounding Whether the clicks sound: false where the pattern has them off, outside an accompaniment's count-in,
     *   and on a count-in's subdivisions.
     * @param accompanimentBar The bar of the accompaniment's loop it falls in; null without one, and in its count-in.
     * @param hits The accompaniment's hits within its beat, handed out with the beat's own click.
     * @param endsAccompaniment Whether a loop ended as its beat began, by a change that brought none.
     * @param endsPlayedOnce Whether it is the bar line a loop played once ends at, the first tick after its last bar.
     * @param timeSignature The signature of its bar: the loop's span's, or the pattern's.
     * @param bpm The tempo it is placed in, likewise.
     */
    data class Tick(
        val frame: Long,
        val beatIndex: Int,
        val barIndex: Long,
        val level: BeatLevel,
        val isSubdivision: Boolean,
        val sound: MetronomeSound,
        val volume: Float,
        val barChangeId: Int?,
        val isSounding: Boolean = true,
        val accompanimentBar: Int? = null,
        val hits: List<PlacedHit> = emptyList(),
        val endsAccompaniment: Boolean = false,
        val endsPlayedOnce: Boolean = false,
        val timeSignature: TimeSignature,
        val bpm: Int,
    ) {
        /** The beat it is heard as. */
        fun toBeat() = MetronomeBeat(
            beatIndex = beatIndex,
            barIndex = barIndex,
            level = level,
            isSubdivision = isSubdivision,
            accompanimentBar = accompanimentBar,
            isClickSounding = isSounding,
            timeSignature = timeSignature,
            bpm = bpm,
        )

        /** The voice that sounds, or null for a click that only counts. */
        val voice
            get() = when {
                !isSounding || level == BeatLevel.MUTED -> null
                isSubdivision -> ClickVoice.SUBDIVISION
                level == BeatLevel.ACCENT -> ClickVoice.ACCENT
                else -> ClickVoice.NORMAL
            }
    }

    /** An accompaniment's hit, placed at the [frame] it is struck, damped [dampFrames] later (never where null). */
    class PlacedHit(
        val frame: Long,
        val sound: RenderedSound,
        val gain: Float,
        val dampFrames: Int?,
    )

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
    }
}
