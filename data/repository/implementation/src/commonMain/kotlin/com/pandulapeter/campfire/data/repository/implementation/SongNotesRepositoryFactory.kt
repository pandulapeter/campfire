/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.repository.api.SongNotesRepository
import com.pandulapeter.campfire.data.repository.implementation.base.RepositoryEnvironment
import com.pandulapeter.campfire.data.source.local.api.ImageLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.SongNotesLocalSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.SupervisorJob
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.TimeSource

/**
 * The one public way to the repository of the private notes, for the tests of sync, whose simulated devices fold and tidy as the app
 * does, as the providers have theirs (`googleDriveSyncProvider`). The class stays internal; the app's wiring builds it.
 */
@OptIn(ExperimentalTime::class)
fun songNotesRepository(
    songNotesLocalSource: SongNotesLocalSource,
    imageLocalSource: ImageLocalSource,
    libraryFileLock: LibraryFileLock,
    libraryChanges: LibraryChanges,
    logger: Logger,
    dispatcher: CoroutineDispatcher,
): SongNotesRepository = SongNotesRepositoryImpl(
    songNotesLocalSource = songNotesLocalSource,
    imageLocalSource = imageLocalSource,
    libraryFileLock = libraryFileLock,
    libraryChanges = libraryChanges,
    environment = RepositoryEnvironment(
        context = SupervisorJob() + dispatcher,
        timeSource = TimeSource.Monotonic,
        clock = Clock.System,
        computation = dispatcher,
        logger = logger,
    ),
)
