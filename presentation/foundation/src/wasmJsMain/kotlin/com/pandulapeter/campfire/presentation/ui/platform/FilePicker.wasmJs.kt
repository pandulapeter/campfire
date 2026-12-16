/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.data.model.web.toByteArray
import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.importing.ImportBudget
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.songFileReferenceKey
import com.pandulapeter.campfire.data.model.web.PickedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import org.khronos.webgl.Int8Array
import org.khronos.webgl.toInt8Array
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.JsArray
import kotlin.js.JsString
import kotlin.js.get
import kotlin.js.Promise

/**
 * The browser has no file dialog of its own to call: picking is a hidden `<input type="file">` that is clicked, and
 * saving is a `Blob` behind an `<a download>`. Both live in a `js(...)` block for the same reason the OPFS storage
 * does - crossing the Kotlin/Wasm boundary once per step is far cheaper than once per element.
 *
 * Sharing is the Web Share API where the browser has it (the phones' browsers, Safari, Chrome and Edge on Windows and
 * ChromeOS; not Firefox on a computer), each kind of file asked about separately, since every browser keeps its own list
 * of the kinds it lets out.
 *
 * An archive or a PDF is handed over as the `File` its export was written into in the origin private file system,
 * which the browser reads from disk, never copied into the page's memory. It is left there, since a download or a
 * share may still be reading it after the call returns: the next export of the name replaces it, and the next launch
 * empties the folder.
 */
object WebFilePicker : FilePicker {

    override suspend fun pickFiles(): List<ImportedFile> =
        openFileInput(accept = "").await<JsArray<JsAny>?>()?.toImportedFiles(receiver = archiveReceiver()).orEmpty()

    /** HEIC and HEIF only where the browser decodes them for the re-encoder to convert (Safari), never to be refused. */
    override suspend fun pickImages(): List<ImportedFile> {
        val converted = if (canDecodeHeic()) listOf("image/heic", "image/heif", ".heic", ".heif") else emptyList()
        val accept = (PICTURE_MIME_TYPES + PICTURE_EXTENSIONS.map { ".$it" } + converted).joinToString(",")
        return openFileInput(accept = accept).await<JsArray<JsAny>?>()?.toImportedFiles().orEmpty()
    }

    /** The first file picked, its size known before it is read, so one too large is never copied into the page. */
    override suspend fun pickAttachment(): ImportedFile? {
        val file = openFileInput(accept = "").await<JsArray<JsAny>?>()?.takeIf { it.length > 0 }?.get(0) ?: return null
        val (name, size) = try {
            fileName(file).toString() to fileSize(file).toLong()
        } catch (_: Throwable) {
            return null
        }
        return pickedAttachment(name = name, size = size) {
            try {
                fileBytes(file).await<JsAny?>()?.toByteArray()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Throwable) {
                println("Could not read \"$name\": ${exception.message}")
                null
            }
        }
    }

    /**
     * A download rather than a dialog: the browser decides where it lands, and there is no way to hear whether the
     * user kept it, so this is optimistic by necessity.
     */
    override suspend fun saveFile(file: ExportedFile): Boolean {
        downloadFile(name = file.name, mimeType = file.mimeType, blob = file.blob())
        return true
    }

    override val canShare = isWebShareAvailable()

    override fun canShareFile(fileName: String, mimeType: String) = canShareFiles(name = fileName, mimeType = mimeType)

    /**
     * The browser lets a share out only within a few seconds of a press, which a long PDF can outlast while it is drawn: a
     * share refused for that, or for anything but the user closing the sheet, is downloaded instead, so the file the user
     * asked for still comes out.
     */
    override suspend fun shareFile(file: ExportedFile): Boolean {
        if (!canShareFile(fileName = file.name, mimeType = file.mimeType)) return saveFile(file)
        return when (shareFileData(name = file.name, mimeType = file.mimeType, blob = file.blob()).await<JsString>().toString()) {
            SHARED -> true
            DISMISSED -> false
            else -> saveFile(file)
        }
    }

