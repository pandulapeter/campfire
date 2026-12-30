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

import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.sync.SyncAccount
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.model.sync.SyncSummary
import com.pandulapeter.campfire.data.repository.api.SyncRepository
import com.pandulapeter.campfire.data.repository.api.UpdateCheckRepository
import com.pandulapeter.campfire.data.model.update.LatestVersionAnswer
import com.pandulapeter.campfire.data.model.update.UpdatePlatform
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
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
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.tuner.api.Tuner
import com.pandulapeter.campfire.tuner.api.model.TunerConfig
import com.pandulapeter.campfire.tuner.api.model.TunerListening
import com.pandulapeter.campfire.tuner.api.model.TunerReading
import com.pandulapeter.campfire.tuner.api.model.TunerState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.dsl.module
import kotlin.time.Clock

/**
 * What the shots are taken with in place of the parts of the app that reach outside it, so that nothing a run does is
 * heard, sent or saved: the library being shot is a copy, and the account its sync section shows may hold another one.
 */
internal val fakes = module {
    single<SyncRepository> { ConnectedSyncRepository(listOf(SyncProviderId.DROPBOX)) }
    single<Metronome> { SilentMetronome() }
    single<Tuner> { ScriptedTuner() }
    single<UpdateCheckRepository> { SilentUpdateCheckRepository() }
}

/**
 * [fakes]' connected account in a build offering [providers], for what a build with both services offers, its last run
 * having done what [lastSummary] says.
 */
internal fun connectedSyncFakesOffering(providers: List<SyncProviderId>, lastSummary: SyncSummary = SyncSummary()) = module {
    single<SyncRepository> { ConnectedSyncRepository(providers, lastSummary) }
}

/** The update check, which a run must never send: the website would count every start of the app as a device. */
private class SilentUpdateCheckRepository : UpdateCheckRepository {
    override suspend fun loadLatestVersion(platform: UpdatePlatform, versionName: String): LatestVersionAnswer = LatestVersionAnswer.Unreachable
}

/**
 * Sync as it looks on a device that has been connected all along and synchronized a few minutes ago. It runs nothing
 * and connects nothing, whatever it is asked.
 */
private class ConnectedSyncRepository(
    override val availableProviders: List<SyncProviderId>,
    lastSummary: SyncSummary = SyncSummary(),
) : SyncRepository {

    override val syncState = MutableStateFlow<SyncState>(
        SyncState.Connected(
            account = SyncAccount(
                providerId = SyncProviderId.DROPBOX,
                id = "screenshots",
                displayName = "Péter Pandula",
                email = null,
            ),
            progress = null,
            lastSyncedAt = Clock.System.now().toEpochMilliseconds() - LAST_SYNC_AGE_MILLIS,
            lastOutcome = SyncOutcome.Success(lastSummary),
        ),
    )

    override suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit) =
        SyncRepository.RestoreResult(isConnected = true, wasInterrupted = false)

    override suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage) = false

    override suspend fun cancelConnection() = Unit

    override suspend fun disconnect(isMoving: Boolean) = true

    override suspend fun dismissLibraryMovedNotice() = Unit

    override suspend fun forgetStoredConnection() = Unit

    override fun synchronize(deletionPolicy: SyncDeletionPolicy) = false

    override fun scheduleSynchronization() = Unit

    override fun synchronizeOnReturn() = Unit

    override suspend fun watchRemoteChanges() = Unit

    override fun startScheduledSynchronization(): SyncProgress? = null

    override fun cancelSynchronization() = Unit

    override fun cancelSynchronizationBySystem() = Unit
}

/**
 * A metronome that plays without a sound: it reports the pattern it was started with as playing, and a beat only when
 * a shot asks for one with [beat], so that the beat a shot shows lit is the one it chose rather than wherever a clock
 * had got to when the frame was taken. It counts its starts and keeps how each update was asked to take effect
 * ([updatesFromNextBar]), for a test of what reaches the engine.
 */
internal class SilentMetronome : Metronome {
    private val _playback = MutableStateFlow<MetronomePlayback>(MetronomePlayback.Stopped())
    private val _beats = MutableSharedFlow<MetronomeBeat>(extraBufferCapacity = 16)

    override val playback: StateFlow<MetronomePlayback> = _playback.asStateFlow()

    override val beats: SharedFlow<MetronomeBeat> = _beats.asSharedFlow()

    private val _accompanimentEnds = MutableStateFlow(0)

    override val accompanimentEnds: StateFlow<Int> = _accompanimentEnds.asStateFlow()

    /** How many times the engine was started from silence. */
    @Volatile
    var starts = 0
        private set

    /** Each update of the playing pattern in order, as whether it was to take effect from the next bar. */
    val updatesFromNextBar: List<Boolean> get() = synchronized(updates) { updates.toList() }

    private val updates = mutableListOf<Boolean>()

    override fun start(pattern: MetronomePattern) {
        starts++
        _playback.value = MetronomePlayback.Playing(pattern)
    }

