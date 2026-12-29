/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsHolders
import com.pandulapeter.campfire.presentation.ui.state.editor.DrawingDraft
import com.pandulapeter.campfire.presentation.ui.state.editor.drawnDraftOf
import com.pandulapeter.campfire.presentation.ui.tabs.readerTextOf
import com.pandulapeter.campfire.presentation.ui.tabs.rememberTabReading
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Drawing on the song being read: while it is on, a finger on the page draws rather than steps, the app bar holds what it
 * draws with, and what else the screen plays and opens rests ([restsWhileDrawing]). [save] writes the strokes into the song's
 * file and draws on, as the song editor's Save does; the reader's own ways out ask first ([leave]), and one nobody can answer
 * (the song gone, the screen left) saves. [draft] keeps the strokes for as long
 * as the file lacks them, in case the process ends.
 */
@Stable
internal class SongDrawingMode(
    private val write: suspend (fileName: String, edit: (String) -> String) -> DrawingWrite,
    private val draft: DrawingDraft,
    private val launch: (suspend () -> Unit) -> Job,
    private val sayNothingHere: () -> Unit,
    private val saySaved: () -> Unit,
    private val askToSave: (onAnswered: (isSaved: Boolean) -> Unit) -> Unit,
) {

    /** The song drawn on, by file name, kept once the mode is over: its page shows the strokes from here until it has read them. */
    private var drawn by mutableStateOf<Pair<String, SongDrawing>?>(null)
    private var isActive by mutableStateOf(false)
    private var isResumed by mutableStateOf(false)
    private var isSaving by mutableStateOf(false)
    private var writing: Job? = null
    private var readerSelectors: List<String>? = null

    /** What the finger draws on, null while the song is only read. */
    val active get() = drawn?.second?.takeIf { isActive }

    /** Whether Save has something to do: strokes not saved yet, or saved but gone on with before the file had them, its write failed maybe. */
    val canSave get() = active != null && !isSaving && (active?.isUnsaved == true || isResumed)

    /** Starts drawing on the song on screen, null where it cannot be drawn on. */
    var start by mutableStateOf<(() -> Unit)?>(null)
        internal set

    /** The strokes the page of [fileName] draws from here rather than from its text. */
    fun drawingOf(fileName: String) = drawn?.takeIf { it.first == fileName }?.second

    /** The drawing of [fileName], whose text is [text], to go on with where what was drawn is not in the file yet, or could not be written. */
    internal fun unwrittenOf(fileName: String, text: String) = drawingOf(fileName)?.takeIf { it.isUnwrittenIn(text) }

    /** Says that there is nothing to draw on, in the song or on the page of it shown. */
    internal fun refuse() {
        println("Drawing: refused, nothing to draw on ${if (active == null) "in the song" else "on the page"}")
        sayNothingHere()
    }

    internal fun begin(fileName: String, drawing: SongDrawing) {
        println("Drawing: started")
        drawn = fileName to drawing
        isResumed = drawing.isChanged
        isActive = true
        keepDraft()
    }

    /** Has the strokes as they are now kept beside the file. */
    internal fun keepDraft() {
        val (fileName, drawing) = drawn?.takeIf { isActive } ?: return
        draft.keep(drawing = drawing, fileName = fileName, draw = drawing::drawnOver)
    }

    /**
     * Writes the strokes of [drawing], answering whether the file holds them. Once it has ended, only what the disk refused stays
     * in [draft]. One step no cancellation divides, or what was written would stay there to be written again at the next start.
     */
    private suspend fun write(fileName: String, drawing: SongDrawing, onApplied: () -> Unit = {}) = withContext(NonCancellable) {
        var unwritten: EditorDraft? = null
        val outcome = write(fileName) { text ->
            onApplied()
            drawing.applyTo(text).also { unwritten = drawnDraftOf(fileName = fileName, text = text, drawn = it) }
        }
        if (active === drawing) draft.settle() else draft.end(drawing, refused = unwritten.takeIf { outcome == DrawingWrite.REFUSED })
        outcome == DrawingWrite.WRITTEN
    }

    /**
     * Writes what was drawn so far and draws on: the bar's Save button and its key. The strokes are the ones to go back to only
     * once the file has them, so that a failed write leaves them to be saved again, and asked about on the way out.
     */
    fun save() {
        val (fileName, drawing) = drawn?.takeIf { canSave } ?: return
        println("Drawing: saving, drawing on")
        isSaving = true
        writing = launch {
            try {
                var strokes = drawing.strokes
                val isWritten = write(fileName, drawing) { strokes = drawing.strokes }
                // Left meanwhile, the answer given then stands.
                if (isWritten && active === drawing) {
                    drawing.keep(strokes)
                    isResumed = false
                    saySaved()
                }
            } finally {
                isSaving = false
            }
        }
    }

    /**
     * Writes what was drawn so far for a process that may end right after, returning once it is in the file. In the caller's
     * own coroutine: the scope the other writes are launched in may be cancelled by now, and with it what [finish] launched
     * as the screen left just before this.
     */
    suspend fun writeBeforeLeaving() {
        writing?.join()
        val (fileName, drawing) = drawn ?: return
        if (if (isActive) drawing.isChanged else drawing.isLeftUnwritten) {
            val _ = write(fileName, drawing)
        }
    }

    /** Ends drawing, asking first where there is something to save: the bar's close button, a step back, and Escape. */
    fun leave() {
        val drawing = active ?: return
        if (!drawing.isUnsaved) return finish()
        askToSave { isSaved ->
            // The song may have gone while the question was up, which saved.
            if (active !== drawing) return@askToSave
            if (!isSaved) {
                println("Drawing: discarded")
                drawing.revert()
            }
            finish()
        }
    }

    /** Ends drawing with the strokes as they are, in the file. */
    fun finish() {
        val drawing = active ?: return
        println("Drawing: finished, ${if (drawing.isChanged) "with" else "without"} a change")
        drawing.keep()
        isActive = false
        val fileName = drawn?.first ?: return
        writing = launch { if (drawing.isChanged) write(fileName, drawing) else draft.end(drawing, refused = null) }
    }

    /**
     * Ends drawing once [fileName] is another song, or its [text] another than the one drawn on (a sync run changed it), and
     * leaves the strokes to the song's own text from there.
     */
    internal fun follow(fileName: String?, text: String?) {
        val (drawnFileName, drawing) = drawn ?: return
        if (fileName == drawnFileName && drawing.isOf(text)) return drawing.showed(text)
        finish()
        if (fileName == drawnFileName) drawn = null
    }

    /**
     * Ends drawing once the song is read for another instrument than the one with these [selectors], and leaves the strokes to
     * its text: the parts drawn on are named by their order on the page, which has others then.
     */
    internal fun followReader(selectors: List<String>?) {
        if (selectors == readerSelectors) return
        readerSelectors = selectors
        finish()
        drawn = null
    }
}