    /**
     * A link has no download to fall back to, so a share the browser refused (a lost press, another share still open, a
     * payload it does not take) throws for the caller to report instead of passing for a dismissal. Only a bare address goes
     * as the share's `url`: a sentence there is resolved against the page's own address, and the sheet's Copy then copies
     * that made-up link, so anything else goes as its `text`.
     */
    override suspend fun shareText(text: String, subject: String) = when (
        val result = (if (text.isBareLink()) shareUrl(url = text, title = subject) else sharePlainText(text = text, title = subject))
            .await<JsString>().toString()
    ) {
        SHARED -> true
        DISMISSED -> false
        else -> throw IllegalStateException("The browser refused to share the link (${result.removePrefix(REFUSED_PREFIX)}).")
    }

    init {
        startHeicDecodingProbe()
    }
}

/** The export as a `Blob`: its bytes, or its file in the origin private file system, by the path from its root. */
internal suspend fun ExportedFile.blob(): JsAny = when (val content = content) {
    is ExportedContent.Bytes -> bytesBlob(content.bytes.toInt8Array(), mimeType)
    is ExportedContent.TemporaryFile -> opfsFile(content.path).await()
}

private fun bytesBlob(bytes: Int8Array, mimeType: String): JsAny = js("new Blob([bytes], { type: mimeType })")

private fun opfsFile(path: String): Promise<JsAny> = js(
    """(async function () {
        var segments = path.split('/');
        var directory = await navigator.storage.getDirectory();
        for (var i = 0; i < segments.length - 1; i++) directory = await directory.getDirectoryHandle(segments[i]);
        return (await directory.getFileHandle(segments[segments.length - 1])).getFile();
    })()"""
)

private const val SHARED = "shared"
private const val DISMISSED = "dismissed"
private const val REFUSED_PREFIX = "refused:"

private fun isWebShareAvailable(): Boolean = js("typeof navigator.share === 'function'")

/** Asked with an empty file, since the browser decides by the name and the type alone. */
private fun canShareFiles(name: String, mimeType: String): Boolean = js(
    """(function () {
        try {
            return typeof navigator.canShare === 'function' && navigator.canShare({ files: [new File([], name, { type: mimeType })] });
        } catch (error) {
            return false;
        }
    })()"""
)

/** Resolves with `shared`, with `dismissed` where the user closed the sheet (an `AbortError`), or with `refused`. */
private fun shareFileData(name: String, mimeType: String, blob: JsAny): Promise<JsString> = js(
    """navigator.share({ files: [new File([blob], name, { type: mimeType })] }).then(
        function () { return 'shared'; },
        function (error) { return error && error.name === 'AbortError' ? 'dismissed' : 'refused'; }
    )"""
)

/** Resolves with `shared`, with `dismissed` where the user closed the sheet (an `AbortError`), or with `refused:` and the error's name. */
private fun shareUrl(url: String, title: String): Promise<JsString> = js(
    """navigator.share({ url: url, title: title }).then(
        function () { return 'shared'; },
        function (error) { return error && error.name === 'AbortError' ? 'dismissed' : 'refused:' + (error && error.name); }
    )"""
)

/** Resolves as [shareUrl] does. */
private fun sharePlainText(text: String, title: String): Promise<JsString> = js(
    """navigator.share({ text: text, title: title }).then(
        function () { return 'shared'; },
        function (error) { return error && error.name === 'AbortError' ? 'dismissed' : 'refused:' + (error && error.name); }
    )"""
)

private fun String.isBareLink() = none { it.isWhitespace() } && (startsWith("https://") || startsWith("http://"))

/**
 * Resolves with the picked files (of the kinds [accept] lists, as an `<input>`'s `accept`, where it is not empty), or
 * with an empty list when the dialog was dismissed. A dismissed dialog is the input's `cancel` event where the browser
 * fires one. Where it does not, the window regaining focus without a `change` following it is taken to mean one - after
 * a wait long enough for a large selection, which some browsers deliver well after the window already has its focus
 * back, to arrive first. A click with no user activation behind it (the press long gone, or a pick started by no press)
 * opens no dialog, and then no event at all follows: it resolves with nothing picked at once, since a promise left
 * pending would hold the caller's one transfer at a time, and every later pick with it, until a reload.
 */
