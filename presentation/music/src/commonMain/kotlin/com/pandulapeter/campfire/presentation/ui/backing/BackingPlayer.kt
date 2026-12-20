/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.data.model.preferences.BackingCountIn
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.instrument.model.storedChordShapes
import com.pandulapeter.campfire.presentation.ui.metronome.ClickDecisions
import com.pandulapeter.campfire.presentation.ui.tuner.heardReferencePitch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The backing track, a layer of the click's engine beside its clicks (`ui/metronome/CLAUDE.md`, "The backing"): what it
 * plays ([BackingSource]), whether it plays, the beat being heard, and the click's other layer while it does. The one
 * place a backing is started, changed, stopped, and logged.
 *
 * @param clickDecisions Where a start chooses between coming in from silence and joining a playing click, shared with
 *   the click's own play and stop so that the choice follows every press before it.
 * @param clickPattern The pattern the click plays for what is on screen, which a backing is laid over.
 * @param isClickOfItsOwn Whether the screen on top has a click of its own beside the backing (a song's, whose dock plays
 *   and stops it), so that clicks sounding when the song's backing stops play on whichever came first; a backing being
 *   edited, on the Backing screen or over a song, leaves its clicks behind only where it joined a playing click
 *   ([hasJoinedClick]).
 * @param beatLevelsOf The accents the click plays a bar of a time signature with, for a grid in another one.
 * @param arrangingDispatcher Where a loop is arranged: the shape search and the arranging take too long for the main thread.
 * @param arrange Arranges a loop of a source with the stored chord shapes and the reference pitch ([backingLoopOf]).
 * @param onNothingToPlay Says that a start found no chord to play, which ends it before anything is heard; a playing loop
 *   that loses its last chord to an edit stops without it, the edit showing why.
 */
