/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.importing.ImportBudget
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.io.FilenameFilter
import java.awt.Frame
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * `java.awt.FileDialog` rather than `JFileChooser`: it is the operating system's own dialog on macOS and Windows,
 * which is what a file picker is expected to look and behave like. It is given no parent window on purpose - the app
 * has exactly one, and a parentless dialog is still modal to the application.
 *
 * No file type filter: `.cho` has no registered type on any desktop platform, so filtering would hide the very files
 * the user came for. What is not a song is skipped by the import and reported afterwards.
 *
 * The dialog is shown on the AWT event thread, which is the only place a modal one blocks until it is dismissed:
 * from any other thread `isVisible = true` returns straight away and the picker would answer "nothing was picked"
 * while the dialog was still on screen. Reading and writing the files then goes back off it.
 */
object DesktopFilePicker : FilePicker {

    override suspend fun pickFiles() = pick(isPicturesOnly = false)

    override suspend fun pickImages() = pick(isPicturesOnly = true)

    /**
     * Pictures are offered alone through the dialog's filter, which macOS and Linux honour; Windows ignores it, and only
     * takes the same as a wildcard pattern in the name field.
     */
    private suspend fun pick(isPicturesOnly: Boolean): List<ImportedFile> {
        val files = withContext(Dispatchers.Main) {
            FileDialog(null as Frame?, DIALOG_TITLE, FileDialog.LOAD).run {
                isMultipleMode = true
                if (isPicturesOnly) {
                    filenameFilter = FilenameFilter { _, name -> PICTURE_EXTENSIONS.any { name.endsWith(".$it", ignoreCase = true) } }
                    if (isWindows) file = PICTURE_EXTENSIONS.joinToString(";") { "*.$it" }
                }
                isVisible = true
                this.files.orEmpty().toList()
            }
        }
        return withContext(Dispatchers.IO) {
            files.map { it.absolutePath }.readAsImportedFiles(receiver = if (isPicturesOnly) null else archiveReceiver())
        }
    }

    override suspend fun pickAttachment(): ImportedFile? {
        val file = withContext(Dispatchers.Main) {
            FileDialog(null as Frame?, DIALOG_TITLE, FileDialog.LOAD).run {
                isVisible = true
                this.files.orEmpty().firstOrNull()
            }
        } ?: return null
        return withContext(Dispatchers.IO) {
            pickedAttachment(name = file.name, size = file.length()) {
                try {
                    file.readBytes()
                } catch (exception: Exception) {
                    println("Could not read \"${file.path}\": ${exception.message}")
                    null
                }
            }
        }
    }

    override suspend fun saveFile(file: ExportedFile): Boolean {
        val chosen = withContext(Dispatchers.Main) {
            FileDialog(null as Frame?, DIALOG_TITLE, FileDialog.SAVE).run {
                this.file = file.name
                isVisible = true
                val directory = this.directory
                val name = this.file
                if (directory == null || name == null) null else File(directory, name)
            }
        }
        return withContext(Dispatchers.IO) {
            if (chosen == null) {
                file.deleteTemporaryFile()
                return@withContext false
            }
            val extended = chosen.withExtensionOf(file.name)
            try {
                file.putAt(extended)
            } catch (exception: Exception) {
                // A sandbox grants the one path the dialog returned, and a sibling with the extension added is not that
                // path: where it could not even be created, the file goes where the user said instead, without the
                // extension, rather than nowhere. One that was created and failed part way is a failure like any other.
                if (extended == chosen || extended.exists()) throw exception
                println("Could not write \"${extended.path}\", writing \"${chosen.path}\" instead: ${exception.message}")
                file.putAt(chosen)
            }
            true
        }
    }

    private const val DIALOG_TITLE = "Campfire"
}

/**
 * Puts the export at [target], which the dialog has already asked about replacing: its bytes written, or its temporary
 * file streamed into it, so it is never held in memory. Never moved: a move keeps the temporary file's permissions (on
 * Windows its access list, which names the Store package and a local account and is not the target folder's, and its
 * encryption), where a file created at the target takes the folder's own. With [isReplacedByNewFile] a file already there
 * is deleted first for the same reason: written over, it would keep what it has, so an export nobody can open could not
 * be replaced by one that opens. On Windows alone: elsewhere a file holds nothing of the kind, and a sandbox that let the
 * chosen one go but not be made again would leave neither export.
 */
internal fun ExportedFile.putAt(target: File, isReplacedByNewFile: Boolean = isWindows) {
    when (val content = content) {
        is ExportedContent.Bytes -> {
            if (isReplacedByNewFile) Files.deleteIfExists(target.toPath())
            target.writeBytes(content.bytes)
        }
        is ExportedContent.TemporaryFile -> {
            val source = Path.of(content.path)
            // Opened before the old file goes, so that a temporary file gone missing leaves the old export in place.
            Files.newInputStream(source).use { input ->
                if (isReplacedByNewFile) Files.deleteIfExists(target.toPath())
                target.outputStream().use { output -> input.copyTo(output) }
            }
            Files.deleteIfExists(source)
        }
    }
}

/** What a dismissed dialog leaves of a written export; the exports folder is emptied on launch should this fail. */
private fun ExportedFile.deleteTemporaryFile() {
    (content as? ExportedContent.TemporaryFile)?.let { Files.deleteIfExists(Path.of(it.path)) }
}