private fun openFileInput(accept: String): Promise<JsArray<JsAny>?> = js(
    """(function () {
        return new Promise(function (resolve) {
            if (navigator.userActivation && !navigator.userActivation.isActive) {
                resolve([]);
                return;
            }
            var input = document.createElement('input');
            input.type = 'file';
            input.multiple = true;
            if (accept) input.accept = accept;
            input.style.display = 'none';
            document.body.appendChild(input);
            var isDone = false;
            function finish(files) {
                if (isDone) return;
                isDone = true;
                window.removeEventListener('focus', onFocus);
                input.remove();
                resolve(files);
            }
            function onFocus() {
                setTimeout(function () { finish([]); }, 1500);
            }
            input.addEventListener('change', function () { finish(Array.prototype.slice.call(input.files)); });
            input.addEventListener('cancel', function () { finish([]); });
            window.addEventListener('focus', onFocus);
            input.click();
        });
    })()"""
)

private fun fileName(file: JsAny): JsString = js("file.name")

private fun fileSize(file: JsAny): Double = js("file.size")

/** The first [length] bytes of [file], or null where the browser cannot read it, as [fileBytes] does. */
private fun fileHead(file: JsAny, length: Int): Promise<JsAny?> = js(
    """file.slice(0, length).arrayBuffer().then(
        function (buffer) { return new Uint8Array(buffer); },
        function () { return null; }
    )"""
)

private fun droppedFile(item: JsAny): JsAny = js("item.file")

private fun isDroppedInFolder(item: JsAny): Boolean = js("item.isInFolder")

/** The folder of a dropped folder's file within the drop (`/Songs/A`), or null for a file dropped on its own. */
private fun droppedFolderOf(item: JsAny): String? = js("item.path ? item.path.substring(0, item.path.lastIndexOf('/')) : null")

/**
 * Resolves with null instead of rejecting for a file the browser cannot read: a dropped directory where the
 * browser hands one over as a `File`, or a file that was moved or deleted after it was chosen. A `Uint8Array`, which
 * `toByteArray` carries across in chunks, where an `Int8Array`'s own conversion makes one call per byte.
 */
private fun fileBytes(file: JsAny): Promise<JsAny?> = js(
    """file.arrayBuffer().then(
        function (buffer) { return new Uint8Array(buffer); },
        function () { return null; }
    )"""
)

/** The address outlives the click by minutes, since Safari on iOS reads it only once its own question about the download is answered. */
internal fun downloadFile(name: String, mimeType: String, blob: JsAny): Unit = js(
    """(function () {
        var url = URL.createObjectURL(new File([blob], name, { type: mimeType }));
        var link = document.createElement('a');
        link.href = url;
        link.download = name;
        document.body.appendChild(link);
        link.click();
        link.remove();
        setTimeout(function () { URL.revokeObjectURL(url); }, 600000);
    })()"""
)

/**
 * Files dropped anywhere on the page. The browser navigates away to a dropped file unless both events have their
 * default prevented, so the listeners are attached for the lifetime of the page the first time this is collected.
 *
 * Drops are handed over one list at a time through a promise rather than a callback: a Kotlin lambda cannot cross
 * into a `js` block, and a promise is what the rest of this file already speaks.
 */
fun droppedFiles(): Flow<List<ImportedFile>> = flow {
    listenForDrops(
        maxDepth = ImportLimits.MAX_FOLDER_DEPTH,
        maxEntries = ImportLimits.MAX_FOLDER_ENTRIES,
    )
    while (true) {
        emit(nextDrop().await<JsArray<JsAny>?>()?.toImportedFiles(isDrop = true, receiver = archiveReceiver()).orEmpty())
    }
}.catch { exception ->
    // The collector is a LaunchedEffect at the root of the app, and what leaves one of those takes the
    // composition with it. Losing drag and drop is the smaller loss.
    println("Could not read the dropped files: ${exception.message}")
}

/**
 * Read within one [ImportBudget], which is what keeps a file the import would not look inside out of memory. A drop's
 * items are the files paired with whether they came out of a folder (see [listenForDrops]); a pick's are the files.
 * With a [receiver], an archive is not read but received into the staging folder, the
 * `File` copied there in JavaScript a range at a time (`ReceivedArchive.take`), its bytes never crossing into Wasm.
 */
