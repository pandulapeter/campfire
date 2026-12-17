/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.library.ExportedFile
import com.pandulapeter.campfire.data.model.importing.ImportBudget
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.ui.platform.ArchiveReceiver
import com.pandulapeter.campfire.presentation.ui.platform.FilePicker
import com.pandulapeter.campfire.presentation.ui.platform.archiveReceiver
import com.pandulapeter.campfire.presentation.ui.platform.readHeadAt
import com.pandulapeter.campfire.presentation.ui.platform.receiveUrl
import com.pandulapeter.campfire.presentation.ui.platform.pickedAttachment
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSDataReadingMappedIfSafe
import platform.Foundation.NSError
import platform.Foundation.NSFileCoordinator
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL
import platform.MessageUI.MFMailComposeResult
import platform.MessageUI.MFMailComposeViewController
import platform.MessageUI.MFMailComposeViewControllerDelegateProtocol
import platform.PhotosUI.PHPickerViewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIPresentationController
import platform.UIKit.popoverPresentationController
import platform.UIKit.presentationController
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeGIF
import platform.UniformTypeIdentifiers.UTTypeHEIC
import platform.UniformTypeIdentifiers.UTTypeHEIF
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.UniformTypeIdentifiers.UTTypeJPEG
import platform.UniformTypeIdentifiers.UTTypePNG
import platform.UniformTypeIdentifiers.UTTypeWebP
import platform.UniformTypeIdentifiers.UTTypeZIP
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.coroutines.resume

/**
 * The iOS document picker. It lives in the app module rather than in `:presentation` so that the shared UI module
 * stays free of UIKit, the same reason opening a URL is handed in from here.
 *
 * @param viewController The controller to present the picker from, which is the one hosting the Compose UI.
 */