/**
 * The file the user chose, with the extension of the one the app offered put back if they typed a name without it.
 * The dialog has no file type to add one by (see [DesktopFilePicker]), and a file named without its extension is one
 * the import skips, since that is what decides what a file is. Not where a file already has that name: the dialog
 * asked about replacing the name that was typed, and nothing it did not ask about is written over, so the name is
 * then left exactly as typed. Where the name with the extension cannot even be created - the Mac App Store build's
 * sandbox grants only the path the dialog returned - the file is written under the name as typed instead.
 */
private fun File.withExtensionOf(offeredName: String): File {
    val extension = offeredName.substringAfterLast('.', missingDelimiterValue = "")
    if (extension.isEmpty() || name.endsWith(".$extension", ignoreCase = true)) return this
    val extended = File(parentFile, "$name.$extension")
    return if (extended.exists()) this else extended
}

/**
 * Reads whatever of the given paths can be read, within one [ImportBudget], which is also how a file reaches the app
 * without a dialog: as a command line argument from an "open with", or as a drop onto the window. A folder stands for
 * the files below it, in every folder inside it (see [filesBelow]), which are treated as the entries of an archive are:
 * a file the import does not know by name is read only where its first [ImportLimits.SNIFF_LENGTH] bytes say it is
 * worth it (an archive or a text under another name, never a photo or a recording by its name), and otherwise handed
 * over unread, to be reported as skipped, so that a
 * folder of photos is not read whole one file at a time. A file that was named itself is read whatever it is called. A
 * file that cannot be read, or a named one that is not there, is handed over empty, which the import reports as
 * skipped, as on Android; one bad file still does not lose the ones next to it.
 *
 * With a [receiver], an archive is not read but received into the staging folder, its copy
 * starting at once over a stream opened as it arrives (`Files.newInputStream`, which Windows opens with delete sharing,
 * so the user's file is never locked against a rename or a deletion) and closed as soon as the copy ends; whatever else
 * is read whole as before, once its first bytes have told it from an archive; the files the songs name are found beside
 * them ([withFilesBesideSongs]). Pictures picked for a song pass none.
 */
fun List<String>.readAsImportedFiles(receiver: ArchiveReceiver? = archiveReceiver()): List<ImportedFile> {
    val budget = ImportBudget()
    val read = flatMap { path ->
        val file = File(path)
        if (file.isDirectory) file.filesBelow().map { it to true } else listOf(file to false)
    }.mapNotNull { (file, isInFolder) ->
        try {
            if (isInFolder && !LibraryFiles.isImportableFileName(file.name) && (LibraryFiles.isBinaryFileName(file.name) || !file.isWorthReadingUnknown())) {
                ImportedFile.unread(file.name)
            } else if (file.isFile && receiver != null) {
                val head = Files.newInputStream(file.toPath()).use { it.readHead() }
                budget.take(
                    name = file.name,
                    size = file.length(),
                    head = head,
                    readBytes = { file.readBytes() },
                    stage = { receiver.receiveStream(name = file.name, size = file.length(), head = ByteArray(0), input = Files.newInputStream(file.toPath())) },
                )
            } else if (file.isFile) {
                budget.read(name = file.name, size = file.length()) { file.readBytes() }
            } else {
                // Reported rather than dropped: the user asked for it by opening it. On Windows the launcher also hands
                // over a name outside the system's code page with a question mark for every such character.
                println("Could not find \"${file.path}\".")
                ImportedFile.unread(file.name, ImportedFile.UnreadReason.COULD_NOT_READ)
            }
        } catch (exception: Exception) {
            println("Could not read \"${file.path}\": ${exception.message}")
            ImportedFile.unread(file.name, ImportedFile.UnreadReason.COULD_NOT_READ)
        }?.let { file to it }
    }
    return if (receiver == null) read.map { it.second } else withFilesBesideSongs(read, receiver)
}

private fun File.isWorthReadingUnknown() = ImportBudget.isWorthReadingUnknown(inputStream().use { it.readNBytes(ImportLimits.SNIFF_LENGTH) })

/**
 * The files in this folder and the folders inside it, each folder's in name order. A folder dropped on the app is a
 * library exported as folders, or songs sorted into folders by artist, so it is read to the bottom - within
 * [ImportLimits.MAX_FOLDER_DEPTH] levels and [ImportLimits.MAX_FOLDER_ENTRIES] entries, which keep a home directory
 * dropped by accident from being walked for good. Names starting with a dot are left out, folders included, and
 * unreported, as they are out of an archive: nobody chose them, and the `._` companions macOS writes next to every
 * file on a foreign volume carry a song's extension. A link to a folder is not followed, which could lead back to
 * where it started.
 */
internal fun File.filesBelow(): List<File> {
    val found = mutableListOf<File>()
    var visited = 0
    fun visit(folder: File, depth: Int) {
        for (child in folder.listFiles().orEmpty().sortedBy { it.name }) {
            if (++visited > ImportLimits.MAX_FOLDER_ENTRIES) return
            if (child.name.startsWith(".") || Files.isSymbolicLink(child.toPath())) continue
            if (child.isDirectory) {
                if (depth < ImportLimits.MAX_FOLDER_DEPTH) visit(child, depth + 1)
            } else if (child.isFile) {
                found += child
            }
        }
    }
    visit(this, depth = 1)
    return found
}