private suspend fun JsArray<JsAny>.toImportedFiles(isDrop: Boolean = false, receiver: ArchiveReceiver? = null): List<ImportedFile> {
    val budget = ImportBudget()
    val read = (0 until length).mapNotNull { index ->
        get(index)?.let { item ->
            val file = if (isDrop) droppedFile(item) else item
            file.toImportedFile(budget, isInFolder = isDrop && isDroppedInFolder(item), receiver = receiver)
                ?.let { file to if (isDrop) it.copy(folder = droppedFolderOf(item)) else it }
        }
    }
    if (!isDrop || receiver == null) return read.map { it.second }
    // What a folder's walk left unread (its pictures and recordings) is received after all where one of its songs names it.
    val named = read.flatMapTo(hashSetOf()) { (_, imported) -> imported.songFileSources.mapNotNull(::songFileReferenceKey) }
    return read.map { (file, imported) ->
        val isWanted = imported.bytes.isEmpty() && imported.receiving == null && !imported.isTooLarge &&
            LibraryFiles.isAttachmentFileName(imported.name) && LibraryFiles.identityKey(imported.name) in named
        val size = if (isWanted) fileSize(file).toLong() else 0L
        if (size in 1..ImportLimits.MAX_ATTACHMENT_FILE_SIZE) {
            receiver.receiveCompanion(name = imported.name, announcedSize = size) { archive -> archive.take(file = PickedFile(file), size = size) {} }
                .copy(folder = imported.folder)
        } else {
            imported
        }
    }
}

/**
 * One unreadable file must not lose the ones that came with it, and a drop has no caller to catch for it: whatever
 * is thrown here ends [droppedFiles] for the rest of the session. A file that cannot be read arrives empty
 * instead of being left out, because an empty file is one the import reports as skipped - so the user is told,
 * where leaving it out would say nothing at all.
 *
 * A file that came out of a dropped folder under a name the import does not know is read only where its first
 * [ImportLimits.SNIFF_LENGTH] bytes say it is worth it, as the desktop's folder walk decides: a folder of photos would
 * otherwise be read whole, one file at a time. One picked or dropped on its own is read whatever it is called.
 *
 * `Throwable` rather than `Exception`: what a `js(...)` block throws arrives as a `JsException`, which is not an
 * `Exception`, and what a rejected promise arrives as is the coroutines library's business.
 */
private suspend fun JsAny.toImportedFile(budget: ImportBudget, isInFolder: Boolean, receiver: ArchiveReceiver?): ImportedFile? {
    val (name, size) = try {
        fileName(this).toString() to fileSize(this).toLong()
    } catch (_: Throwable) {
        return null
    }
    if (isInFolder && !LibraryFiles.isImportableFileName(name) && (LibraryFiles.isBinaryFileName(name) || !isWorthReading())) {
        return ImportedFile.unread(name)
    }
    if (receiver == null) return budget.read(name = name, size = size) { readWhole(name) }
    val head = try {
        fileHead(this, ImportLimits.SNIFF_LENGTH).await<JsAny?>()?.toByteArray()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Throwable) {
        println("Could not read \"$name\": ${exception.message}")
        null
    } ?: return ImportedFile.unread(name)
    val file = PickedFile(this)
    return budget.take(
        name = name,
        size = size,
        head = head,
        readBytes = { readWhole(name) },
        stage = { receiver.receive(name = name, announcedSize = size) { archive -> archive.take(file = file, size = size) {} } },
    )
}

private suspend fun JsAny.readWhole(name: String) = try {
    fileBytes(this).await<JsAny?>()?.toByteArray()
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Throwable) {
    println("Could not read \"$name\": ${exception.message}")
    null
} ?: ByteArray(0)

private suspend fun JsAny.isWorthReading() = try {
    fileHead(this, ImportLimits.SNIFF_LENGTH).await<JsAny?>()?.toByteArray()?.let(ImportBudget::isWorthReadingUnknown) == true
} catch (exception: CancellationException) {
    throw exception
} catch (_: Throwable) {
    false
}

