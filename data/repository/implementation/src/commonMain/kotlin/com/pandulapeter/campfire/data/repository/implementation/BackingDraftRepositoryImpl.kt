/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.data.repository.api.BackingDraftRepository
import com.pandulapeter.campfire.data.source.local.api.BackingDraftLocalSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.annotation.Single

/**
 * Holds no cache: the draft is read once per start, and the screen holds it from then on. The lock keeps a debounced
 * write and the one the way out makes in the order they were asked for.
 */
@Single
internal class BackingDraftRepositoryImpl(
    private val backingDraftLocalSource: BackingDraftLocalSource,
) : BackingDraftRepository {

    private val mutex = Mutex()

    override suspend fun loadBackingDraft() = mutex.withLock { backingDraftLocalSource.loadBackingDraft() }

    override suspend fun saveBackingDraft(draft: StoredBackingDraft?) = mutex.withLock { backingDraftLocalSource.saveBackingDraft(draft) }
}
