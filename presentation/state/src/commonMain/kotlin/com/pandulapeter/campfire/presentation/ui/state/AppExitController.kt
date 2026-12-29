/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.presentation.ui.state.importing.ImportWork
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportWorkState
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.domain.api.sync.GetSyncStateUseCase
import com.pandulapeter.campfire.domain.api.sync.StartScheduledSynchronizationUseCase
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.tuner.api.Tuner
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.sync.SyncController
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Leaving the app: closing it, with the unsaved changes and the confirmation questions an exit can be parked behind,
 * the app going out of sight, and what a process or a view model about to go still owes the library.
 *
 * @param pendingWrites What is still waiting for its debounce, written on the way out, after the writes under way.
 */
class AppExitController(
    private val scope: CoroutineScope,
    private val metronome: Metronome,
    private val tuner: Tuner,
    private val dialogHost: DialogHost,
    private val backStack: List<CampfireDestination>,
    private val editorSession: EditorSession,
    private val importWork: ImportWork,
    private val syncController: SyncController,
    private val pendingWrites: PendingWrites,
    private val getSyncState: GetSyncStateUseCase,
    private val startScheduledSynchronization: StartScheduledSynchronizationUseCase,
    private val stopSilentClick: () -> Unit,
) {

    /**
     * Set once the desktop process is on its way out ([settleSynchronizationBeforeExit]) and cleared only where that exit
     * is called off, so that the import queue's consumer starts no batch the exit would cut off halfway. Touched only on the
     * main thread, like `ImportController.preparation`.
     */
    var isLeaving = false
        private set

    /**
     * The exit that asked the `UnsavedChanges` or the `StopImportBeforeExit` question, run once it is answered with Save,
     * Discard, or Stop. Any other way the dialog goes away is staying, and that is reported too: on macOS the exit may be
     * the system's own quit request, which has to be answered either way (see the desktop app module).
     */
    private var pendingExit: PendingExit? = null

    /**
     * Set as an Android activity is destroyed without finishing, which clears the view model all the same while the
     * process, the metronome singleton and its service go on: the user has gone to the background, not left.
     */
    private var isHostKeptForLater = false

    fun onHostDestroyed(isFinishing: Boolean) {
        isHostKeptForLater = !isFinishing
    }

    /**
     * Taken rather than read, so that exactly one of an exit's two callbacks can ever run: the branch that is about to
     * run the exit holds it before `EditorSession.leaveEditor` dismisses the dialog, which would otherwise report it as cancelled.
     */
    fun takePendingExit() = pendingExit.also { pendingExit = null }

    /**
     * Closing the application, which is a way out of the editor like any other. A save that is still being written
     * is waited for first, since the process ends with [onExit] - and since only then is it known whether it worked:
     * with unsaved text in the editor, which is also what a save that failed leaves behind, the `UnsavedChanges`
     * question is asked, and [onExit] only runs once that has been answered with something other than staying. An
     * import still being received, downloaded, or unpacked asks next whether to stop it ([DialogType.StopImportBeforeExit]):
     * it would otherwise be cancelled without a word, its files never imported. One being written asks nothing, since it
     * is never cancelled: the exit waits for it ([settleSynchronizationBeforeExit]).
     *
     * @param onCancelled Called instead of [onExit] when the user answers the `UnsavedChanges` question by staying -
     *   dismissing it, or a save that failed. The macOS quit handler needs it: a quit request that is not answered
     *   one way or the other leaves the system waiting.
     */
    fun requestExit(onExit: () -> Unit, onCancelled: () -> Unit = {}) {
        scope.launch {
            editorSession.currentSaveJob?.join()
            // A second request - Cmd+Q pressed again while the question is up - answers the first one, which is
            // still waiting for something.
            takePendingExit()?.onCancelled?.invoke()
            val question = when {
                // Only an editor on top is asked about: the question's answers leave the editor, which only the one in
                // view can do, and one under another screen keeps its text in the draft stored on the way out.
                editorSession.hasUnsavedEditorText() && backStack.lastOrNull() is CampfireDestination.SongEditor -> DialogType.UnsavedChanges
                importWork.state.value.isCancellable -> DialogType.StopImportBeforeExit
                else -> return@launch onExit()
            }
            pendingExit = PendingExit(exit = onExit, onCancelled = onCancelled, isClosingApp = true, question = question)
            dialogHost.showDialog(question)
        }
    }

    /**
     * Leaving the editor on top for an app link: [onLeft] runs once its text is saved or discarded, the editor gone, and never
     * where the reader stays or the save fails. It waits in the same place as an exit, so that whichever is asked for last,
     * another link or a quit, is the one the answer runs.
     */
    fun requestToLeaveEditor(onLeft: () -> Unit) {
        scope.launch {
            editorSession.currentSaveJob?.join()
            takePendingExit()?.onCancelled?.invoke()
            if (!editorSession.hasUnsavedEditorText()) return@launch onLeft()
            if (backStack.lastOrNull() !is CampfireDestination.SongEditor) return@launch
            pendingExit = PendingExit(exit = onLeft, onCancelled = {}, isClosingApp = false, question = DialogType.UnsavedChanges)
            dialogHost.showDialog(DialogType.UnsavedChanges)
        }
    }

    /**
     * The answer to [DialogType.StopImportBeforeExit] that leaves: the import is cancelled as its own Cancel would, and
     * the exit waits for its staging to be deleted ([settleSynchronizationBeforeExit]) before the process ends, a
     * logout or shut down that asked answered only then.
     */
    fun stopImportAndExit() {
        val exit = takePendingExit() ?: return
        importWork.cancel()
        dialogHost.dismissDialog()
        exit.exit()
    }

    /**
     * Closing the application with the key that is otherwise only ever a step back - the desktop's Escape, pressed
     * once more than there were screens to leave. That is a habit of the hand rather than a decision, and on a music
     * stand it ends a song and a click mid-performance, so it asks first; the window's close button and the system's
     * quit are deliberate and go straight to [requestExit]. A second press while the question is up dismisses it.
     *
     * @param onExit Called once Close is chosen, for the same exit as theirs.
     */
    fun confirmExit(onExit: () -> Unit) {
        confirmedExit = onExit
        dialogHost.showDialog(DialogType.ConfirmExit)
    }

    /** The answer to [DialogType.ConfirmExit] that leaves. */
    fun exitConfirmed() {
        val exit = confirmedExit ?: return
        confirmedExit = null
        dialogHost.dismissDialog()
        exit()
    }

    /** The exit [DialogType.ConfirmExit] is asking about, kept only while that question is the one on screen. */
    private var confirmedExit: (() -> Unit)? = null

    /**
     * Lets the sync runs the library still owes the cloud folder happen before a desktop process ends, which is where
     * a quit leads once [requestExit] has let it through - the shell hides the window first, so the quit looks as
     * immediate as it is. An import that is being written is let finish first, for up to [EXIT_IMPORT_GRACE], since
     * its songs are written before its setlists and the import screen asked for Campfire to be kept open; one that is
     * still being read is cancelled, having written nothing, and no further batch is started. Waited for before the
     * sync run, so that the run carries the whole import. The automatic run that is waiting for the library to settle
     * is started next: dropped, the change made just before quitting would reach the other devices only the next time
     * this computer opens Campfire.
     * A run that is going is waited for, and so is one chained behind it, the metronome having been stopped first. Past
     * [EXIT_SYNC_GRACE] the run is stopped instead and its winding down waited for, briefly, since a stopped run writes its index and clears the marker
     * that would otherwise have the next launch report it as interrupted and start no run of its own. Before any of
     * that, and for up to [EXIT_STORE_GRACE] in all, the library's writes under way are let finish, the stored editor
     * draft is brought in line with the editor, written or removed, and what is still waiting for its debounce (the text
     * size, the metronome settings, the export options and the tempo and capo overrides) is written, since the process ends right after.
     *
     * @param isCalledOff Asked once everything has settled: whether something arrived meanwhile that keeps the app open. A
     *   run stopped for the process ending is then started again, since nobody asked for it to stop.
     * @return Whether the process is to end.
     */
    suspend fun settleSynchronizationBeforeExit(isCalledOff: () -> Boolean = { false }): Boolean {
        isLeaving = true
        importWork.cancel()
        // A failure or a review that is up has written nothing and has already let the import flag go, so it is dropped
        // here rather than waited for. The work going idle is waited for too, which is the cancelled preparation having
        // ended and the write having ended, and then every batch is let go of and what it staged deleted.
        withTimeoutOrNull(EXIT_IMPORT_GRACE) {
            importWork.state.first { it == ImportWorkState.IDLE }
            importWork.isImporting.first { !it }
            importWork.settleBeforeExit()
        }
        storeWhatIsHeld()
        val hasSettled = withTimeoutOrNull(EXIT_SYNC_GRACE) {
            // The state is the repository's own rather than syncState, which only follows it a hop to the main thread
            // later and would still say nothing is going for a run that has just been started.
            while (startScheduledSynchronization() != null) {
                getSyncState().first { !it.isRunning }
            }
        } != null
        if (!hasSettled) stopSynchronization()
        isLeaving = !isCalledOff()
        if (!isLeaving && !hasSettled) syncController.synchronizeLibrary()
        return isLeaving
    }

    /**
     * What a web page that has to start again by itself does first: what it alone holds is stored, and a sync run is
     * stopped rather than waited for, since the next start runs one. Nobody chose to leave, so no import is dropped as
     * [settleSynchronizationBeforeExit] drops them: one being written is let finish, and any other stays marked as
     * unfinished, which the next start says. [isLeaving] stays unset for the same reason, as the queue would let go of
     * what still waits in it.
     */
    suspend fun settleBeforeRestart() {
        withTimeoutOrNull(EXIT_IMPORT_GRACE) { importWork.state.first { it != ImportWorkState.WRITING } }
        storeWhatIsHeld()
        stopSynchronization()
    }

    /** Ends what sounds or listens, lets the writes under way finish, and stores what only the process holds. */
    private suspend fun storeWhatIsHeld() {
        // The window is already hidden, so a click still sounding while anything is waited for would come from nowhere.
        metronome.stop()
        tuner.stopListening()
        tuner.stopTone()
        // On its own, since a write a stuck disk holds is over for no cancellation, which would keep the app open for good.
        val storing = CoroutineScope(currentCoroutineContext().minusKey(Job)).async { storeOnceWritten() }
        if (withTimeoutOrNull(EXIT_STORE_GRACE) { storing.await() } == null) println("Exit: what was still to be stored is not waited for any longer")
    }

    private suspend fun storeOnceWritten() {
        // First, since a rename or a deletion still moves the draft and the tempos stored below.
        if (withTimeoutOrNull(EXIT_WRITES_GRACE) { pendingWrites.awaitUnderWay() } == null) {
            println("Exit: a library change is still being written, not waited for any longer")
        }
        // The stored draft is removed by a collector a few hops after the editor lets its text go, which a process that
        // ends now would not wait for: a Discard answered on the way out would come back as "unsaved changes restored".
        editorSession.storeEditorDraft()
        // The process ends right after this, and onCleared's detached write would race it - or, on a macOS Quit, never
        // run. Before the sync wait, so that an override written now is in the library a run that is still to start carries.
        pendingWrites.flushAll()
    }

    /** Stops a run that is going and waits, briefly, for it to wind down. */
    private suspend fun stopSynchronization() {
        syncController.cancelSynchronization()
        withTimeoutOrNull(EXIT_SYNC_STOP_GRACE) { getSyncState().first { !it.isRunning } }
    }

    private val SyncState.isRunning get() = this is SyncState.Connected && isSyncing

    /**
     * Called by the app whenever it stops being the one in front (ON_PAUSE), which is the last moment it is certainly
     * running: iOS ends a process in the background without a word, and so does Android to a task swiped away and a
     * mobile browser to a tab it wants the memory of. Stores the unsaved text as it is now, or removes what was stored when
     * there is none ([EditorSession.storeEditorDraft]). What is still waiting for its debounce is written first, its
     * overrides taken at once so that a stepper set again after the pause starts a fresh debounce; a setlist override
     * written so may reach the other devices only with the next run rather than the one started here. On the desktop a window losing focus pauses too, which only saves sooner.
     *
     * An automatic sync run that is still waiting for the library to settle starts now as well: the phones keep a run
     * alive in the background only once the app has told them about it, which it has to do before this callback is
     * over - the composition may not get another frame. So the progress of the run that is going is returned for the
     * caller to hand over there and then, rather than left to arrive through [syncState], which it would only do
     * after a hop to the main thread this callback is holding.
     */
    fun onAppPaused(): SyncProgress? {
        scope.launch { pendingWrites.flushAll() }
        val syncProgress = startScheduledSynchronization()
        scope.launch { editorSession.storeEditorDraft() }
        return syncProgress
    }

    /**
     * The view model going (the activity finished, or the desktop window disposed) does not take what is still waiting
     * for its debounce with it - the text size, the metronome settings, the export options, a tempo or a capo: those
     * are written on a scope of their own, since this one is being cancelled.
     *
     * It does take the click, though. This is the app being left rather than being sent to the background - the one is
     * a finished Activity, the other a paused one - and the click is kept alive across the background for a phone on a
     * music stand with its screen off, not for an app the user has closed; the metronome is a singleton that would
     * otherwise go on clicking, with its notification, under a process nobody is looking at any more. Unless the
     * platform only let go of its window (an Android activity destroyed without finishing, see [onHostDestroyed]),
     * where the click goes on as it does in the background, except one that cannot sound, which is stopped now instead
     * of after its grace.
     */
    fun onCleared() {
        if (isHostKeptForLater) stopSilentClick() else metronome.stop()
        // Nothing of the tuner outlives its screen, and with the view model every screen is gone.
        tuner.stopListening()
        tuner.stopTone()
        val writeWaiting = pendingWrites.takeAll()
        // Written on a scope of their own, since this one is being cancelled: each was waiting for its debounce, which
        // this scope's cancellation would otherwise drop.
        CoroutineScope(Dispatchers.Default + NonCancellable).launch {
            try {
                writeWaiting()
            } catch (exception: Exception) {
                // A bare scope has no handler, and an exception escaping it would end the process.
                println("Could not write the waiting values: ${exception.message}")
            }
        }
    }

    /** Lets go of the exits a dialog change leaves behind, as a listener of [DialogHost.setVisibleDialog]. */
    fun onBeforeDialogChange(dialogType: DialogType?) {
        // An exit the question was asked for and that is not being run is an exit that was cancelled: its caller
        // may be waiting to hear so (the macOS quit request is).
        if (dialogType != pendingExit?.question) takePendingExit()?.onCancelled?.invoke()
        if (dialogType != DialogType.ConfirmExit) confirmedExit = null
    }
}

/** Long enough for the run an edit asks for, short enough to never look hung. */
private val EXIT_SYNC_GRACE = 15.seconds
private val EXIT_SYNC_STOP_GRACE = 2.seconds

/** Long enough for a few hundred songs to be written; only a stalled disk reaches it. */
private val EXIT_IMPORT_GRACE = 30.seconds

/** A write takes milliseconds, and waits at most for a sync run's or an import's hold on one file: only a stuck disk or a huge attachment reaches it. */
private val EXIT_WRITES_GRACE = 5.seconds

/** [EXIT_WRITES_GRACE], and as long again for the draft and what was waiting for its debounce. */
private val EXIT_STORE_GRACE = 10.seconds

/**
 * The longest [AppExitController.settleSynchronizationBeforeExit] waits, its waits being one after another: the desktop
 * waits at least this long for a closing process before starting next to it (`SingleInstance.kt`).
 */
val MAX_EXIT_SETTLE_DURATION = EXIT_IMPORT_GRACE + EXIT_STORE_GRACE + EXIT_SYNC_GRACE + EXIT_SYNC_STOP_GRACE