internal class IosFilePicker(
    private val viewController: () -> UIViewController,
) : FilePicker {

    // UIKit keeps only a weak reference to a delegate, so the one that is in flight is held here, with the way to answer
    // its caller should its picker go away without a word.
    private var delegate: NSObject? = null
    private var finishPendingPicker: (() -> Unit)? = null

    // From the moment a picker is presented until UIKit has finished showing it. Photos runs out of the app's process and
    // is not even the presented controller until it appears, seconds later the first time, so a second pick asked for
    // meanwhile (the button that opened it pressed again) would take the first one for a picker gone without a word,
    // answer it with nothing, and present another.
    private var isPresenting = false

    // Everything, not just plain text: ".cho" is not a type iOS knows, so a narrower list would grey the songs out in the
    // picker. What is not a song is skipped by the import and reported afterwards.
    override suspend fun pickFiles() = pick(listOf(UTTypeData, UTTypeZIP), isImport = true)

    // HEIC and HEIF too, what the camera saves, which the editor converts.
    override suspend fun pickImages() = pick(listOf(UTTypePNG, UTTypeJPEG, UTTypeGIF, UTTypeWebP, UTTypeHEIC, UTTypeHEIF))

    override val canPickPhotos = true

    // A Photos picker whose view was loaded ahead of the pick (preparePhotos), which starts its connection to the process
    // it runs in: the first one a process presents takes about three seconds to appear otherwise, measured on the
    // simulator, a second about half a second.
    private var preparedPhotoPicker: PHPickerViewController? = null
    private var isPreparedPhotoPickerMultiple = false

    override fun preparePhotos(isMultiple: Boolean) {
        if (preparedPhotoPicker != null && isPreparedPhotoPickerMultiple == isMultiple) return
        preparedPhotoPicker = photoPickerController(isMultiple).apply { loadViewIfNeeded() }
        isPreparedPhotoPickerMultiple = isMultiple
    }

    override suspend fun pickPhotos(isMultiple: Boolean): List<ImportedFile> {
        val results = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val controller = preparedPhotoPicker?.takeIf { isPreparedPhotoPickerMultiple == isMultiple } ?: photoPickerController(isMultiple)
                preparedPhotoPicker = null
                val pickerDelegate = PhotoPickerDelegate { results ->
                    delegate = null
                    finishPendingPicker = null
                    continuation.resume(results)
                }
                controller.delegate = pickerDelegate
                present(controller, pickerDelegate, pickerDelegate::finishWithNothing)
            }
        }
        return withContext(Dispatchers.IO) { results.readPhotos() }
    }

    private suspend fun pick(contentTypes: List<UTType>, isImport: Boolean = false): List<ImportedFile> {
        val urls = suspendCancellableCoroutine<List<NSURL>> { continuation ->
            val controller = UIDocumentPickerViewController(forOpeningContentTypes = contentTypes, asCopy = true)
            controller.allowsMultipleSelection = true
            presentDocumentPicker(controller) { urls -> continuation.resume(urls) }
        }
        return withContext(Dispatchers.IO) {
            val budget = ImportBudget()
            val receiver = if (isImport) archiveReceiver() else null
            urls.map { url ->
                val isCopy = url.isTemporaryCopy()
                url.readImportedFile(budget, receiver = receiver, isOwnedCopy = isCopy).also {
                    // The picker was asked for copies, so this file is the app's own and nobody else's. Deleted
                    // whether it could be read or not: nothing will come back for it. A file opened in place is
                    // never one of these - that path is IosFileImport's, and it makes the same distinction. An
                    // archive being received is moved into the staging folder instead, which deletes what it leaves.
                    if (isCopy && it?.receiving == null) url.deleteTemporaryFile()
                } ?: ImportedFile.unread(url.lastPathComponent.orEmpty(), ImportedFile.UnreadReason.COULD_NOT_READ)
            }
        }
    }

    /**
     * Any one file, as a copy the app owns (so no coordinated read), its bytes mapped rather than loaded until they are
     * known to fit. The copy is deleted once read.
     */
    @OptIn(ExperimentalForeignApi::class)
    override suspend fun pickAttachment(): ImportedFile? {
        val url = suspendCancellableCoroutine<List<NSURL>> { continuation ->
            val controller = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeItem), asCopy = true)
            presentDocumentPicker(controller) { urls -> continuation.resume(urls) }
        }.firstOrNull() ?: return null
        return withContext(Dispatchers.IO) {
            // Mapped, so its length is known before anything is copied into the heap.
            val data = NSData.dataWithContentsOfURL(url, options = NSDataReadingMappedIfSafe, error = null)
            pickedAttachment(name = url.lastPathComponent.orEmpty(), size = data?.length?.toLong()) { data?.toByteArray() }
                .also { if (url.isTemporaryCopy()) url.deleteTemporaryFile() }
        }
    }

    override suspend fun saveFile(file: ExportedFile): Boolean {
        // The picker exports a file that already exists, so bytes go to a temporary one first.
        val url = file.toTemporaryFile()
        return try {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { continuation ->
                    presentDocumentPicker(UIDocumentPickerViewController(forExportingURLs = listOf(url))) { urls -> continuation.resume(urls.isNotEmpty()) }
                }
            }
        } finally {
            // After the picker has answered, never before: an export that the user confirmed is the picker moving
            // this very file to where they chose. What is left here is the cancelled case - and, where the move
            // happened, a file that is already gone, which removing is a no-op.
            withContext(NonCancellable + Dispatchers.IO) { url.deleteTemporaryFile() }
        }
    }

    override val canShare = true

    override suspend fun shareFile(file: ExportedFile): Boolean {
        val url = file.toTemporaryFile()
        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val host = viewController()
                // UIKit refuses a second presentation with nothing but a log line, so a share asked for while another
                // sheet is up - or is still sliding away, which is where a picker's own callback leaves it - would
                // otherwise be reported as a share that happened.
                if (host.presentedViewController != null) {
                    url.deleteTemporaryFile()
                    continuation.resume(false)
                } else {
                    // The sheet hands out copies and never takes the file away, so this is the only moment it is
                    // certainly finished with: an activity that is still reading it has not returned yet. A handler
                    // that never runs costs one file that iOS purges on its own, which is why the caller is still
                    // answered from the presentation rather than from here.
                    host.presentShareSheet(item = url) { url.deleteTemporaryFile() }
                    // Resumed as the sheet is shown rather than from its completionWithItemsHandler: nothing acts on
                    // whether a share was completed, and a handler UIKit never calls - it promises nothing for a
                    // controller torn down underneath it - would leave the caller suspended, holding the one file
                    // transfer and so every later export, share and import. Android's chooser is fire and forget too.
                    continuation.resume(true)
                }
            }
        }
    }

    /** A bare address goes out as an `NSURL` (a link in Messages, Mail, AirDrop), a sentence as text: iOS 17 would encode it into one. */
    override suspend fun shareText(text: String, subject: String): Boolean = withContext(Dispatchers.Main) {
        val host = viewController()
        // Refused with nothing but a log line while another sheet is up, as a file's share is.
        if (host.presentedViewController != null) return@withContext false
        host.presentShareSheet(item = text.takeIf { it.startsWith("https://") && it.none(Char::isWhitespace) }?.let(NSURL::URLWithString) ?: text) {}
        true
    }

    override val canEmailFiles get() = MFMailComposeViewController.canSendMail()

    /**
     * Mail's own compose sheet, which only exists where Mail has an account; everywhere else the caller shares the file.
     * Answered as the sheet is shown, as a share is, and the sheet takes itself down through [MailComposeDelegate].
     */
    @OptIn(ExperimentalForeignApi::class)
    override suspend fun emailFile(file: ExportedFile, to: String, subject: String): Boolean = withContext(Dispatchers.Main) {
        val host = viewController()
        if (!MFMailComposeViewController.canSendMail() || host.presentedViewController != null) return@withContext false
        val controller = MFMailComposeViewController()
        controller.setToRecipients(listOf(to))
        controller.setSubject(subject)
        val attachment = when (val content = file.content) {
            is ExportedContent.Bytes -> content.bytes.toNSData()
            // Mapped rather than read into memory; the mapping outlives the file's removal once the sheet is done.
            is ExportedContent.TemporaryFile -> NSData.dataWithContentsOfFile(content.path, options = NSDataReadingMappedIfSafe, error = null)
        } ?: return@withContext false
        controller.addAttachmentData(attachment, mimeType = file.mimeType, fileName = file.name)
        val composeDelegate = MailComposeDelegate {
            mailDelegate = null
            (file.content as? ExportedContent.TemporaryFile)?.let { NSURL.fileURLWithPath(it.path).deleteTemporaryFile() }
        }
        mailDelegate = composeDelegate
        controller.mailComposeDelegate = composeDelegate
        host.presentViewController(controller, animated = true, completion = null)
        true
    }

    // Held here for the same reason as the picker's delegate, apart from it, since a mail and a picker are never both up.
    private var mailDelegate: NSObject? = null

    private fun presentDocumentPicker(controller: UIDocumentPickerViewController, onFinished: (List<NSURL>) -> Unit) {
        val pickerDelegate = DocumentPickerDelegate { urls ->
            delegate = null
            finishPendingPicker = null
            onFinished(urls)
        }
        controller.delegate = pickerDelegate
        present(controller, pickerDelegate, pickerDelegate::finishWithNothing)
    }

    /**
     * Presents a picker whose own callbacks already go to [pickerDelegate], which answers its caller, with nothing where
     * [finishWithNothing] is called (at most once, whatever else reports the picker gone).
     */
    private fun <T> present(controller: UIViewController, pickerDelegate: T, finishWithNothing: () -> Unit) where T : NSObject, T : UIAdaptivePresentationControllerDelegateProtocol {
        val host = viewController()
        // UIKit refuses a second presentation with nothing but a log line, and the answer it would have given never
        // comes: the caller is told nothing was picked instead of waiting for good.
        if (isPresenting || host.presentedViewController != null) {
            finishWithNothing()
            return
        }
        // Nothing is on screen, so a delegate still held is one whose picker went away without telling it: its caller
        // is answered now rather than never.
        finishPendingPicker?.invoke()
        delegate = pickerDelegate
        finishPendingPicker = finishWithNothing
        // A sheet swiped away tells neither of the picker's own callbacks, only its presentation controller.
        controller.presentationController?.delegate = pickerDelegate
        isPresenting = true
        host.presentViewController(controller, animated = true) { isPresenting = false }
    }
}

