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

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.data.model.preferences.songBeatLevels
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.data.model.preferences.BackingCountIn
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.backing.GetBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.backing.SaveBackingDraftUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.TapTempo
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeSound
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlayback
import com.pandulapeter.campfire.presentation.ui.backing.SongSpaceBackings
import com.pandulapeter.campfire.presentation.ui.backing.backingLoopOf
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.phrase.PhrasePlayer
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.FeatureSwitches
import com.pandulapeter.campfire.presentation.ui.playing.Tempos
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val SILENT_CLICK_GRACE_MILLIS = 3_000L

/**
 * The click: its settings, what it plays for (the song the pager is heading for, or the Metronome tab), starting and
 * stopping it from the keyboard, the panel and the screens, and the collectors that keep a playing click on the
 * pattern of what is on screen.
 *
 * @param currentSongFileName The song a details screen has settled on, which the pager's target stands in for.
 * @param songsBeingRenamed The songs being renamed, under their old names, see `SongTextStore.songsBeingRenamed`.
 * @param pendingWrites What the settings are written by once they have held still, and on the way out.
 */
class MetronomeController(
    private val scope: CoroutineScope,
    private val metronome: Metronome,
    private val backStack: List<CampfireDestination>,
    private val currentSongFileName: (CampfireDestination.SongDetails) -> String?,
    private val dialogHost: DialogHost,
    private val userPreferences: StateFlow<UserPreferences?>,
    private val tempos: StateFlow<Tempos>,
    private val songsByFileName: StateFlow<Map<String, Song>>,
    private val songsBeingRenamed: StateFlow<Map<String, Song>>,
    private val messageSink: MessageSink,
    private val useCases: UseCases,
    pendingWrites: PendingWrites,
) {

    /** Saved like [pendingPrintSettings]: a dragged slider is a new value every frame. */
    val metronomeSettingsPreference = pendingWrites.preference<MetronomeSettings> { copy(metronomeSettings = it) }

    val metronomeSettings = combine(userPreferences, metronomeSettingsPreference.pending) { userPreferences, pending ->
        pending ?: userPreferences?.metronomeSettings ?: MetronomeSettings()
    }.asState(scope, MetronomeSettings())

    /** The accents tapped for each song, see `UserPreferences.beatLevels`. */
    val songBeatLevels = userPreferences.map { it?.songBeatLevels.orEmpty() }.asState(scope, emptyMap())

    val metronomePlayback = metronome.playback

    /** One item per click as it is heard, which the flash and the haptics are driven from and nothing else. */
    val metronomeBeats = metronome.beats

    /**
     * Whether [playback] is the Metronome tab's own click, not a song's dock click or the Backing screen's, see
     * [isMetronomeTabClickOf]. Reads [metronomeContext], so a derived state that calls it follows the back stack too.
     */
    fun isMetronomeTabClick(playback: MetronomePlayback) = isMetronomeTabClickOf(
        playback = playback,
        context = metronomeContext,
        hasBackingJoinedClick = backingPlayer.hasJoinedClick,
    )

    /** What the scale and chord sheets play, on the same engine and clock as the click. */
    val phrasePlayer = PhrasePlayer(scope = scope, metronome = metronome, userPreferences = userPreferences)

    /** Saved like [metronomeSettingsPreference]: a dragged fader is a new value every frame. */
    val backingMixerPreference = pendingWrites.preference<BackingMixer> { copy(backingMixer = it) }

    /** The backing's mix on this device (`UserPreferences.backingMixer`), with a fader being dragged already in it. */
    val backingMixer = combine(userPreferences, backingMixerPreference.pending) { userPreferences, pending ->
        pending ?: userPreferences?.backingMixer ?: BackingMixer()
    }.asState(scope, BackingMixer())

    /** The bars a backing started from silence is counted in with on this device (`UserPreferences.backingCountInBars`). */
    val backingCountInBars = userPreferences.map { it?.backingCountInBars ?: BackingCountIn.DEFAULT_BARS }.asState(scope, BackingCountIn.DEFAULT_BARS)

    /** Whether the Backing tracks feature is on, which the mixer's section is drawn for (`FeatureSwitches`). */
    val areBackingTracksEnabled = userPreferences.map { FeatureSwitches.of(it).areBackingTracksEnabled }.asState(scope, true)

    private val clickDecisions = ClickDecisions(scope, metronome)

    /** The backing track, a layer of the click's engine beside the clicks, see `ui/backing`. */
    val backingPlayer = BackingPlayer(
        scope = scope,
        metronome = metronome,
        clickDecisions = clickDecisions,
        userPreferences = userPreferences,
        mixer = backingMixer,
        clickPattern = { currentMetronomePattern(metronomeContext) },
        isClickOfItsOwn = { metronomeContext is MetronomeContext.Song },
        beatLevelsOf = { metronomeSettings.value.beatLevelsOf(it) },
        arrangingDispatcher = Dispatchers.Default,
        arrange = ::backingLoopOf,
        onNothingToPlay = { messageSink.sendMessage(Message.BackingNothingToPlay) },
    )

    /** What the Backing screen plays and edits, kept on the device, see `ui/backing`. */
    val backingDraft = BackingDraft(
        scope = scope,
        loadStored = { useCases.getBackingDraft().also(backingPlayer::hearVolumesOf) },
        storedWrite = pendingWrites.write<StoredBackingDraft>(useCases.saveBackingDraft::invoke)::set,
        readBuiltInStyle = BuiltInBackingStyles::read,
    )

    /** The Backing screen's draft as its player hears it, exactly as written. */
    val backingSession = BackingSession(draft = backingDraft, player = backingPlayer)

    /** A song's backing on song details, see `ui/backing`. */
    val songBackingPlayback = SongBackingPlayback(scope = scope, player = backingPlayer, metronome = metronome, isSongDrawnOn = dialogHost.overlayState.isSongDrawnOn)

    val mediaArtworkMemory = MediaArtworkMemory()

    /** Whether the song read has a backing, which the shortcuts lists name Space by. */
    val songSpaceBackings = SongSpaceBackings(backStack)

    /**
     * The song editor's Visual pane's session while the pane is shown, which M plays and stops as it does the Backing
     * screen's [backingSession]; its undo is the editor's own, heard by the editor.
     */
    var editorBackingSession: BackingSession? = null

    /**
     * The song each song details screen's pager is heading for, by [CampfireDestination.SongDetails.id]: its target page
     * rather than the one it settles on, so that a click paged on to the next song has the new tempo while the page is
     * still sliding in. Reported by the screen, see [onSongDetailsPageChanged].
     */
    private val songDetailsTargetSongs = mutableStateMapOf<String, String>()

    /**
     * The stretch of the song in [songDetailsTargetSongs] each song details screen's page is headed for, by the same
     * id, where it changes its tempo or time signature further down: what the click follows inside one song.
     */
    private val songDetailsTargetTimings = mutableStateMapOf<String, SongTiming>()

    /**
     * The renames of the song a click plays for, old name to new, from the moment `updateSongFileName` knows the new
     * name until the click's context has followed it: the context moving from one to the other is the same song under
     * another name, which keeps the bar going instead of restarting it. Read and written on the main thread only.
     */
    private val metronomeRenames = mutableMapOf<String, String>()

    /** The Metronome tab's taps by key, a series of their own beside the Tap segment's. */
    private val keyTapTempo = TapTempo()

    /** What a click plays for, derived from the back stack, see [metronomeContextOf]; snapshot state, observable. */
    val metronomeContext
        get() = metronomeContextOf(
            backStack = backStack,
            currentSongOf = { destination -> songDetailsTargetSongs[destination.id] ?: currentSongFileName(destination) },
            currentTimingOf = { destination -> songDetailsTargetTimings[destination.id]?.takeIf { songDetailsTargetSongs[destination.id] != null } },
        )

    private var silentClickStopJob: Job? = null

    /** What the last [onAppStopped] was told, for [stopSilentClick]. */
    private var lastAreBeatsFeltInBackground = false

    /**
     * Reported by the song details screen whenever its pager heads for a page, or the page it heads for for another
     * stretch of its song, see [songDetailsTargetSongs] and [songDetailsTargetTimings].
     */
    fun onSongDetailsPageChanged(destination: CampfireDestination.SongDetails, songFileName: String, timing: SongTiming?) {
        if (backStack.any { it is CampfireDestination.SongDetails && it.id == destination.id }) {
            // One snapshot, so that the click never reads the new song with the stretch of the one before it.
            Snapshot.withMutableSnapshot {
                songDetailsTargetSongs[destination.id] = songFileName
                if (timing == null) songDetailsTargetTimings.remove(destination.id) else songDetailsTargetTimings[destination.id] = timing
            }
        }
    }

    /**
     * Follows the song file [from] being renamed to [to]: where the click plays for that song, the move to the new name is
     * remembered as the same song ([metronomeRenames]) so the bar goes on, and the pages headed for it name the new file.
     * Called before the back stack is rewritten, since [metronomeContext] is read from it and must still name [from].
     */
    fun followSongRename(from: String, to: String) {
        if ((metronomeContext as? MetronomeContext.Song)?.songFileName == from) metronomeRenames[from] = to
        songDetailsTargetSongs.entries.filter { it.value == from }.forEach { songDetailsTargetSongs[it.key] = to }
    }

    /** Lets go of the pages of the song details screens that are no longer on the back stack. */
    fun onBackStackChanged(stack: List<CampfireDestination>) {
        val ids = stack.mapNotNullTo(mutableSetOf()) { (it as? CampfireDestination.SongDetails)?.id }
        songDetailsTargetSongs.keys.retainAll(ids)
        songDetailsTargetTimings.keys.retainAll(ids)
    }

    /** The pattern a click started now would play, for [metronomeContext]. */
    private fun currentMetronomePattern(context: MetronomeContext) = metronomePatternOf(
        context = context,
        settings = metronomeSettings.value,
        songOf = { songsByFileName.value[it] ?: songsBeingRenamed.value[it] },
        tempos = tempos.value,
        songBeatLevels = songBeatLevels.value,
    )

    /**
     * The keyboard's way to [toggleMetronome], asked from the desktop window and the web page: M on the Metronome tab and on
     * the song details screen, and on the Backing screen and the editor's Visual pane the backing's play and stop instead, as M is the play button's
     * key wherever it is; while nothing is drawn over any of them and nothing is being typed ([isKeyHeard]). Pedals send
     * only arrows, so this is for keyboards. Answers whether it did, so that anywhere else the key is left alone.
     */
    fun toggleMetronomeByKey(): Boolean {
        if (!isKeyHeard()) return false
        when (val top = backStack.lastOrNull()) {
            CampfireDestination.Metronome -> toggleMetronome()
            // A preview shows no metronome, so nothing would be on screen to stop the click with.
            is CampfireDestination.SongDetails -> {
                if (top.importPreview != null || userPreferences.value?.let { it.isMetronomeEnabled && it.isDockMetronomeEnabled } == false) return false
                toggleMetronome()
            }
            CampfireDestination.Backing, is CampfireDestination.SongEditor -> {
                if (!FeatureSwitches.of(userPreferences.value).areBackingTracksEnabled) return false
                val session = (if (top is CampfireDestination.SongEditor) editorBackingSession else backingSession) ?: return false
                println("Keyboard: backing")
                session.toggle()
            }
            else -> return false
        }
        return true
    }

    /** Whether a plain key is the app's: nothing over the screen, no song drawn on, nothing typed (the desktop and iOS type an `m` after its key-down). */
    private fun isKeyHeard() = dialogHost.visibleDialog.value == null && dialogHost.overlayState.run { !isAnyMenuOpen && !isSongDrawnOn.value && !isValueBeingTyped && !isTextBeingTyped }

    /** Undoes the last edit of the Backing screen on top, from its keys; answers whether there was one. */
    fun undoBacking() = backingSessionOnTop()?.undo() == true

    /** Makes the last undone edit of the Backing screen on top again, from its keys; answers whether there was one. */
    fun redoBacking() = backingSessionOnTop()?.redo() == true

    private fun backingSessionOnTop() = backingSession.takeIf { backStack.lastOrNull() == CampfireDestination.Backing }

    /**
     * The keyboard's way to the Metronome tab's Tap segment, T, under the same rules as [toggleMetronomeByKey]. Song details
     * hears its own T, wherever its tempo chip is (`songKeyboardShortcuts`), so this answers only the tab.
     */
    fun tapTempoByKey(): Boolean {
        if (!isKeyHeard()) return false
        if (backStack.lastOrNull() != CampfireDestination.Metronome) return false
        keyTapTempo.tap()?.let { bpm -> updateMetronomeSettings { copy(bpm = MetronomePattern.coerceBpm(bpm)) } }
        return true
    }

    /**
     * Starts a click for whatever is on screen - the song, or the Metronome tab's own pattern - or stops the one playing.
     * Under a backing it only sounds or silences the clicks, the engine running on for the backing; a click playing while
     * the backing is still being arranged is stopped ([BackingPlayer.toggleClick]).
     */
    fun toggleMetronome() {
        // A backing still being arranged is one too: a click started under it would be counted in over by it.
        if (backingPlayer.isPlaying.value) backingPlayer.toggleClick() else clickDecisions.toggle { currentMetronomePattern(metronomeContext) }
    }

    fun stopMetronome() = stopSound()

    /** Stops as [stopMetronome] does for the media session's Pause, which a song's backing keeps its place on ([Metronome.pause]). */
    fun pauseMetronome() = endSound(metronome::pause)

    /**
     * Stops whatever the engine plays for a screen that is left or loses its controls, and a backing still being arranged,
     * which the engine does not carry yet and would otherwise start over whatever is shown by then.
     */
    fun stopSound() = endSound(metronome::stop)

    private fun endSound(stop: () -> Unit) {
        clickDecisions.cancelToggles()
        backingPlayer.cancelPendingStart()
        stop()
    }

    fun updateBackingMixer(change: BackingMixer.() -> BackingMixer) = backingMixerPreference.update { (it ?: backingMixer.value).change() }

    /** One write rather than a debounced one, as [setBeatLevels]: a choice among three is never repeated every frame. */
    fun setBackingCountInBars(bars: Int) {
        println("Backing count-in: $bars bars")
        scope.launch { useCases.updateUserPreferences { it.copy(backingCountInBars = bars) } }
    }

    fun previewMetronomeSound(sound: MetronomeSound) = metronome.preview(sound, BeatLevel.ACCENT)

    fun updateMetronomeSettings(change: MetronomeSettings.() -> MetronomeSettings) =
        metronomeSettingsPreference.update { (it ?: metronomeSettings.value).change() }

    /**
     * The accents tapped on a panel: on a song's, that song's own (`UserPreferences.beatLevels`), and on the Metronome
     * tab's, the ones every song in [timeSignature] without accents of its own is clicked with. A tap is one write
     * rather than a debounced one, since it is never repeated every frame, and the write reads the song's accents as
     * they are when it runs, so a rename or a sync run landing meanwhile is not undone by it.
     */
    fun setBeatLevels(timeSignature: TimeSignature, levels: List<BeatLevel>) {
        // The bar on screen is the one being left, whose song is no longer the context, so a tap could only be written
        // under the wrong song; this lasts until the barline. It is checked here rather than in the composable so that a
        // tap composed a frame before the change is caught too.
        if (metronome.playback.value.barBeingLeft != null) return
        when (val context = metronomeContext) {
            MetronomeContext.Standalone -> updateMetronomeSettings { withBeatLevels(timeSignature, levels) }
            is MetronomeContext.Song -> {
                val settings = metronomeSettings.value
                scope.launch {
                    useCases.updateUserPreferences { it.withBeatLevels(context.songFileName, timeSignature, levels, settings) }
                }
            }
        }
    }

    /**
     * Called whenever the app is out of sight (ON_STOP). A click that cannot sound - the volume at zero, every beat
     * muted - is only there for the flash and the haptics. The flash never reaches a screen nobody sees, and keeping the
     * click up for nothing would keep the phone's background audio (iOS's audio mode, Android's media playback service)
     * going for silence, which is not what either platform allows it for. The haptics do reach a pocket where
     * [areBeatsFeltInBackground] (Android, with a vibrator) and the Vibrate switch is on, so a click with a beat left to
     * feel is kept there. A few seconds' grace, since an Android activity recreated in front (a system theme or language
     * change) stops, and is only started again once its new composition is up, and a click playing on its own screen
     * is not to be stopped by that.
     */
    fun onAppStopped(areBeatsFeltInBackground: Boolean) {
        lastAreBeatsFeltInBackground = areBeatsFeltInBackground
        silentClickStopJob?.cancel()
        silentClickStopJob = scope.launch {
            delay(SILENT_CLICK_GRACE_MILLIS)
            if (stopClickThatIsNotHeard()) messageSink.sendMessage(Message.SilentMetronomeStopped)
        }
    }

    /**
     * The stop [onAppStopped] makes after its grace, made at once for a view model that is going (see
     * AppExitController.onCleared). Nothing is said about it: a view model that is going has no snackbar left to say
     * it in.
     */
    fun stopSilentClick() {
        silentClickStopJob?.cancel()
        stopClickThatIsNotHeard()
    }

    /** Stops a playing click that can neither be heard nor felt in the background, answering whether it did. */
    private fun stopClickThatIsNotHeard(): Boolean {
        val playing = metronome.playback.value as? MetronomePlayback.Playing ?: return false
        // What waits for the next bar already decides how the click sounds.
        val pattern = playing.pendingPattern ?: playing.pattern
        val isFelt = lastAreBeatsFeltInBackground && metronomeSettings.value.isHapticBeatEnabled && pattern.canBeFelt
        if (pattern.canSound || isFelt) return false
        metronome.stop()
        return true
    }

    /** Called whenever the app is in sight again (ON_START), which takes back a stop [onAppStopped] has not made yet. */
    fun onAppStarted() {
        silentClickStopJob?.cancel()
        silentClickStopJob = null
    }

    /** Follows what a playing click plays, see the comment inside. */
    private fun startFollowingPattern() = scope.launch {
        // One collector for everything that changes what a playing click plays, so that a context change and the
        // pattern it brings are one update: paging to another song (or another stretch of one) moves the click to
        // it once the bar being played has ended, from beat one (from the next beat where the settings say so), and
        // anything else - a tempo stepped, a setting, a song's {tempo} saved or synced - is applied from the next beat. Leaving the song is not among them, since a click does not outlive the screen it is played from.
        // The first value is only remembered: a view model built again while a click plays (an activity recreated)
        // starts from a back stack it has not moved. What was applied is compared rather than the values repeating,
        // since a pattern that changed while the click was held is emitted again unchanged once the hold ends.
        var previous: MetronomeContext? = null
        var applied: MetronomePattern? = null
        combine(
            snapshotFlow { metronomeContext },
            tempos,
            combine(metronomeSettings, songBeatLevels, ::Pair),
            songsByFileName,
            songsBeingRenamed,
        ) { context, tempos, (settings, songBeatLevels), songs, renaming ->
            Triple(
                context,
                metronomePatternOf(
                    context = context,
                    settings = settings,
                    songOf = { songs[it] ?: renaming[it] },
                    tempos = tempos,
                    songBeatLevels = songBeatLevels,
                ),
                renaming.keys,
            )
        }.collect { (context, pattern, renaming) ->
            // Held while the click's own song is being renamed: its overrides move to the new name before the screen
            // does, and the screen follows a moment after the rename is over. Whatever changed meanwhile is applied
            // once it has.
            if (context is MetronomeContext.Song && (context.songFileName in renaming || context.songFileName in metronomeRenames)) {
                return@collect
            }
            val last = previous
            previous = context
            if (last != null) {
                val isMoved = isMetronomeContextMoved(last = last, context = context, renames = metronomeRenames)
                if (last is MetronomeContext.Song && context != last) metronomeRenames.remove(last.songFileName)
                // Under a backing the grid's tempo and time signature are heard, and a change from the next bar would
                // start its loop over: the click's own changes reach it from the next beat.
                if (context != last || pattern != applied) {
                    metronome.update(
                        backingPlayer.playedPattern(pattern),
                        fromNextBar = isMoved && metronomeSettings.value.isChangeOnNextBar && !backingPlayer.isOnEngine,
                    )
                }
            }
            applied = pattern
        }
    }

    /** Says why a click stopped on its own; not a Pause pressed on headphones or the notification, which the user asked for. */
    private fun startReportingStops() = scope.launch {
        // Only what happens from here on: the engine outlives the view model, and a reason from before it was built
        // was said by the one before it.
        metronome.playback.drop(1).collect { playback ->
            val reason = (playback as? MetronomePlayback.Stopped)?.reason ?: return@collect
            if (reason != MetronomeStopReason.PAUSED_REMOTELY) messageSink.sendMessage(Message.MetronomeStopped(reason))
        }
    }

    /**
     * Tells the engine whether a screen that can start a click is on top ([isMetronomeStartable]), or a sheet that plays
     * its notes through the engine is shown (a scale's or a chord's, whatever the switches).
     */
    private fun startStartableRule() = scope.launch {
        // Where the web's audio output listens for the presses that allow a page's audio to start, so that tapping
        // around the rest of the app never opens the audio device; a no-op on the other platforms. The screen
        // composes before the tap that starts a click, so the listener is there in time.
        combine(snapshotFlow { backStack.lastOrNull() }, userPreferences, dialogHost.visibleDialog) { top, preferences, dialog ->
            isMetronomeStartable(top, preferences) || dialog.playsPhrase
        }.distinctUntilChanged().collect(metronome::setStartable)
    }

    /** Stops a song's click as its toolbar's metronome is switched off over it, the way to stop it gone; a backing loses only its clicks. */
    private fun startSongClickRule() = scope.launch {
        combine(snapshotFlow { backStack.lastOrNull() }, userPreferences, ::isSongClickRemoved).distinctUntilChanged().collect { isRemoved ->
            if (isRemoved) if (backingPlayer.isPlaying.value) backingPlayer.silenceClick() else stopSound()
        }
    }

    /** The use cases the settings are written and the Backing screen's draft is kept on the device with. */
    class UseCases(
        val updateUserPreferences: UpdateUserPreferencesUseCase,
        val getBackingDraft: GetBackingDraftUseCase,
        val saveBackingDraft: SaveBackingDraftUseCase,
    )

    init {
        startFollowingPattern()
        startReportingStops()
        startStartableRule()
        startSongClickRule()
    }
}
