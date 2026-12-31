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

import com.pandulapeter.campfire.data.model.importing.ImportBudget
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.source.remote.implementation.isSyncRedirect
import com.pandulapeter.campfire.presentation.ui.navigation.AppLinks
import com.pandulapeter.campfire.presentation.ui.platform.archiveReceiver
import com.pandulapeter.campfire.presentation.ui.platform.fileSizeAt
import com.pandulapeter.campfire.presentation.ui.platform.receiveUrl
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSLock
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

/**
 * Files iOS hands over, which arrive through Swift's `onOpenURL` rather than through anything Compose can see. The
 * channel is a top level one because the URL can arrive before the view controller (and with it the view model)
 * exists: a cold start caused by opening a file delivers it while the UI is still being built.
 */
internal val pendingImports = Channel<List<ImportedFile>>(Channel.BUFFERED)

internal val filesToImport = pendingImports.receiveAsFlow()

/** Campfire links the app was opened with, kept beside the files for the same reason: they can arrive before the UI. */
private val pendingShareLinks = Channel<SharedLink>(Channel.BUFFERED)

internal val shareLinksToImport = pendingShareLinks.receiveAsFlow()

/**
 * One thing at a time, in the order it was asked for. The reads are off the main thread because a file that is
 * large, or not on the device yet, would otherwise hold up the very launch it caused; they are not side by side
 * because [cleanImportInbox] must not get ahead of a read that was asked for before it. The share extension's inbox
 * is read on it too (see [drainShareInbox]).
 */
internal val inboxScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

/**
 * Called from Swift for every URL iOS hands the app: a file opened with Campfire, a shared song or setlist's link,
 * either the Universal Link (which a SwiftUI app is handed here too) or the landing page's `campfire://s/` button, or
 * one of the app's own `campfire://` links, which is what a quick action hands over (`QuickActions.swift`).
 *
 * An address in a link's form that does not read as one (the landing page without a payload, a link cut short by a
 * messenger) only brings the app to the front: it is no file, and reading it as one would report an unreadable file.
 *
 * A sync redirect is answered by the `ASWebAuthenticationSession` itself and never reaches this, but one is
 * recognised and ignored anyway: read as a song it would fail, and the user would be told a file could not be
 * imported that they never tried to import.
 *
 * A file that cannot be read is passed on empty rather than dropped, so that the import counts it among the
 * skipped ones: the user asked for something, and an app that comes to the front and says nothing has not
 * answered.
 */
@Suppress("unused")
@OptIn(ExperimentalForeignApi::class)
fun openUrl(url: NSURL) {
    val address = url.absoluteString.orEmpty()
    if (isSyncRedirect(address)) return
    if (ShareLinks.isLinkAddress(address)) {
        ShareLinks.parse(address)?.let { link -> inboxScope.launch { pendingShareLinks.send(link) } }
        return
    }
    // Either build's scheme: the debug app is handed `campfire-debug://` addresses, which AppLinks reads too.
    if (AppLinks.pathOf(address) != null) return openAppLink(address)
    // Only a file is read as one: NSData would download any other address, on the queue every later import waits on,
    // and from outside the one module that may go online.
    if (!url.fileURL) return
    val name = url.lastPathComponent.orEmpty()
    startProcess()
    val receiver = archiveReceiver()
    val inboxPath = url.takeIf { it.isInboxCopy() }?.URLByResolvingSymlinksInPath?.path
    val close: () -> Unit = { inboxPath?.let(receivingInboxCopies::remove) }
    inboxPath?.let(receivingInboxCopies::add)
    if (LibraryFiles.isArchiveFileName(name)) {
        // An archive by its name is queued at once, its copy in its batch's own job, so that the import screen comes up
        // while it is received and nothing opened after it waits behind a file iCloud may still have to download.
        val file = receiver.receiveUrl(url = url, name = name, size = url.attributedSize(), isOwnedCopy = inboxPath != null, close = close)
        if (pendingImports.trySend(listOf(file)).isFailure) inboxScope.launch { pendingImports.send(listOf(file)) }
        return
    }
    // iCloud may still have to download it: an empty list says at once that the app is opened for a file.
    val _ = pendingImports.trySend(emptyList())
    inboxScope.launch {
        val file = url.readImportedFile(ImportBudget(), receiver = receiver, isOwnedCopy = inboxPath != null, close = close)
        pendingImports.send(listOf(file ?: ImportedFile.unread(name, ImportedFile.UnreadReason.COULD_NOT_READ)))
        if (file?.receiving == null) {
            close()
            if (file != null && inboxPath != null) NSFileManager.defaultManager.removeItemAtURL(url, error = null)
        }
    }
}

/**
 * The `Documents/Inbox` copies being received into the import's staging folder, which [cleanImportInbox] leaves for
 * the receiver to move: the receiver's job runs beside the inbox's queue, not on it.
 */
private val receivingInboxCopies = LockedPaths()

/** A set of paths touched from the inbox's queue and from a receiver's job alike. */
private class LockedPaths {
    private val paths = mutableSetOf<String>()
    private val lock = NSLock()

    fun add(path: String) = locked { paths += path }

    fun remove(path: String) = locked { paths -= path }

    operator fun contains(path: String) = locked { path in paths }

    private fun <T> locked(block: () -> T): T {
        lock.lock()
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }
}

/** What the file system says the size of the file is, read inside its security-scoped access; null where it says nothing. */
private fun NSURL.attributedSize(): Long? {
    val isAccessible = startAccessingSecurityScopedResource()
    return try {
        path?.let(::fileSizeAt)
    } finally {
        if (isAccessible) stopAccessingSecurityScopedResource()
    }
}

/**
 * Called from Swift when the app goes to the background. Removes what is left in the inbox: the copy of a file
 * that could not be read, or of one the app was killed before reading.
 *
 * Not done as the app starts, which would be the obvious moment, because the file a cold start was caused by is
 * already in the inbox by then and is only handed over afterwards - there is no telling it from a leftover. By
 * the time the app leaves the screen, everything it was handed is either read or queued ahead of this.
 */
@Suppress("unused")
@OptIn(ExperimentalForeignApi::class)
fun cleanImportInbox() {
    inboxScope.launch {
        val fileManager = NSFileManager.defaultManager
        val inboxPath = inboxPath() ?: return@launch
        fileManager.contentsOfDirectoryAtPath(inboxPath, error = null)
            ?.filterIsInstance<String>()
            ?.filterNot { "$inboxPath/$it" in receivingInboxCopies }
            ?.forEach { fileManager.removeItemAtPath("$inboxPath/$it", error = null) }
    }
}

/**
 * Whether this is the copy iOS made for the app, which is the app's to delete, rather than the user's own file
 * opened in place - a song in the Files app, which may well be one in Campfire's own library folder.
 */
private fun NSURL.isInboxCopy(): Boolean {
    val inboxPath = inboxPath() ?: return false
    val path = URLByResolvingSymlinksInPath?.path ?: return false
    return path.startsWith("$inboxPath/")
}

/** `Documents/Inbox`, where iOS puts a copy of a file that comes from an app that cannot share it in place. */
@OptIn(ExperimentalForeignApi::class)
private fun inboxPath() = NSFileManager.defaultManager
    .URLForDirectory(directory = NSDocumentDirectory, inDomain = NSUserDomainMask, appropriateForURL = null, create = false, error = null)
    ?.URLByAppendingPathComponent("Inbox")
    ?.URLByResolvingSymlinksInPath
    ?.path