/**
 * Null when the file cannot be read, so that one bad file does not lose the ones next to it. Foundation reports
 * that by handing back nothing rather than by throwing. Read within [budget], so a file the import would not look
 * inside, or one too large for it, is handed over unread.
 *
 * The copies the picker hands over live in the app's own container, but a URL that arrives from another app is
 * security scoped, so the read happens inside the access it grants.
 *
 * Read through an `NSFileCoordinator`, because `LSSupportsOpeningDocumentsInPlace` means a file opened with
 * Campfire is the user's own where it lies - an iCloud Drive song that may not be on this device at all, or one
 * another app is in the middle of writing. The coordinated read is what downloads the first and waits for the
 * second; an uncoordinated one simply answers nothing, and the user is told their song could not be read. Blocking for
 * as long as that takes, so not for the main thread - doubly so, since a coordinated read asked for on the main
 * thread can deadlock against a file presenter that answers on it.
 *
 * With a [receiver], the file's first bytes are read first, and an archive is handed to it
 * (`receiveUrl`), its copy or move starting in the receiver's job once this read is done; [isOwnedCopy] says the file is
 * the app's own copy, moved rather than copied, and the caller then leaves it for the receiver to take; [onMoved] runs
 * once it has been moved and [close] once the receiver is done with it.
 */
