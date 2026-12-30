/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.PlayableTab
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MediaSessionState
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.PhrasePlayback
import com.pandulapeter.campfire.metronome.api.model.mediaSessionStates
import com.pandulapeter.campfire.metronome.implementation.AccompanimentRenderer
import com.pandulapeter.campfire.metronome.implementation.MetronomeEngine
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingSection
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.openTunerSheet
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.tuner.api.Tuner
import com.pandulapeter.campfire.tuner.api.model.TunerListening
import com.pandulapeter.campfire.tuner.implementation.TunerEngine
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.dsl.module

/**
 * One run of [steps] over the app's own view model and the real engines of the metronome and the tuner, their threads
 * late and their devices slow as [seed] says ([LateThread], [SimulatedAudio]), against what the player asked for: whether
 * a click, a backing, and a tone are to sound, by the presses alone. Where the two may differ rightly (a press made while
 * the audio was being lost, a song just about to end by itself) nothing is claimed until everything has settled again.
 *
 * @param counts How often each action was made, and each outcome compared.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class SoundSimulation(seed: Long, private val steps: List<SoundStep>, private val counts: MutableMap<String, Int>) {
    private val main = VirtualMain()
    private val random = Random(seed)
    private val audio = SimulatedAudio(main, random)
    private val metronomeThread = LateThread(main, random).also { audio.speaker.engineThread = it }
    private val tunerThread = LateThread(main, random).also { audio.toneSpeaker.engineThread = it }
    private val arrangingThread = LateThread(main, random)
    private val engineScope = CoroutineScope(SupervisorJob())
    private val metronome = MetronomeEngine(
        output = audio.speaker,
        scope = engineScope,
        dispatcher = metronomeThread,
        createRenderer = { sampleRate -> AccompanimentRenderer(sampleRate, main.scheduler.timeSource) },
    )
    private val tuner = TunerEngine(audio.microphone, audio.toneSpeaker, engineScope, tunerThread, main.scheduler.timeSource)

    private lateinit var app: HeadlessApp
    private val viewModel: CampfireViewModel get() = app.viewModel
    private val controller get() = viewModel.metronomeController
    private val now get() = main.scheduler.currentTime

    private var places = listOf(SoundPlace.SONGS)
    private var page = 0
    private var refusalsSeen = 0

    /** What the presses made so far ask to sound, of which nothing is said for now where it is not claimed. */
    private var isClickAsked: Claim = Claim.NO
    private var backingAsked: BackingAsked? = null
    private var toneAsked: Int? = null
    private var isToneClaimed = true
    private var isBackingClaimed = true

    /** When the click was last brought in under a backing, which it goes with where that stops before the click is heard. */
    private var clickBroughtUnderBackingAt: Long? = null

    fun run() = main.use {
        try {
            val engines = module {
                single<Metronome> { metronome }
                single<Tuner> { tuner }
            }
            runHeadlessApp(main, songs = SONGS.associate { it.fileName to it.text }, extraFakes = listOf(engines)) {
                app = this
                followMediaSession()
                arrangeOn(arrangingThread)
                viewModel.metronomeController.backingDraft.run { awaitUntil("the draft was read") { text.value != null } }
                viewModel.metronomeController.backingDraft.update { DRAFT }
                steps.forEach { step ->
                    if (places.last() in step.action.places) {
                        pass(step.waitMillis)
                        checkQuiet()
                        checkMediaSession()
                        perform(step)
                        checkMediaSession()
                        noteQuiet()
                        countOf(step.action.name)
                    }
                }
                settle()
                while (places.last().isSheet) perform(SoundStep(SoundAction.CLOSE_SHEET, waitMillis = 0, pick = 0))
                perform(SoundStep(SoundAction.GO_TO_SONGS, waitMillis = 0, pick = 0))
                settle()
            }
        } finally {
            engineScope.cancel()
        }
    }

    /** Has the player's loops arranged on [thread] rather than on a real one, so that a start is as late as it says. */
    private fun arrangeOn(thread: CoroutineDispatcher) = BackingPlayer::class.java.getDeclaredField("arrangingDispatcher")
        .apply { isAccessible = true }
        .set(viewModel.metronomeController.backingPlayer, thread)

    /** Since when nothing at all is asked for, null while anything is, or may be. */
    private var quietSince: Long? = null

    private fun noteQuiet() {
        val isAnythingAsked = isClickAsked != Claim.NO || backingAsked != null || !isBackingClaimed || phraseAskedAt != null || !isPhraseClaimed
        quietSince = if (isAnythingAsked) null else quietSince ?: now
    }

    /** Nothing is heard past the time a stop takes to die away: not even for a while, on its way to being given back. */
    private fun checkQuiet() {
        val since = quietSince ?: return
        if (audio.stalls > 0 || audio.refusals != refusalsSeen) return
        check(audio.speaker.lastHeardAt < since + LONGEST_ENDING_MILLIS, "something was heard ${audio.speaker.lastHeardAt - since} after its stop")
        if (now > since + LONGEST_ENDING_MILLIS) countOf("quiet")
    }

    private fun perform(step: SoundStep) {
        when (step.action) {
            SoundAction.CLICK -> pressClick()
            SoundAction.BACKING -> pressBacking()
            SoundAction.BACKING_STOP -> stopBacking()
            SoundAction.SECTION -> pressSection()
            SoundAction.TAB -> pressTab(SONGS[page].tabs[step.pick % SONGS[page].tabs.size])
            SoundAction.PAGE -> turnPage()
            SoundAction.PHRASE -> pressPhrase()
            SoundAction.TONE -> pressTone(TONES[step.pick % TONES.size])
            SoundAction.REFERENCE_PITCH -> viewModel.tunerController.updateTunerSettings { copy(referencePitch = REFERENCE_PITCHES[step.pick % REFERENCE_PITCHES.size]) }
            SoundAction.CLOSE_SHEET, SoundAction.OPEN_SCALE, SoundAction.OPEN_CHORD, SoundAction.OPEN_TUNER_SHEET, SoundAction.OPEN_EXPORT -> openSheet(step.action)
            SoundAction.GO_TO_SONGS -> leaveTo(step.action) { viewModel.navigator.selectTopLevelDestination(CampfireDestination.Songs) }
            SoundAction.GO_TO_SONG -> leaveTo(step.action) { openSong(step.pick % SONGS.size) }
            SoundAction.GO_TO_METRONOME -> leaveTo(step.action) { viewModel.navigator.selectTopLevelDestination(CampfireDestination.Metronome) }
            SoundAction.GO_TO_BACKING -> leaveTo(step.action) { viewModel.navigator.selectTopLevelDestination(CampfireDestination.Backing) }
            SoundAction.GO_TO_TUNER -> leaveTo(step.action) { viewModel.navigator.selectTopLevelDestination(CampfireDestination.Tuner) }
            SoundAction.LOSE_AUDIO -> loseAudio(step.pick)
            SoundAction.STALL -> audio.speaker.stall(millis = 100L + step.pick * 20)
            SoundAction.HIDE_APP -> hideApp()
            SoundAction.SETTLE -> settle()
        }
    }

    private fun pressClick() {
        val isUnderBacking = controller.backingPlayer.isPlaying.value
        controller.toggleMetronomeOrLayer()
        isClickAsked = if (isBackingEnding()) Claim.NONE else !isClickAsked
        clickBroughtUnderBackingAt = now.takeIf { isClickAsked == Claim.YES && isUnderBacking }
    }

    /**
     * Whether a backing shows as playing while its stop, or its own end, is on its way: nothing is claimed of a press made
     * then, which may be decided on either side of it.
     */
    private fun isBackingEnding() =
        controller.backingPlayer.isPlaying.value && backingAsked?.stateAt(now + LONGEST_UNDECIDED_MILLIS, audio.stalls) != BackingState.PLAYS

    /** The Backing screen's click button is its player's; anywhere else it is the metronome's. */
    private fun MetronomeController.toggleMetronomeOrLayer() =
        if (places.last() == SoundPlace.BACKING) backingPlayer.toggleClick() else toggleMetronome()

    private fun pressBacking() {
        if (places.last() == SoundPlace.BACKING) {
            val isShown = controller.backingPlayer.isPlaying.value
            controller.backingSession.toggle()
            if (isShown) endBacking() else backingAsked = BackingAsked(fileName = null, since = now, fromBar = 0)
        } else {
            val song = SONGS[page]
            if (isShownPlaying(song)) {
                noteWhetherClickGoes()
                controller.songBackingPlayback.pause(song.fileName)
                endBacking()
            } else {
                val pause = controller.songBackingPlayback.paused.value?.takeIf { it.fileName == song.fileName }
                controller.songBackingPlayback.playOrResume(song.fileName, song.text, song.playback, tabs = null, section = song.first, holdsPause = true)
                backingAsked = BackingAsked(song.fileName, since = now, fromBar = pause?.bar ?: 0)
            }
        }
        isBackingClaimed = true
    }

    private fun stopBacking() {
        val song = SONGS[page]
        if (isShownPlaying(song)) {
            noteWhetherClickGoes()
            endBacking()
        }
        controller.songBackingPlayback.stop(song.fileName)
        isBackingClaimed = true
    }

    private fun pressSection() {
        val song = SONGS[page]
        val isEnding = isBackingEnding()
        controller.songBackingPlayback.play(song.fileName, song.text, song.playback, tabs = null, section = song.last, holdsPause = true)
        backingAsked = BackingAsked(song.fileName, since = now, fromBar = song.last.firstBar)
        isBackingClaimed = !isEnding
    }

    private fun pressTab(tab: PlayableTab) {
        val song = SONGS[page]
        val playback = controller.songBackingPlayback
        if (isShownPlaying(song) && playback.tab.value == tab.environment) return stopBacking()
        if (controller.backingPlayer.isPlaying.value) countOf("tab in a loop’s place")
        playback.playTab(song.fileName, song.text, song.playback, GUITAR, tab)
        backingAsked = BackingAsked(song.fileName, since = now, fromBar = 0, isTabAlone = true)
        isBackingClaimed = true
    }

    /**
     * Follows what the media session shows as each platform does: an end takes the controls away and lets Android close
     * the app, so none may come while a song's backing is asked for, between the loop pressed and the one it takes the
     * place of included.
     */
    private fun followMediaSession() = CoroutineScope(engineScope.coroutineContext + Dispatchers.Main.immediate).launch {
        mediaSessionStates(metronome.playback, metronome.pauseState).collect { state ->
            val asked = backingAsked?.takeIf { places == listOf(SoundPlace.SONG) && isBackingClaimed && audio.refusals == refusalsSeen } ?: return@collect
            if (state == MediaSessionState.ENDED && asked.fileName != null && asked.stateAt(now, audio.stalls) == BackingState.PLAYS) endedUnder = asked to now
        }
    }

    /** What was asked for as the media session last ended, and when, which is wrong unless a press just made has taken it back. */
    private var endedUnder: Pair<BackingAsked, Long>? = null

    private fun checkMediaSession() {
        val (asked, endedAt) = endedUnder ?: return
        endedUnder = null
        check(asked !== backingAsked, "the media session ended at $endedAt, under the backing asked for")
    }

    private fun isShownPlaying(song: PlayedSong) = controller.songBackingPlayback.song.value == song.fileName && controller.backingPlayer.isPlaying.value

    /** A click brought in for a backing that never sounded it goes with it; one of its own plays on. */
    private fun noteWhetherClickGoes() {
        val broughtAt = clickBroughtUnderBackingAt ?: return
        if (!controller.backingPlayer.isOnEngine || now - broughtAt < LONGEST_UNDECIDED_MILLIS) isClickAsked = Claim.NONE
    }

    private fun endBacking() {
        backingAsked = null
        // The Backing screen's click is a layer of its backing.
        if (places.last() == SoundPlace.BACKING) isClickAsked = Claim.NO
    }

    /** What song details does as its pager moves to the other song and settles there. */
    private fun turnPage() {
        page = 1 - page
        val destination = viewModel.navigator.backStack.last() as CampfireDestination.SongDetails
        controller.onSongDetailsPageChanged(destination, SONGS[page].fileName, timing = null)
        app.pass(PAGE_MILLIS)
        viewModel.navigator.onSongDetailsPageSettled(destination, SONGS[page].fileName)
        if (backingAsked != null) {
            noteWhetherClickGoes()
            endBacking()
        }
        controller.songBackingPlayback.stopUnless(SONGS[page].fileName)
    }

    private fun pressPhrase() {
        val player = controller.phrasePlayer
        val isShown = if (places.last() == SoundPlace.SCALE_SHEET) player.playingScaleNote.value != null else player.isChordPlaying.value
        // Nothing is claimed of a sheet's button pressed again before the engine plays or stops what it was pressed for.
        if (isShown != (metronome.phrase.value is PhrasePlayback.Playing)) isPhraseClaimed = false
        if (places.last() == SoundPlace.SCALE_SHEET) player.toggleScale(SCALE) else player.toggleChord(CHORD, ChordTuning.GUITAR, capo = 0)
        phraseAskedAt = if (isShown) null else now
        countOf(if (isShown) "phrase stopped" else "phrase played")
    }

    /** When the phrase that is to sound was asked for, null once it was stopped. */
    private var phraseAskedAt: Long? = null
    private var isPhraseClaimed = true

    private fun silencePhrase() {
        phraseAskedAt = null
        isPhraseClaimed = true
    }

    private fun pressTone(note: Int) {
        viewModel.tunerController.toggleTunerTone(note)
        toneAsked = note.takeIf { toneAsked != note }
    }

    private fun openSheet(action: SoundAction) {
        val dialogs = viewModel.dialogHost
        val from = places.last()
        when (action) {
            SoundAction.OPEN_SCALE -> dialogs.showDialog(DialogType.Scale(scaleId = "major", rootName = "C"))
            SoundAction.OPEN_CHORD -> dialogs.showDialog(DialogType.ChordShape(songOf(page), setlistFileName = null, chordName = "C"))
            SoundAction.OPEN_TUNER_SHEET -> viewModel.openTunerSheet()
            SoundAction.OPEN_EXPORT -> dialogs.showDialog(DialogType.Export(song = songOf(page)))
            else -> dialogs.dismissDialog()
        }
        places = listOf(places.first()) + dialogs.openDialogs.value.map(::placeOf)
        if (from == SoundPlace.SCALE_SHEET || from == SoundPlace.CHORD_SHEET) silencePhrase()
        if (from == SoundPlace.TUNER_SHEET) silenceTuner()
        if (places.last() == SoundPlace.TUNER_SHEET || places.last() == SoundPlace.EXPORT_SHEET) silence()
        if (places.last() == SoundPlace.TUNER_SHEET) listen()
    }

    private fun placeOf(dialog: DialogType) = when (dialog) {
        is DialogType.Scale -> SoundPlace.SCALE_SHEET
        is DialogType.ChordShape -> SoundPlace.CHORD_SHEET
        is DialogType.Tuner -> SoundPlace.TUNER_SHEET
        else -> SoundPlace.EXPORT_SHEET
    }

    private fun songOf(page: Int): Song = viewModel.libraryState.allSongs.value.first { it.fileName == SONGS[page].fileName }

    private fun openSong(page: Int) {
        this.page = page
        viewModel.navigator.openReportedSong(SONGS.map(PlayedSong::fileName), index = page)
    }

    /** Leaves the screen for another, whose own effects go a moment later, as the screens' transition ends. */
    private fun leaveTo(action: SoundAction, navigate: () -> Unit) {
        val from = places.first()
        // The clicks chosen for a backing not started are put back: nothing is claimed of where that choice goes.
        if (from == SoundPlace.BACKING && controller.backingPlayer.run { !isPlaying.value && isClickSounding.value }) controller.backingPlayer.toggleClick()
        navigate()
        places = places.after(action)
        if (from != places.first()) {
            silence()
            silenceTuner()
            silencePhrase()
        }
        app.pass(random.nextLong(TRANSITION_MILLIS))
        if (from == SoundPlace.SONG && places.first() != SoundPlace.SONG) controller.songBackingPlayback.forgetPause()
        if (from == SoundPlace.TUNER && places.first() != SoundPlace.TUNER) viewModel.tunerController.setTunerListening(false)
        if (places.last() == SoundPlace.TUNER) listen()
    }

    private fun listen() {
        app.pass(FRAME_MILLIS)
        viewModel.tunerController.setTunerListening(true)
    }

    private fun silence() {
        isClickAsked = Claim.NO
        backingAsked = null
        isBackingClaimed = true
    }

    private fun silenceTuner() {
        toneAsked = null
        isToneClaimed = true
    }

    private fun loseAudio(pick: Int) {
        settle()
        val reason = if (pick % 2 == 0) MetronomeStopReason.AUDIO_INTERRUPTED else MetronomeStopReason.OUTPUT_DISCONNECTED
        if (audio.speaker.isOpen) countOf("audio lost")
        if (metronome.playback.value is MetronomePlayback.Playing) silence()
        audio.speaker.lose(reason)
        audio.toneSpeaker.lose()
        app.pass(LOSS_MILLIS)
        silenceTuner()
        phraseAskedAt = null
    }

    /** Out of sight and back: the sheets' phrases and the tuner stop, the click and the backing play on. */
    private fun hideApp() {
        controller.onAppStopped(areBeatsFeltInBackground = false)
        controller.phrasePlayer.stop()
        silencePhrase()
        val isTunerShown = places.last() == SoundPlace.TUNER || places.last() == SoundPlace.TUNER_SHEET
        if (isTunerShown) {
            viewModel.tunerController.setTunerListening(false)
            silenceTuner()
        }
        app.pass(FRAME_MILLIS)
        controller.onAppStarted()
        if (isTunerShown) viewModel.tunerController.setTunerListening(true)
    }

    /** Waits until nothing asked for can still be on its way, and compares what plays with what was asked for. */
    private fun settle() {
        app.pass(SETTLE_MILLIS)
        // A song's backing that has just ended by itself is given the time its last chord rings.
        if (metronome.playback.value !is MetronomePlayback.Playing) app.pass(SETTLE_MILLIS)
        checkQuiet()
        if (audio.refusals != refusalsSeen) {
            quietSince = null
            // What was refused cannot sound, and a press made meanwhile may have found either.
            refusalsSeen = audio.refusals
            isClickAsked = Claim.NONE
            isBackingClaimed = false
            isToneClaimed = false
        }
        compareClickAndBacking()
        comparePhrase()
        compareTuner()
        compareSilence()
        audio.misuses.firstOrNull()?.let { check(false, it) }
        countOf(SETTLED)
    }

    private fun compareClickAndBacking() {
        val playing = metronome.playback.value as? MetronomePlayback.Playing
        val isBackingPlaying = playing?.pattern?.accompaniment != null
        val isClickPlaying = playing?.pattern?.isClickSounding == true
        val chosen = places.last() == SoundPlace.BACKING && !controller.backingPlayer.isPlaying.value && controller.backingPlayer.isClickSounding.value
        when (backingAsked?.stateAt(now, audio.stalls)) {
            null -> if (isBackingClaimed) check(!isBackingPlaying, "a backing plays, and none was asked for")
            BackingState.PLAYS -> if (isBackingClaimed) check(isBackingPlaying, "the backing asked for does not play")
            BackingState.MAY_HAVE_ENDED -> Unit
            BackingState.HAS_ENDED -> check(!isBackingPlaying, "the song's backing plays on after its last bar")
        }
        if (!isBackingPlaying) backingAsked = null
        if (isBackingPlaying && backingAsked == null) {
            backingAsked = controller.songBackingPlayback.run { BackingAsked(song.value, since = now, fromBar = 0, isTabAlone = tab.value != null) }
        }
        isBackingClaimed = true
        if (isClickAsked != Claim.NONE) countOf("click claimed")
        when (isClickAsked) {
            Claim.YES -> check(isClickPlaying || chosen, "the click asked for does not play")
            Claim.NO -> check(!isClickPlaying && !chosen, "a click plays, and none was asked for")
            Claim.NONE -> Unit
        }
        isClickAsked = if (isClickPlaying || chosen) Claim.YES else Claim.NO
        clickBroughtUnderBackingAt = null
        check(playing == null || isClickPlaying || isBackingPlaying, "the metronome plays with nothing to hear")
        check(controller.backingPlayer.isPlaying.value == isBackingPlaying, "the backing's button shows ${controller.backingPlayer.isPlaying.value}")
        if (places.first() == SoundPlace.SONG && isBackingPlaying) {
            check(controller.songBackingPlayback.song.value == SONGS[page].fileName, "the song shown is not the one whose backing plays")
        }
        if (playing != null) {
            check(playing.pendingPattern == null || audio.stalls > 0, "a change still waits for its bar")
            if (places.first() == SoundPlace.SONG) check(playing.pattern.bpm == SONGS[page].bpm, "${playing.pattern.bpm} bpm is played over a song at ${SONGS[page].bpm}")
            check(audio.speaker.lastHeardAt >= now - LONGEST_SILENCE_MILLIS || audio.stalls > 0, "what plays is not heard")
            countOf(if (isBackingPlaying) "backing heard" else "click heard")
        }
    }

    private fun comparePhrase() {
        if (!isPhraseClaimed) return
        val askedAt = phraseAskedAt
        if (askedAt == null) {
            check(controller.phrasePlayer.run { playingScaleNote.value == null && !isChordPlaying.value }, "a phrase's button shows it playing after its stop")
        } else if (audio.speaker.lastHeardAt >= askedAt) {
            countOf("phrase heard")
        } else {
            check(!isBackingClaimed || audio.refusals > 0 || audio.stalls > 0, "the phrase asked for was never heard")
        }
    }

    private fun compareTuner() {
        val isTunerShown = places.last() == SoundPlace.TUNER || places.last() == SoundPlace.TUNER_SHEET
        val tone = tuner.state.value.tone
        if (isToneClaimed) {
            check(tone == toneAsked, "the tuner's tone is $tone, and $toneAsked was asked for")
            countOf("tone claimed")
        }
        if (!isTunerShown) check(tone == null, "a tone sounds with no tuner shown")
        toneAsked = tone
        isToneClaimed = true
        check(audio.toneSpeaker.isPlaying == (tone != null), "the tone's speaker plays: ${audio.toneSpeaker.isPlaying}, its button shows $tone")
        if (tone != null) {
            countOf("tone heard")
            check(!audio.speaker.isOpen, "a tone sounds over the metronome's output")
        }
        if (isTunerShown) {
            if (audio.refusals == 0) check(audio.microphone.isOpen, "the tuner shown does not listen")
        } else {
            check(!audio.microphone.isOpen, "the microphone is open with no tuner shown")
            check(tuner.state.value.listening is TunerListening.Stopped, "the tuner says it listens with none shown")
        }
        if (audio.microphone.isOpen) countOf("microphone open")
    }

    /** Nothing is held and nothing heard once nothing is asked for: the last sound was the ending of what was stopped. */
    private fun compareSilence() {
        val isPhraseAsked = phraseAskedAt != null || !isPhraseClaimed
        if (metronome.playback.value is MetronomePlayback.Playing || isPhraseAsked) return
        check(audio.speaker.lastHeardAt < now - SILENT_MILLIS, "something sounds with nothing playing")
        check(!audio.speaker.isOpen, "the metronome's output is open with nothing playing")
        if (tuner.state.value.tone == null && !audio.microphone.isOpen) {
            check(!audio.isSessionActive, "the audio session is held with nothing using it")
            countOf("session given back")
        }
    }

    private fun check(isRight: Boolean, wrong: String) {
        if (!isRight) throw AssertionError("At ${places.joinToString(" under ")}, $now ms: $wrong")
    }

    private fun countOf(name: String) {
        counts[name] = (counts[name] ?: 0) + 1
    }

    /** What the presses say of the click: to sound, not to, or nothing for now. */
    private enum class Claim {
        YES,
        NO,
        NONE,
        ;

        operator fun not() = when (this) {
            YES -> NO
            NO -> YES
            NONE -> NONE
        }
    }

    private enum class BackingState { PLAYS, MAY_HAVE_ENDED, HAS_ENDED }

    /** A backing asked for at [since] from [fromBar] of [fileName]'s, or of the Backing screen's loop, which never ends, as a tab alone does not. */
    private data class BackingAsked(val fileName: String?, val since: Long, val fromBar: Int, val isTabAlone: Boolean = false) {

        fun stateAt(now: Long, stalls: Int): BackingState {
            val song = SONGS.firstOrNull { it.fileName == fileName && !isTabAlone } ?: return BackingState.PLAYS
            val barMillis = 4 * 60_000L / song.bpm
            val shortest = (song.bars - fromBar) * barMillis
            return when {
                now - since < shortest -> BackingState.PLAYS
                stalls == 0 && now - since > shortest + barMillis * MOST_BARS_BEFORE + SETTLE_MILLIS -> BackingState.HAS_ENDED
                else -> BackingState.MAY_HAVE_ENDED
            }
        }
    }

    private class PlayedSong(val fileName: String, val bpm: Int, bars: Pair<Int, Int>) {
        val bars = bars.first + bars.second
        val first = SongBackingSection(environments = listOf(0), firstBar = 0)
        val last = SongBackingSection(environments = listOf(1), firstBar = bars.first)
        val playback = SongPlayback(
            transposition = 0,
            capo = EffectiveCapo(fret = 0, songFret = 0),
            tempo = EffectiveTempo(bpm = bpm, source = EffectiveTempo.Source.FILE, songBpm = bpm),
        )
        val text = (
            listOf("{title: ${fileName.substringBefore('.')}}", "{tempo: $bpm}", "{time: 4/4}") + STYLE +
                gridOf("Verse", bars.first) + gridOf("Chorus", bars.second) + tabOf("Riff", fret = 0) + tabOf("Lick", fret = 2)
            ).joinToString("\n")
        val tabs = ChordProTabPlayback.tabsOf(ChordProParser.parse(text), GUITAR)
    }

    companion object {
        const val SETTLED = "settled"

        /** What a run is to have done at least once over all its seeds, besides every [SoundAction]. */
        val OUTCOMES = listOf(
            "audio lost", "backing heard", "click claimed", "click heard", "microphone open", "phrase heard", "phrase played", "phrase stopped", "quiet",
            "session given back", "tab in a loop’s place", "tone claimed", "tone heard",
        )
        private val STYLE = listOf(
            "{x_campfire_style: Test}",
            "{x_campfire_start_of_style: label=\"Test\" time=\"4/4\"}",
            "{x_campfire_track: bass: R . 5 .}",
            "{x_campfire_end_of_style}",
        )

        private fun gridOf(name: String, bars: Int) = listOf("{start_of_grid: $name}", "| " + "C . . . | ".repeat(bars).trim(), "{end_of_grid}")

        /** A tab left out of the song's order, so that its chip loops it alone. */
        private fun tabOf(name: String, fret: Int) = listOf("{start_of_tab: $name}", "{x_campfire_tab: play=\"false\"}", "e|" + "-$fret".repeat(8) + "-|") +
            listOf("B", "G", "D", "A", "E").map { "$it|-----------------|" } + "{end_of_tab}"

        private val STANDARD_TUNING = TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64))
        private val GUITAR = TabPlayer(
            selectors = listOf("guitar"),
            tuning = STANDARD_TUNING,
            hidesTabs = false,
            assumedTuning = { _, _ -> STANDARD_TUNING },
            stringName = { it.toString() },
            notation = ChordNotation.STANDARD,
        )
        private val SONGS = listOf(PlayedSong("long.cho", bpm = 90, bars = 12 to 8), PlayedSong("short.cho", bpm = 120, bars = 1 to 1))
        private val DRAFT = (STYLE + gridOf("Loop", bars = 2)).joinToString("\n")
        private val SCALE = listOf(60, 62, 64)
        private val CHORD = ChordVoicing.Fretted(listOf(null, 3, 2, 0, 1, 0))
        private val REFERENCE_PITCHES = listOf(440, 442, 432)
        private val TONES = listOf(40, 45, 50)

        /** The count-in, the bar a move waits for, and one more a late thread may cost. */
        private const val MOST_BARS_BEFORE = 4

        /** How long a press may wait for the engine to settle at the most. */
        private const val LONGEST_UNDECIDED_MILLIS = 1_000L
        private const val FRAME_MILLIS = 16L
        private const val PAGE_MILLIS = 250L
        private const val TRANSITION_MILLIS = 400L
        private const val LOSS_MILLIS = 1_600L

        /** Past the longest a stop rings, a held output closes, and a late thread or device takes. */
        private const val SETTLE_MILLIS = 6_000L
        private const val LONGEST_SILENCE_MILLIS = 1_500L
        private const val SILENT_MILLIS = 1_500L

        /** The half second a stop rings, and what a late thread and a device just opening add to it. */
        private const val LONGEST_ENDING_MILLIS = 1_500L
    }
}
