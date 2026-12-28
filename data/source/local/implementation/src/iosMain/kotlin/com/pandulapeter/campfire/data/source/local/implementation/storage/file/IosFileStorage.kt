/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalForeignApi::class)

package com.pandulapeter.campfire.data.source.local.implementation.storage.file

import com.pandulapeter.campfire.data.model.Logger
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.annotation.Single
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

/**
 * The iOS [FileStorage], on top of `NSFileManager`.
 *
 * The library lives in the documents directory so that it can be exposed to the Files app, while the preferences -
 * which are app state rather than user documents - go to the application support directory, out of the user's way.
 */
@Single
internal class IosFileStorage(logger: Logger) : PlatformStorage {

    override val files: FileStorage = FoundationFileStorage(logger, ::appRootPath)
}

private fun appRootPath(directory: StorageDirectory): String {
    // The covers are the app's own copies of something that can be downloaded again, and the draft's pictures belong to an
    // unsaved edit, so they are no more the Files app's business than the preferences are. The exports are in the caches
    // directory, which no backup takes and the system may empty while the app is not running, by when they are no longer
    // needed. The imports are not: the system may purge the caches while the app is suspended with a review waiting.
    val isApplicationSupport = directory == StorageDirectory.PREFERENCES || directory == StorageDirectory.COVERS ||
        directory == StorageDirectory.DRAFT_IMAGES || directory == StorageDirectory.IMPORTS || directory == StorageDirectory.FOLLOWED ||
        directory == StorageDirectory.DELETED
    return requireNotNull(
        NSFileManager.defaultManager.URLForDirectory(
            directory = when {
                directory == StorageDirectory.EXPORTS -> NSCachesDirectory
                isApplicationSupport -> NSApplicationSupportDirectory
                else -> NSDocumentDirectory
            },
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            // Unlike the documents directory, application support doesn't exist until something creates it.
            create = isApplicationSupport,
            error = null,
        )?.path
    ) { "Could not resolve the data directory." }
}