@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
internal fun NSURL.readImportedFile(
    budget: ImportBudget,
    name: String = lastPathComponent.orEmpty(),
    receiver: ArchiveReceiver? = null,
    isOwnedCopy: Boolean = false,
    close: () -> Unit = {},
    onMoved: () -> Unit = {},
): ImportedFile? {
    val isAccessible = startAccessingSecurityScopedResource()
    return try {
        var file: ImportedFile? = null
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            NSFileCoordinator(filePresenter = null).coordinateReadingItemAtURL(
                url = this@readImportedFile,
                options = 0uL,
                error = error.ptr,
            ) { coordinated ->
                // The coordinator may hand over a different URL - a snapshot it made of a file that is being
                // written - and everything has to be read from that one, and before this block returns, since it
                // is only the app's for as long as the block runs.
                val url = coordinated ?: this@readImportedFile
                val size = url.path?.let { NSFileManager.defaultManager.attributesOfItemAtPath(it, error = null) }?.get(NSFileSize) as? NSNumber
                file = if (receiver != null) {
                    budget.take(
                        name = name,
                        size = size?.longLongValue,
                        head = url.path?.let(::readHeadAt) ?: ByteArray(0),
                        readBytes = { limit -> url.readMapped(limit) },
                        // From the URL as it was handed over, not the coordinator's, which is the app's only in here.
                        stage = {
                            receiver.receiveUrl(
                                url = this@readImportedFile,
                                name = name,
                                size = size?.longLongValue,
                                isOwnedCopy = isOwnedCopy,
                                close = close,
                                onMoved = onMoved,
                            )
                        },
                    )
                } else {
                    budget.read(name = name, size = size?.longLongValue) { limit -> url.readMapped(limit) }
                }
            }
            // A coordination that was refused - a file that could not be downloaded, a writer that never finished -
            // says why, which is worth the log line: the import itself can only report that the file could not be read.
            error.value?.let { println("Could not read \"${this@readImportedFile}\": ${it.localizedDescription}") }
        }
        file
    } finally {
        if (isAccessible) {
            stopAccessingSecurityScopedResource()
        }
    }
}

/**
 * Mapped rather than loaded, so that a file whose attributes said nothing still gives its length away before any of it
 * is copied into the heap. Longer than [limit], it only has to say so, which the budget takes one byte past it to mean.
 */
@OptIn(ExperimentalForeignApi::class)
private fun NSURL.readMapped(limit: Long): ByteArray? {
    val data = NSData.dataWithContentsOfURL(this, options = NSDataReadingMappedIfSafe, error = null)
    if (data == null) {
        println("Could not read \"$this\".")
    }
    return data?.let { if (it.length.toLong() > limit) ByteArray(limit.toInt() + 1) else it.toByteArray() }
}

/**
 * The export as a file, which is what both the picker and the share sheet take: neither takes bytes. An archive or a
 * PDF already is one, in the exports folder under its own name, which the sheet shows; bytes are written to the
 * temporary directory first. Either is the caller's to delete once the sheet is done with it. A write that fails
 * throws, since the pickers' false means a sheet that was dismissed, which nobody is told about.
 *
 * On [Dispatchers.IO] because the callers are called on the main dispatcher, where writing would freeze the app.
 */
private suspend fun ExportedFile.toTemporaryFile(): NSURL = when (val content = content) {
    is ExportedContent.TemporaryFile -> NSURL.fileURLWithPath(content.path)
    is ExportedContent.Bytes -> withContext(Dispatchers.IO) {
        val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + name)
        url.also { check(content.bytes.toNSData().writeToURL(it, atomically = true)) { "Could not write \"$name\"." } }
    }
}