class BackingPlayer(
    private val scope: CoroutineScope,
    private val metronome: Metronome,
    private val clickDecisions: ClickDecisions,
    private val userPreferences: StateFlow<UserPreferences?>,
    private val mixer: StateFlow<BackingMixer>,
    private val clickPattern: () -> MetronomePattern,
    private val isClickOfItsOwn: () -> Boolean,
    private val beatLevelsOf: (TimeSignature) -> List<BeatLevel>,
    private val arrangingDispatcher: CoroutineDispatcher,
    private val arrange: suspend (BackingSource, Map<String, String>, Int) -> BackingLoop?,
    private val onNothingToPlay: () -> Unit,
) {

    /** What to arrange next, numbered so that the same text asked for again after a stop is still a new request. */
    private data class Request(val source: BackingSource, val number: Long)

    private val requests = MutableStateFlow<Request?>(null)
    private var requestCount = 0L

    private val _isPlaying = MutableStateFlow(false)

    /** Whether a backing plays, from [start] (before its loop is arranged) until it stops, however it stops. */
    val isPlaying = _isPlaying.asStateFlow()

    private val _loop = MutableStateFlow<BackingLoop?>(null)

    /** The loop the engine plays, mixed, or null while none does; its tempo and meter map is its accompaniment's `spans`. */
    val loop = _loop.asStateFlow()

    private val _isClickSounding = MutableStateFlow(false)

    /**
     * Whether the backing that plays, or is being arranged, may sound clicks at all ([start]'s `isClickHeard`): the song
     * editor's never do, as nothing there is a metronome.
     */
    private var isClickHeard = true

    /**
     * Whether the loop on the engine came in over a click already playing, which then outlives the backing's stop: the
     * Metronome tab's click still, as far as the navigation's Metronome icon is concerned. Set before the engine is handed
     * the loop, so a reader woken by the engine's playback sees it.
     */
    var hasJoinedClick = false
        private set

    /**
     * Whether the clicks sound under the backing that plays, the click's own layer; while none does, whether they will
     * under the next one started from silence (one joining a playing click sounds it whatever was chosen). Never
     * remembered: every backing ends with its clicks silent, so each one sounds them only when asked for it.
     */
    val isClickSounding = _isClickSounding.asStateFlow()

    private val _heardBeat = MutableStateFlow<MetronomeBeat?>(null)

    /**
     * The last beat of the bar heard while a backing plays (no subdivision), its `accompanimentBar` the loop's bar (null in
     * the count-in), or null while none plays: the playhead's anchor. Each one is new, its `barIndex` counting on.
     */
    val heardBeat = _heardBeat.asStateFlow()

    private val _trackMix = MutableStateFlow(BackingTrackMixes())

    /**
     * The groovebox's mute, solo, and volume per track of each style, which its session changes
     * ([BackingSession.updateTrackMix]): applied to every
     * loop of a style of its own or a built-in, from the next beat, nothing arranged again, except a song's
     * ([start]'s `isTrackMixed`): a song naming a built-in plays it whole, whatever the Backing screen muted in it.
     */
    val trackMix = _trackMix.asStateFlow()

    /**
     * Why the last backing ended, where the engine ended it on its own; null after any other end. Set before [isPlaying]
     * turns false, so a reader woken by that sees it. The player only reports it: what it means is its caller's.
     */
    var interruption: BackingInterruption? = null
        private set

    /** Starts [trackMix] with the volumes kept with the Backing screen's draft, nothing muted or soloed. */
    fun hearVolumesOf(stored: StoredBackingDraft?) {
        if (stored != null) _trackMix.value = BackingTrackMixes.ofVolumes(stored.trackVolumes)
    }

    /** Changes [trackMix], which reaches the loop that plays from the next beat. */
    fun updateTrackMix(change: BackingTrackMixes.() -> BackingTrackMixes) {
        _trackMix.value = _trackMix.value.change()
    }

    /**
     * The loop's bar the backing started at or was last moved to ([start], [moveTo]), handed with every pattern the engine
     * is given while it plays: an update from the next beat made while a move waits for its bar line replaces that move's
     * pattern, and would otherwise take it back. The engine reads it only where the loop starts (`Accompaniment.startBar`).
     */
    private var startBar = 0

    /**
     * Whether the backing that plays ends after the loop's last bar rather than going round ([start]'s `isPlayedOnce`),
     * handed with every pattern as [startBar] is, so that no update makes a song's backing a loop again.
     */
    private var isPlayedOnce = false

    /** Whether [trackMix] reaches the backing that plays ([start]'s `isTrackMixed`), kept as [isPlayedOnce] is. */
    private var isTrackMixed = true

    /** The engine's count of loops played once that reached their end, as far as this player has dealt with them. */
    private var accompanimentEndsSeen = metronome.accompanimentEnds.value

    /** Whether the engine carries a loop of this player's, which is when the click's layer is the backing's to toggle. */
    val isOnEngine get() = _loop.value != null

    /**
     * Plays [text] ([BackingSource]) from silence after the bars this device counts in with (`UserPreferences.backingCountInBars`,
     * none at all where it says so), or from the next bar of a playing click, which counts it in itself. Nothing plays where
     * no chord sounds in the text.
     */
    fun start(text: String) = start(BackingSource(text = text))

    /**
     * Plays [source] as [start] does, from the loop's bar [startBar] (a song's later section), the whole loop played on from
     * there, and, where [isPlayedOnce] (a song, not the groovebox), only to the end of its last bar, where the backing
     * ends by itself as a stop made on that bar line would end it. Where not [isTrackMixed] (a song on its screen), the
     * groovebox's [trackMix] is not heard in it, every track at the device's mixer's level alone. Where not [isClickHeard]
     * (the song editor), no click sounds under it but its count-in, whatever was chosen or plays already.
     */
    fun start(
        source: BackingSource,
        startBar: Int = 0,
        isPlayedOnce: Boolean = false,
        isTrackMixed: Boolean = true,
        isClickHeard: Boolean = true,
    ) {
        if (_isPlaying.value) return update(source)
        _isPlaying.value = true
        this.isClickHeard = isClickHeard
        this.startBar = startBar
        this.isPlayedOnce = isPlayedOnce
        this.isTrackMixed = isTrackMixed
        request(source)
    }

    /**
     * Moves the backing that plays to the loop's bar [startBar] at the next bar line, with no count-in, the player being
     * in time already; one still being arranged starts there instead. Nothing while none plays.
     */
    fun moveTo(startBar: Int) {
        if (!_isPlaying.value) return
        this.startBar = startBar
        val loop = _loop.value ?: return
        println("Backing moved to another bar")
        metronome.update(clickPattern().withBacking(loop, _isClickSounding.value), fromNextBar = true)
    }

    /**
     * Plays [text] instead of what plays, from the next beat, the loop keeping its place and the source what it played
     * the text at (its pitch, its tempo, the style it is limited to); ignored while nothing plays.
     */
    fun update(text: String) {
        requests.value?.let { update(it.source.copy(text = text)) }
    }

    /** Plays [text] as [update] does, limited to [onlyStyle] instead (null for every play), the pitch and tempo kept. */
    fun update(text: String, onlyStyle: OnlyStyle?) {
        requests.value?.let { update(it.source.copy(text = text, onlyStyle = onlyStyle)) }
    }

    fun update(source: BackingSource) {
        if (_isPlaying.value) request(source)
    }

    /**
     * Stops the backing, the engine with it, unless its clicks sound and are a click of their own: one the backing joined,
     * or, for a song's backing played on its screen, the song's click whichever came first ([isClickOfItsOwn]), which
     * plays on. Anywhere a style is edited (the Backing screen, the editor, a song's style sheet) a click the player
     * sounded under a backing started from silence is the backing's own layer and goes with it: nothing there but the
     * backing's own controls could stop it.
     */
    fun stop() {
        if (!_isPlaying.value) return
        val loop = _loop.value
        val isClickSounding = _isClickSounding.value
        val hasClickOfItsOwn = hasJoinedClick || (!isTrackMixed && isClickOfItsOwn())
        end()
        println("Backing stopped")
        when {
            loop == null -> Unit
            isClickSounding && hasClickOfItsOwn -> metronome.update(clickPattern(), fromNextBar = false)
            else -> metronome.stop()
        }
    }

    /**
     * Ends a backing still being arranged, which the engine does not carry yet: its screen is left before the loop is
     * ready, and the stop of an engine that is not playing says nothing. One on the engine ends with the engine's stop.
     */
    fun cancelPendingStart() {
        if (_isPlaying.value && !isOnEngine) {
            println("Backing stopped before it started")
            end()
        }
    }

    /**
     * Sounds or silences the clicks under the backing on the running clock, the backing playing on; while none is on the
     * engine, chooses whether they will sound under the next one. A click playing while the backing is still being arranged
     * is stopped instead, the backing then coming in from silence. Nothing under a backing that sounds no click.
     */
    fun toggleClick() {
        if (_isPlaying.value && !isClickHeard) return
        if (!_isPlaying.value || isOnEngine) return toggleClickLayer()
        clickDecisions.press { playback ->
            when {
                isOnEngine -> toggleClickLayer()
                playback is MetronomePlayback.Playing -> metronome.stop()
                // Stopped while the press waited, the backing leaves it nothing to choose: no click may start after that stop.
                _isPlaying.value -> toggleClickLayer()
            }
        }
    }

    /**
     * Silences the clicks of a backing that plays, one being arranged included, the backing playing on: the song's click
     * switched off in the Preferences sheet, which leaves the clicks no control on screen while the backing keeps its own.
     * A click playing while the backing is still being arranged, or left playing by a backing that ended meanwhile, is
     * stopped (the backing then comes in from silence, as [toggleClick]'s own branch does).
     */
    fun silenceClick() = clickDecisions.press { playback ->
        when {
            isOnEngine -> if (_isClickSounding.value) toggleClickLayer()
            else -> {
                // Forgotten in both cases: a click chosen before would else sound under the backing that comes in from silence.
                _isClickSounding.value = false
                if (playback is MetronomePlayback.Playing) metronome.stop()
            }
        }
    }

    private fun toggleClickLayer() {
        val isClickSounding = !_isClickSounding.value
        _isClickSounding.value = isClickSounding
        println(if (isClickSounding) "Backing click sounded" else "Backing click silenced")
        val loop = _loop.value ?: return
        metronome.update(clickPattern().withBacking(loop, isClickSounding), fromNextBar = false)
    }

    /**
     * [pattern], the click's for what is on screen, with the backing laid over it where one is on the engine: the grid's
     * tempo and time signature, the loop, and the clicks sounding or not. Unchanged where none is.
     */
    fun playedPattern(pattern: MetronomePattern) = _loop.value?.let { pattern.withBacking(it, _isClickSounding.value) } ?: pattern

    private fun request(source: BackingSource) {
        requests.value = Request(source, ++requestCount)
    }

    private fun end(interruption: BackingInterruption? = null) {
        this.interruption = interruption
        _isPlaying.value = false
        _loop.value = null
        _isClickSounding.value = false
        isClickHeard = true
        hasJoinedClick = false
        startBar = 0
        isPlayedOnce = false
        isTrackMixed = true
        _heardBeat.value = null
        requests.value = null
    }

    /**
     * The pattern with [loop] laid over it, in the tempo and time signature of the span the loop starts in (its map times
     * every bar of it; the pattern's is what the click shows and accents its own signature with).
     */
    private fun MetronomePattern.withBacking(loop: BackingLoop, isClickSounding: Boolean, countInBars: Int = 0): MetronomePattern {
        val span = loop.accompaniment.spanAt(startBar)
        val spanTimeSignature = span?.timeSignature ?: timeSignature
        return copy(
            bpm = span?.bpm ?: bpm,
            timeSignature = spanTimeSignature,
            beatLevels = if (timeSignature == spanTimeSignature) beatLevels else beatLevelsOf(spanTimeSignature),
            accompaniment = loop.accompaniment.copy(countInBars = countInBars, startBar = startBar, isPlayedOnce = isPlayedOnce),
            isClickSounding = isClickSounding,
        )
    }

    /**
     * Hands the engine a loop just arranged: a start, a join, or an update of the one it plays, [playback] being the
     * engine's as every call before this one left it ([ClickDecisions]).
     */
    private fun apply(arranged: BackingLoop?, playback: MetronomePlayback) {
        if (!_isPlaying.value) return
        if (arranged == null) {
            val wasOnEngine = isOnEngine
            println("Backing stopped: no chord to play")
            if (wasOnEngine) {
                stop()
            } else {
                end()
                onNothingToPlay()
            }
            return
        }
        val loop = arranged.copy(accompaniment = arranged.mixedBy(mixer.value, heardTrackMix(_trackMix.value)))
        if (isOnEngine) {
            _loop.value = loop
            metronome.update(clickPattern().withBacking(loop, _isClickSounding.value), fromNextBar = false)
            return
        }
        // A click already playing counted the player in and goes on sounding; the backing comes in on its next bar. From
        // silence the engine counts in the bars the player asked for, with the clicks heard for those bars alone.
        val isJoiningClick = playback is MetronomePlayback.Playing
        val countInBars = if (isJoiningClick) 0 else countInBars()
        val isClickSounding = isClickHeard && (isJoiningClick || _isClickSounding.value)
        _isClickSounding.value = isClickSounding
        hasJoinedClick = isJoiningClick
        _loop.value = loop
        println(
            "Backing started: ${loop.styleKind.name.lowercase()} style, ${loop.accompaniment.spans.map { it.timeSignature }.distinct().joinToString()}, " +
                "${loop.accompaniment.bars} bars, " +
                (if (isJoiningClick) "joining the click" else "$countInBars bars counted in") +
                if (startBar != 0) ", from bar $startBar" else "",
        )
        val pattern = clickPattern().withBacking(loop, isClickSounding, countInBars = countInBars)
        if (isJoiningClick) metronome.update(pattern, fromNextBar = true) else metronome.start(pattern)
    }

    private fun heardTrackMix(trackMix: BackingTrackMixes) = if (isTrackMixed) trackMix else BackingTrackMixes()

    private fun countInBars() = (userPreferences.value?.backingCountInBars ?: BackingCountIn.DEFAULT_BARS).coerceIn(BackingCountIn.BARS)

    private fun referencePitch() = userPreferences.value.heardReferencePitch()

    private fun startArranging() = scope.launch {
        // Only the latest request is arranged: edits faster than a loop arranges replace one another.
        requests.collectLatest { request ->
            request ?: return@collectLatest
            val storedShapes = userPreferences.value?.storedChordShapes(ChordTuning.GUITAR).orEmpty()
            // The draft is kept, so a text the parser or the arranger cannot take (a stack overflow on the JVM is an Error)
            // would fail every later Play too: it ends as a text with no grid does.
            val arranged = try {
                withContext(arrangingDispatcher) { arrange(request.source, storedShapes, referencePitch()) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Throwable) {
                println("Backing could not be arranged: ${exception::class.simpleName}")
                null
            }
            clickDecisions.decide { playback -> if (requests.value == request) apply(arranged, playback) }
        }
    }

    /** A fader, a mute, or a solo, of the device's mixer or the groovebox's, reaches the loop that plays from the next beat, nothing arranged again. */
    private fun startFollowingMixer() = scope.launch {
        combine(mixer, _trackMix, ::Pair).drop(1).collect { (mixer, trackMix) ->
            val loop = _loop.value ?: return@collect
            val mixed = loop.copy(accompaniment = loop.mixedBy(mixer, heardTrackMix(trackMix)))
            _loop.value = mixed
            metronome.update(clickPattern().withBacking(mixed, _isClickSounding.value), fromNextBar = false)
        }
    }

    /**
     * Ends the backing with the engine: a stop of the click's (its screen left, the media session's Stop, the app gone
     * silent in the background) or one on its own (a call, the output gone) stops both layers, the latter leaving its
     * reason and the bar heard as the [interruption].
     */
    private fun startFollowingEngine() = scope.launch {
        metronome.playback.collect { playback ->
            if (endIfPlayedOut()) return@collect
            if (playback !is MetronomePlayback.Stopped || !isOnEngine) return@collect
            // A stop seen late may be one made before the loop on the engine was started, the start not shown yet.
            clickDecisions.decide { settled ->
                if (settled is MetronomePlayback.Stopped && isOnEngine) {
                    println("Backing stopped with the engine${settled.reason?.let { " ($it)" }.orEmpty()}")
                    end(settled.reason?.let { BackingInterruption(it, _heardBeat.value?.accompanimentBar) })
                }
            }
        }
    }

    private fun startFollowingBeats() = scope.launch {
        metronome.beats.collect { beat ->
            if (endIfPlayedOut()) return@collect
            if (isOnEngine && !beat.isSubdivision) _heardBeat.value = beat
        }
    }

    private fun startFollowingEnds() = scope.launch { metronome.accompanimentEnds.collect { endIfPlayedOut() } }

    /**
     * Ends the backing once the engine has heard its loop played once reach its end, as [stop] would on that bar line:
     * the engine has already stopped, or played on with the clicks of their own that sound, which then go back to the
     * click's own pattern. Read first by whichever of the engine's flows wakes this player, since the engine counts the end
     * before it shows anything of it, so the end is never taken for a stop nor the bar line after it for a beat of the
     * backing. Answers whether there was an end to deal with.
     */
    private fun endIfPlayedOut(): Boolean {
        val ends = metronome.accompanimentEnds.value
        if (ends == accompanimentEndsSeen) return false
        accompanimentEndsSeen = ends
        if (!isOnEngine) return false
        end()
        println("Backing ended by itself")
        if (metronome.playback.value is MetronomePlayback.Playing) metronome.update(clickPattern(), fromNextBar = false)
        return true
    }

    /**
     * The engine outlives the view model (an Android activity destroyed without finishing), so a backing an earlier player
     * started may still be playing. It cannot be taken over: its text, its track mix, and its style's instruments went with
     * that player, and left alone it would be heard under a screen showing Play and be dropped by the next click change.
     * A plain click is left playing.
     */
    private fun stopOrphanedBacking() {
        val playback = metronome.playback.value as? MetronomePlayback.Playing ?: return
        if ((playback.pendingPattern ?: playback.pattern).accompaniment != null) {
            println("Backing stopped: left by an earlier view model")
            metronome.stop()
        }
    }

    init {
        stopOrphanedBacking()
        startArranging()
        startFollowingMixer()
        startFollowingEngine()
        startFollowingBeats()
        startFollowingEnds()
    }
}