/** What became of strokes to be written: in the file, given up with the song gone, or not taken, as by a full disk. */
internal enum class DrawingWrite { WRITTEN, GONE, REFUSED }

/** The screen's [SongDrawingMode], null where a song cannot be drawn on. */
internal val LocalSongDrawingMode = staticCompositionLocalOf<SongDrawingMode?> { null }

/**
 * The [SongDrawingMode] of a song details screen on the song [fileName], whose file holds [text]: startable where it
 * [isOffered] and the song has a line to draw on. The song changing, the screen left, and a step back end it; the app no
 * longer in front, or closed, writes what is drawn so far.
 */
@Composable
internal fun rememberSongDrawingMode(
    holders: SongDetailsHolders,
    userPreferences: UserPreferences?,
    fileName: String?,
    text: String?,
    isOffered: Boolean,
): SongDrawingMode {
    val mode = remember(holders.songTextStore, holders.editorSession, holders.messageSink, holders.dialogHost) {
        SongDrawingMode(
            write = { name, edit ->
                var edited: String? = null
                var outcome = DrawingWrite.REFUSED
                holders.messageSink.changeLibrary("write the strokes drawn on a song") {
                    // The song's new name, where it was renamed elsewhere, is nowhere said: sync sees a file gone and another come.
                    if (!holders.songTextStore.editSongText(name) { text -> edit(text).also { edited = it } }) {
                        outcome = DrawingWrite.GONE
                        println("Drawing: not kept, the song's file is gone")
                        holders.messageSink.sendMessage(Message.DrawingNotKept)
                    }
                }
                // A write that failed has said so itself, and left the store with the text of before.
                if (edited != null && holders.songTextStore.songTexts.value[name] == edited) DrawingWrite.WRITTEN else outcome
            },
            draft = holders.editorSession.drawing,
            launch = holders.messageSink::launch,
            sayNothingHere = { holders.messageSink.sendMessage(Message.NothingToDrawOn) },
            saySaved = { holders.messageSink.sendMessageOnce(Message.SongSaved) },
            askToSave = { onAnswered -> holders.dialogHost.showDialog(DialogType.UnsavedDrawing(onAnswered)) },
        )
    }
    val tabs = rememberTabReading(userPreferences)
    val isAllowed = isOffered && userPreferences?.areDrawingsEnabled != false
    mode.start = if (!isAllowed || fileName == null || text == null) null else {
        {
            val drawing = mode.unwrittenOf(fileName, text) ?: SongDrawing(text = text, readerText = tabs?.readerTextOf(text) ?: text)
            if (drawing.canDraw) mode.begin(fileName, drawing) else mode.refuse()
        }
    }
    LaunchedEffect(mode) { snapshotFlow { mode.active?.strokes }.collect { mode.keepDraft() } }
    LaunchedEffect(mode, fileName, text) { mode.follow(fileName, text) }
    val selectors = tabs?.player?.selectors
    LaunchedEffect(mode, selectors) { mode.followReader(selectors) }
    // A synced preference or setlist may take the drawing away in the middle of it.
    LaunchedEffect(mode, isAllowed) { if (!isAllowed) mode.finish() }
    DisposableEffect(mode, holders.pendingWrites) {
        val release = holders.pendingWrites.hold(isUnwritten = { mode.active?.isLeftUnwritten == true }, write = mode::writeBeforeLeaving)
        onDispose {
            release()
            mode.finish()
        }
    }
    if (mode.active != null) {
        NavigationBackHandler(state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None), onBackCompleted = mode::leave)
        // The desktop's Escape, which is no back event, would leave the song.
        DisposableEffect(mode, holders.navigator.playback) {
            val leave = mode::leave
            holders.navigator.playback.register(stop = leave, stopProgress = { null })
            onDispose { holders.navigator.playback.unregister(leave) }
        }
    }
    return mode
}
