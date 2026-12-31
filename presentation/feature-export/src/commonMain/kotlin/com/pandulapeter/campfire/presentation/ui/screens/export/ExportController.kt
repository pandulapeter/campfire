/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.domain.api.songs.GetSongContentUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.CAMPFIRE_VERSION_NAME
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.fontScale.FontScaleController
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.platform.DEVELOPER_EMAIL
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.presentation.ui.platform.PROCESS_LOG_FILE_NAME
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.platform.canShareProcessLog
import com.pandulapeter.campfire.presentation.ui.platform.readProcessLog
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.Transpositions
import com.pandulapeter.campfire.presentation.ui.print.PdfExportProgress
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The export screen and every file the app hands out: the PDF of a song or a setlist, their own files, a backup of the
 * whole library, and the one transfer - an export or an import's picker - that may run at a time.
 *
 * @param awaitTranspositions See `PlayingOverrides.awaitTranspositions`.
 * @param effectiveTempoOf The tempo a song plays at where it is opened, see `PlayingOverrides.effectiveTempoOf`.
 * @param effectiveCapoOf The fret a song is capoed at where it is opened, see `PlayingOverrides.effectiveCapoOf`.
 * @param pendingWrites What the export options are written by once they have held still, and on the way out.
 */
class ExportController(
    private val scope: CoroutineScope,
    private val dialogHost: DialogHost,
    private val messageSink: MessageSink,
    screenData: StateFlow<DataState<ScreenData>>,
    userPreferencesState: StateFlow<DataState<UserPreferences>>,
    awaitTranspositions: suspend () -> Transpositions,
    effectiveTempoOf: (songFileName: String, setlistFileName: String?, reading: Song?) -> EffectiveTempo,
    effectiveCapoOf: (songFileName: String, setlistFileName: String?, reading: Song?) -> EffectiveCapo,
    songRenderer: SongRenderer,
    getSongContent: GetSongContentUseCase,
    private val useCases: ExportUseCases,
    private val updateUserPreferences: UpdateUserPreferencesUseCase,
    pendingWrites: PendingWrites,
) {

    /**
     * The export screen's options as it last set them and not saved yet. A step of its size or its margins is a new
     * value, and saving each one would publish the preferences to every screen once a step, so they are saved the way
     * [FontScaleController.fontScalePreference] is: once they have held still, or at once when the screen goes (see [DialogHost.setVisibleDialog]). A
     * screen composed again within that moment, as a rotation does, starts from this rather than a step back.
     */
    private val printSettingsPreference = pendingWrites.preference<PrintSettings> { copy(printSettings = it) }

    /** Reads what the export screen shows and prints. */
    val printSources = PrintSourceReader(
        screenData = screenData,
        userPreferencesState = userPreferencesState,
        awaitTranspositions = awaitTranspositions,
        effectiveTempoOf = effectiveTempoOf,
        effectiveCapoOf = effectiveCapoOf,
        songRenderer = songRenderer,
        getSongContent = getSongContent,
        isExportedWithPictures = useCases.isExportedWithPictures,
    )

    private val saver = ExportSaver(messageSink = messageSink, discardExportedFile = useCases.discardExportedFile)

    val pendingPrintSettings = printSettingsPreference.pending

    /**
     * The pick, export or share that is running, from the tap until its picker has answered. A second one is ignored
     * rather than queued: a double tap on a row is one request, the platforms cannot show two pickers at once (Android
     * stacks them and routes the second answer to nobody, UIKit refuses to present over its own, the desktop nests two
     * modal dialogs), and an export builds its whole archive before its picker shows, which is seconds in which the
     * row looks as if it had not been tapped.
     */
    private var fileTransferJob: Job? = null

    /** Whether [fileTransferJob] is running, for the buttons that would start one and so would be ignored meanwhile. */
    private val _isFileTransferActive = MutableStateFlow(false)
    val isFileTransferActive = _isFileTransferActive.asStateFlow()

    /**
     * How far the export screen's PDF has been drawn, from its Save until the file is ready to be handed to the picker,
     * and null otherwise: once the picker is up there is nothing left to count, and nothing to cancel either (see
     * [cancelPdfExport]).
     */
    private val _pdfExportProgress = MutableStateFlow<PdfExportProgress?>(null)
    val pdfExportProgress = _pdfExportProgress.asStateFlow()

    private var pdfExportJob: Job? = null

    /**
     * Only as safe as the pickers are: every one of them has to answer on every way its screen can go away, since a
     * transfer that never ended would keep the app from importing or exporting anything again. Nothing that suspends
     * may come between the tap and the picker either, because the web's file input needs the tap's user activation.
     *
     * [isFileTransferActive] is cleared by the completion of the job that set it, which also comes for a job cancelled
     * before it started, where a `finally` would not run, and only while that job is still the latest: the handler of
     * one that ended late must not clear the flag of the next. The job starts once it is recorded, since the main
     * dispatcher is immediate and a block that never suspends would otherwise complete before it is.
     */
    fun launchFileTransfer(block: suspend () -> Unit): Job? {
        if (fileTransferJob?.isActive == true) return null
        _isFileTransferActive.value = true
        val job = scope.launch(start = CoroutineStart.LAZY) { block() }
        fileTransferJob = job
        job.invokeOnCompletion { if (fileTransferJob === job) _isFileTransferActive.value = false }
        job.start()
        return job
    }

    fun setPrintSettings(value: PrintSettings) = printSettingsPreference.set(value.normalized())

    /**
     * [create] draws the pages and reports each one drawn to the callback it is given. Whatever it throws, an
     * `OutOfMemoryError` included, is the export failing rather than the app: a large setlist on a phone with a small
     * heap can run out while drawing, which is reported the way any failed export is. On the web running out of memory
     * is a trap that no handler sees, so there it still ends the app.
     */
    fun exportPdf(
        filePicker: FilePicker,
        fileName: String,
        dialog: DialogType.Export,
        pageCount: Int,
        isShare: Boolean,
        create: suspend (sink: ExportSink, onPage: (done: Int) -> Unit) -> Unit,
    ) {
        // A Save kept until the pages were laid out can arrive after the screen was closed, and its picker would come up
        // over whatever is on screen by then. Equality rather than identity: the same export closed and opened again
        // while it slides away is an equal instance, and the screen still showing the old one is that export.
        if (dialogHost.visibleDialog.value != dialog) return
        val job = launchFileTransfer {
            _pdfExportProgress.value = PdfExportProgress(done = 0, total = pageCount)
            try {
                // A share leaves the screen open, since a second share or a save may follow; save() only calls onSaved for a save.
                saver.save(
                    filePicker = filePicker,
                    savedMessage = Message.PdfSaved,
                    isShare = isShare,
                    // Closed from here rather than by the screen hearing of it, which may not be composed at that moment (an
                    // Activity recreated under the picker): dismissSheet does nothing once another dialog took its place.
                    onSaved = { dialogHost.dismissSheet(dialog) },
                ) {
                    val content = try {
                        withContext(Dispatchers.Default) {
                            // Written into a file page by page, never held whole.
                            val writer = useCases.createExportFile(fileName)
                            try {
                                create(writer) { done -> _pdfExportProgress.value = PdfExportProgress(done = done, total = pageCount) }
                                writer.finish()
                            } catch (throwable: Throwable) {
                                writer.abandon()
                                throw throwable
                            }
                        }
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (throwable: Throwable) {
                        println("Could not create the PDF: ${throwable::class.simpleName}")
                        null
                    } finally {
                        // Before the picker, which cannot be cancelled from here: Android's would stay up and write the
                        // file all the same once it answered.
                        _pdfExportProgress.value = null
                    }
                    content?.let { ExportedFile(name = fileName, mimeType = ExportedFile.PDF_MIME_TYPE, content = it) }
                }
            } finally {
                _pdfExportProgress.value = null
            }
        }
        if (job != null) pdfExportJob = job
    }

    /** Stops an export that is still drawing its pages, and leaves one that has its picker up to finish. */
    fun cancelPdfExport() {
        if (_pdfExportProgress.value != null) pdfExportJob?.cancel()
    }

    /**
     * The export screen's other format: a song as its `.cho` file, a setlist as a zip of its manifest and songs, several
     * songs as a zip of those alone, each song file as [rewrite] answers it (`SongAsPlayed`) and without [leftOut]. A saved
     * file closes the screen, as a saved PDF does; the guard keeps a tap as the screen slides away from bringing a picker up over it.
     */
    fun exportFiles(
        filePicker: FilePicker,
        dialog: DialogType.Export,
        isShare: Boolean,
        leftOut: Set<ChordProExtra>,
        rewrite: (fileName: String, text: String) -> String,
    ) {
        if (dialogHost.visibleDialog.value != dialog) return
        val setlist = dialog.setlist
        launchFileTransfer {
            saver.save(
                filePicker = filePicker,
                savedMessage = when {
                    setlist != null -> Message.SetlistExported
                    dialog.songs.isNotEmpty() -> Message.SongsExported
                    else -> Message.SongExported
                },
                isShare = isShare,
                // Building a setlist's archive reads every song it names, which can outlast a Back on a slow disk; a file
                // finished for a screen that has gone would bring its picker up over whatever is on screen by then.
                isWanted = { dialogHost.visibleDialog.value == dialog },
                onSaved = { dialogHost.dismissSheet(dialog) },
            ) {
                if (leftOut.isNotEmpty()) println("Exporting without ${leftOut.joinToString()}.")
                when {
                    setlist != null -> useCases.exportSetlist(setlistFileName = setlist.fileName, leftOut = leftOut)
                    dialog.songs.isNotEmpty() -> useCases.exportSongs(fileNames = dialog.songs.map { it.fileName }, isArchive = true, leftOut = leftOut, rewrite = rewrite)
                    else -> useCases.exportSongs(fileNames = listOf(requireNotNull(dialog.song).fileName), isArchive = false, leftOut = leftOut, rewrite = rewrite)
                }
            }
        }
    }

    /**
     * A link's QR code, saved as a picture, which leaves the screen open: the link may still be copied or shared. [png]
     * draws it off the main thread, where a large symbol's picture is a moment's work.
     */
    fun exportQrCode(filePicker: FilePicker, dialog: DialogType.Export, fileName: String, png: suspend () -> ByteArray) {
        if (dialogHost.visibleDialog.value != dialog) return
        launchFileTransfer {
            saver.save(filePicker = filePicker, savedMessage = Message.QrCodeSaved) {
                ExportedFile(fileName, ExportedFile.PNG_MIME_TYPE, withContext(Dispatchers.Default) { png() })
            }
        }
    }

    /** Hands a link to the platform's share sheet, while the export screen it was made on is still open. */
    fun shareLink(filePicker: FilePicker, dialog: DialogType.Export, link: String, subject: String) {
        if (dialogHost.visibleDialog.value != dialog) return
        shareLink(filePicker = filePicker, link = link, subject = subject)
    }

    /** Hands a link to the platform's share sheet, as one transfer, since the sheet cannot be up twice either. */
    fun shareLink(filePicker: FilePicker, link: String, subject: String) {
        launchFileTransfer {
            try {
                filePicker.shareText(text = link, subject = subject)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                println("Could not share the link: ${exception.message}")
                messageSink.sendMessage(Message.ExportFailed)
            }
        }
    }

    /**
     * The library's export as Settings asks for it: its sheet ([DialogType.ExportLibrary]) where its songs hold anything to
     * leave out, else its zip at once, as there is nothing to choose.
     */
    fun exportLibrary(filePicker: FilePicker) = launchFileTransfer {
        val extras = try {
            useCases.findLibraryExtras()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            println("Could not search the library for its export: ${exception::class.simpleName}")
            emptySet()
        }
        when {
            extras.isEmpty() -> saveLibrary(filePicker, leftOut = emptySet())
            // The search of a large library can end over something else the user has opened meanwhile.
            dialogHost.visibleDialog.value == null -> dialogHost.setVisibleDialog(DialogType.ExportLibrary(extras))
        }
    }

    /** The whole library without [leftOut], which its sheet closes for. */
    fun exportLibrary(filePicker: FilePicker, leftOut: Set<ChordProExtra>) = launchFileTransfer { saveLibrary(filePicker, leftOut) }

    private suspend fun saveLibrary(filePicker: FilePicker, leftOut: Set<ChordProExtra>) {
        if (leftOut.isNotEmpty()) println("Exporting the library without ${leftOut.joinToString()}.")
        var skippedFileNames = emptyList<String>()
        saver.save(
            filePicker = filePicker,
            savedMessage = Message.LibraryExported,
            // After the save rather than instead of it: the archive is a real copy of everything that could be read,
            // and what it is missing is the one thing the user could not otherwise find out.
            warnings = { listOfNotNull(skippedFileNames.takeIf { it.isNotEmpty() }?.let(Message::ExportSkippedFiles)) },
        ) {
            useCases.exportLibrary(leftOut)?.also { skippedFileNames = it.skippedFileNames }?.file
        }
    }

    /**
     * Attaches the process log ([readProcessLog]) to a new mail to the developer where the platform can, and otherwise
     * hands it to the share sheet, or to a save dialog where there is none either. It goes under a first line naming the
     * version and the build, which the log itself says nothing about.
     */
    fun sendProcessLog(filePicker: FilePicker) = launchFileTransfer {
        val file = withContext(Dispatchers.Default) { readProcessLog() }?.let { log ->
            ExportedFile(
                name = PROCESS_LOG_FILE_NAME,
                mimeType = ExportedFile.TEXT_MIME_TYPE,
                bytes = "Campfire $CAMPFIRE_VERSION_NAME (${appBuild.name.lowercase()})\n\n$log".encodeToByteArray(),
            )
        }
        val isEmailed = file != null && filePicker.canEmailFiles && try {
            filePicker.emailFile(file = file, to = DEVELOPER_EMAIL, subject = "Campfire $CAMPFIRE_VERSION_NAME log")
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            println("Could not email the log: ${exception.message}")
            false
        }
        if (!isEmailed) saver.save(filePicker = filePicker, savedMessage = Message.ProcessLogSaved, isShare = filePicker.canShareProcessLog) { file }
    }

    /** For the Android shell, whose picker can finish an export long after the coroutine that asked for it is gone. */
    fun onExportFailed() {
        messageSink.sendMessage(Message.ExportFailed)
    }

    /** For the shells, which are what opens a link and so what finds out that nothing did. */
    fun onLinkNotOpened(url: String) {
        messageSink.sendMessage(Message.LinkNotOpened(url))
    }

    /** Writes the export options at once, for the export screen going. */
    fun flushPrintSettings() {
        scope.launch { printSettingsPreference.flush(updateUserPreferences::invoke) }
    }

    init {
        // What an earlier process left in the exports folder: a crash under an export, a share another app has read.
        scope.launch { useCases.clearExportFiles() }
    }
}