/**
 * A dropped folder is read to the bottom, as the desktop's is (`filesBelow`): each folder's files in name order,
 * within [maxDepth] levels and [maxEntries] entries so that a home directory dropped by accident is not walked for
 * good. Every file is handed over as `{ file, isInFolder, path }`, and what is read of one from a folder is decided in
 * [toImportedFile], as an archive's entries are decided by the reader. Names starting with a dot are left out of a
 * folder, folders included, and unreported, as they are out of an archive - nobody chose those, and the `._`
 * companions macOS writes next to every file on a foreign volume carry a song's extension.
 *
 * `webkitGetAsEntry` and `getAsFile` are only answered while the `drop` handler is running, so every item is asked
 * before the handler returns and the reading happens afterwards. Nothing here rejects: an entry that cannot be
 * read resolves to nothing, and a browser without `webkitGetAsEntry` hands a folder over as a `File` that
 * [fileBytes] then reports as unreadable.
 */
private fun listenForDrops(maxDepth: Int, maxEntries: Int): Unit = js(
    """(function () {
        if (window.__campfireDropsReady) return;
        window.__campfireDropsReady = true;
        window.__campfireDrops = [];
        window.__campfireDropResolve = null;
        function stop(event) { event.preventDefault(); event.stopPropagation(); }
        function fileOf(entry) {
            return new Promise(function (resolve) {
                entry.file(resolve, function () { resolve(null); });
            });
        }
        function childrenOf(directory) {
            return new Promise(function (resolve) {
                var reader = directory.createReader();
                var children = [];
                function read() {
                    reader.readEntries(function (batch) {
                        if (batch.length === 0) { resolve(children); return; }
                        children = children.concat(Array.prototype.slice.call(batch));
                        read();
                    }, function () { resolve(children); });
                }
                read();
            });
        }
        function filesIn(directory, depth, entries) {
            return childrenOf(directory).then(function (children) {
                var groups = [];
                children
                    .sort(function (first, second) { return first.name < second.name ? -1 : first.name > second.name ? 1 : 0; })
                    .forEach(function (child) {
                        if (entries.left-- <= 0 || child.name.charAt(0) === '.') return;
                        if (child.isDirectory) {
                            if (depth < maxDepth) groups.push(filesIn(child, depth + 1, entries));
                        } else if (child.isFile) {
                            groups.push(fileOf(child).then(function (file) { return [{ file: file, isInFolder: true, path: child.fullPath }]; }));
                        }
                    });
                return Promise.all(groups).then(function (found) { return [].concat.apply([], found); });
            });
        }
        function collect(dataTransfer) {
            var pending = [];
            var items = dataTransfer.items;
            if (items && items.length > 0) {
                for (var i = 0; i < items.length; i++) {
                    if (items[i].kind !== 'file') continue;
                    var entry = items[i].webkitGetAsEntry ? items[i].webkitGetAsEntry() : null;
                    if (entry && entry.isDirectory) {
                        pending.push(filesIn(entry, 1, { left: maxEntries }));
                    } else {
                        var file = items[i].getAsFile();
                        if (file) pending.push(Promise.resolve([{ file: file, isInFolder: false }]));
                    }
                }
            } else if (dataTransfer.files && dataTransfer.files.length > 0) {
                pending.push(Promise.resolve(Array.prototype.slice.call(dataTransfer.files).map(function (file) {
                    return { file: file, isInFolder: false };
                })));
            }
            if (pending.length === 0) return null;
            return Promise.all(pending).then(function (groups) {
                var files = [];
                groups.forEach(function (group) {
                    group.forEach(function (item) { if (item.file) files.push(item); });
                });
                return files;
            }, function () { return []; });
        }
        window.addEventListener('dragover', stop);
        window.addEventListener('drop', function (event) {
            stop(event);
            var files = event.dataTransfer ? collect(event.dataTransfer) : null;
            if (!files) return;
            if (window.__campfireDropResolve) {
                var resolve = window.__campfireDropResolve;
                window.__campfireDropResolve = null;
                resolve(files);
            } else {
                window.__campfireDrops.push(files);
            }
        });
    })()"""
)

private fun nextDrop(): Promise<JsArray<JsAny>?> = js(
    """(function () {
        if (window.__campfireDrops.length > 0) return Promise.resolve(window.__campfireDrops.shift());
        return new Promise(function (resolve) { window.__campfireDropResolve = resolve; });
    })()"""
)
