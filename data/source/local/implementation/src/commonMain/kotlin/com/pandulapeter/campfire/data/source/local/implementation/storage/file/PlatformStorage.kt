/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.storage.file

/**
 * The platform's own [files], which each platform declares. Everything that writes for the user takes the [FileStorage]
 * laid over them ([MarkingFileStorage]); these are for sync's writes, which that one would mark as the user's.
 */
internal interface PlatformStorage {

    val files: FileStorage
}