/** Best effort: a file that is already gone, or that the picker moved out, is the outcome this wanted anyway. */
@OptIn(ExperimentalForeignApi::class)
private fun NSURL.deleteTemporaryFile() {
    NSFileManager.defaultManager.removeItemAtURL(this, error = null)
}

/**
 * Whether this is a copy iOS made for the app in the temporary directory - what the picker hands over when it is
 * asked for copies - rather than the user's own file somewhere else. `NSTemporaryDirectory` is reached through a
 * symbolic link (`/var` for `/private/var`), so both sides are resolved before they are compared, the way
 * `isInboxCopy` does it in `IosFileImport.kt`.
 */
private fun NSURL.isTemporaryCopy(): Boolean {
    val temporaryPath = NSURL.fileURLWithPath(NSTemporaryDirectory()).URLByResolvingSymlinksInPath?.path ?: return false
    val path = URLByResolvingSymlinksInPath?.path ?: return false
    return path.startsWith("$temporaryPath/")
}

/**
 * Answers its picker's caller at most once, however many of the ways a picker can go away report it: a late callback
 * of a picker whose caller was already answered must not resume that caller's continuation a second time.
 */
private class DocumentPickerDelegate(
    private val onFinished: (List<NSURL>) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {

    private var isFinished = false

    private fun finish(urls: List<NSURL>) {
        if (isFinished) return
        isFinished = true
        onFinished(urls)
    }

    /** Answers the caller with nothing picked, unless it was answered already. */
    fun finishWithNothing() = finish(emptyList())

    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) =
        finish(didPickDocumentsAtURLs.filterIsInstance<NSURL>())

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = finishWithNothing()

    override fun presentationControllerDidDismiss(presentationController: UIPresentationController) = finishWithNothing()
}

/**
 * Presents the system's share sheet for [item], calling [onFinished] once it is done with it, or never where UIKit
 * tears it down without a word.
 */
@OptIn(ExperimentalForeignApi::class)
private fun UIViewController.presentShareSheet(item: Any, onFinished: () -> Unit) {
    val controller = UIActivityViewController(activityItems = listOf(item), applicationActivities = null)
    // Campfire's own share extension takes every file an export makes, and would only queue it for re-import as a batch
    // of songs that are all already there, or a link to be imported back into the library it came from.
    NSBundle.mainBundle.bundleIdentifier?.let { controller.excludedActivityTypes = listOf("$it$SHARE_EXTENSION_SUFFIX") }
    // An iPad presents this as a popover, which needs something to point at. The menu the share was chosen from is
    // Compose's and out of reach from here, so the popover stands in the middle of the view with no arrow rather than
    // pointing at the view's corner, which is where a source rectangle left at zero is.
    controller.popoverPresentationController?.let { popover ->
        val bounds = view.bounds
        popover.sourceView = view
        popover.sourceRect = bounds.useContents { CGRectMake(origin.x + size.width / 2, origin.y + size.height / 2, 0.0, 0.0) }
        popover.permittedArrowDirections = 0uL
    }
    controller.completionWithItemsHandler = { _, _, _, _ -> onFinished() }
    presentViewController(controller, animated = true, completion = null)
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray() = ByteArray(length.toInt()).also { bytes ->
    if (bytes.isNotEmpty()) {
        bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    }
}

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
private fun ByteArray.toNSData() = if (isEmpty()) {
    NSData()
} else {
    usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
}

/**
 * The share extension's bundle id is the app's with this appended (`project.pbxproj`), and an extension's activity type
 * is its bundle id.
 */
private const val SHARE_EXTENSION_SUFFIX = ".ShareExtension"

/** Takes the compose sheet down whichever way it was finished: sent, saved as a draft, deleted, or failed. */
private class MailComposeDelegate(private val onFinished: () -> Unit) : NSObject(), MFMailComposeViewControllerDelegateProtocol {

    override fun mailComposeController(controller: MFMailComposeViewController, didFinishWithResult: MFMailComposeResult, error: NSError?) {
        controller.dismissViewControllerAnimated(true, completion = null)
        onFinished()
    }
}
