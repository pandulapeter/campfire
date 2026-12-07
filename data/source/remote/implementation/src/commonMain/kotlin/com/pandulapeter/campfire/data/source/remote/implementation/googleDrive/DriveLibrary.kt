/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

/**
 * The library's folders as one look found them: every folder of each role, oldest first, since several devices
 * connecting at once (or a search that lagged) make more than one, and the documents at the top of every library folder.
 * The oldest folder of a role is the one written into; all of them are read.
 */
internal class DriveLibrary(
    val folders: Map<DriveRole, List<DriveFileResource>>,
    val documents: List<DriveFileResource>,
) {

    fun target(role: DriveRole) = folders.getValue(role).first()

    fun folderIds(role: DriveRole) = folders[role].orEmpty().mapTo(hashSetOf()) { it.id }

    /** The role a live file belongs to by its parent folder, or null for a file outside the library. */
    fun roleOf(file: DriveFileResource) = folders.entries.firstOrNull { (_, roleFolders) -> roleFolders.any { it.id in file.parents } }?.key
}