    override fun update(pattern: MetronomePattern, fromNextBar: Boolean) {
        if (_playback.value !is MetronomePlayback.Playing) return
        synchronized(updates) { updates += fromNextBar }
        _playback.value = MetronomePlayback.Playing(pattern)
    }

    override fun preview(sound: MetronomeSound, level: BeatLevel) = Unit

    override fun stop() {
        _playback.value = MetronomePlayback.Stopped()
    }

    override fun pause() = lose(MetronomeStopReason.PAUSED_REMOTELY)

    /** Every call takes effect as it is made. */
    override suspend fun settled() = Unit

    /** Stops on its own for [reason] (a call, another app's audio, the output gone, a start refused), as the engine does. */
    fun lose(reason: MetronomeStopReason) {
        if (_playback.value is MetronomePlayback.Playing) _playback.value = MetronomePlayback.Stopped(reason)
    }

    override val phrase: StateFlow<PhrasePlayback> = MutableStateFlow(PhrasePlayback.Stopped())

    override fun play(hits: List<PhraseHit>, referencePitch: Int, cueLeadMillis: Int) = Unit

    override fun stopPhrase() = Unit

    override fun setStartable(isStartable: Boolean) = Unit

    override val pauseState = MutableStateFlow(HeldPauseState.NONE)

    override fun setPauseState(state: HeldPauseState) {
        pauseState.value = state
    }

    override val sessionRequests = MutableSharedFlow<SessionRequest>(extraBufferCapacity = 1)

    override fun request(request: SessionRequest) {
        sessionRequests.tryEmit(request)
    }

    /**
     * Reports the beat at [beatIndex] of the bar as heard, which the beat row and the app bar's mark light up for, in the
     * loop's bar [accompanimentBar] where a backing plays, in that bar's time signature and tempo, as the engine hands a
     * beat out.
     */
    fun beat(beatIndex: Int, accompanimentBar: Int? = null) {
        val pattern = (_playback.value as? MetronomePlayback.Playing)?.pattern ?: return
        val span = accompanimentBar?.let { pattern.accompaniment?.spanAt(it) }
        _beats.tryEmit(
            MetronomeBeat(
                beatIndex = beatIndex,
                barIndex = 0,
                level = pattern.beatLevel(beatIndex),
                isSubdivision = false,
                accompanimentBar = accompanimentBar,
                timeSignature = span?.timeSignature ?: pattern.timeSignature,
                bpm = span?.bpm ?: pattern.bpm,
            ),
        )
    }

    /**
     * Reports a loop played once as heard reaching its end, as the engine does: counted first, then the click stopped, or
     * played on without the loop where its clicks sound (an update a reader of the count makes meanwhile being the
     * engine's next, which a stop overtakes). Nothing where the pattern plays no accompaniment.
     */
    fun endAccompaniment() {
        val playing = _playback.value as? MetronomePlayback.Playing ?: return
        val pattern = playing.pattern
        if (pattern.accompaniment == null) return
        _accompanimentEnds.value++
        when {
            !pattern.isClickSounding -> _playback.value = MetronomePlayback.Stopped()
            _playback.value === playing -> _playback.value = MetronomePlayback.Playing(pattern.copy(accompaniment = null))
        }
    }
}

/**
 * A tuner without a microphone: it reports itself as listening once asked to, and hears only what a shot hands it with
 * [hear], so that the needle a recording shows moves the way the shot scripted rather than with whatever a room sounds
 * like. It plays no tone.
 */
internal class ScriptedTuner : Tuner {
    override val state = MutableStateFlow(TunerState())

    override fun listen(config: TunerConfig) {
        if (state.value.listening !is TunerListening.Hearing) state.value = TunerState(listening = TunerListening.Hearing())
    }

    override fun update(config: TunerConfig) = Unit

    override fun stopListening() {
        state.value = TunerState()
    }

    override fun toggleTone(note: Int, referencePitch: Int) = Unit

    override fun retuneTone(referencePitch: Int) = Unit

    override fun stopTone() = Unit

    override fun setStartable(isStartable: Boolean) = Unit

    /** Reports [reading] as what the microphone hears, or silence for null; ignored while not listening. */
    fun hear(reading: TunerReading?) {
        if (state.value.listening is TunerListening.Hearing) state.value = TunerState(listening = TunerListening.Hearing(reading = reading))
    }
}

/**
 * The file picker of the platform a shot is taken as, as far as anything on screen can tell: whether Share stands next
 * to Save. Nothing is ever picked or written.
 */
internal class ScreenshotFilePicker(override val canShare: Boolean) : FilePicker {

    override suspend fun pickFiles(): List<ImportedFile> = emptyList()

    override suspend fun saveFile(file: ExportedFile) = false

    override suspend fun shareFile(file: ExportedFile) = false
}

private const val LAST_SYNC_AGE_MILLIS = 4 * 60 * 1000L
