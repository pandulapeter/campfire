/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.run

import com.pandulapeter.campfire.data.model.library.SyncCollection
import com.pandulapeter.campfire.data.sync.implementation.LibrarySyncRules
import com.pandulapeter.campfire.data.sync.implementation.LocalFileState
import com.pandulapeter.campfire.data.sync.implementation.RemoteFileState
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.SyncKey

/**
 * [SyncPlanner.planned] for a library described by what its documents name.
 *
 * @param imageReferences The names each referencing document holds, null where some such document could not be read.
 * @param referencing The collections whose documents name content files, whether or not the library holds any.
 */
internal fun SyncPlanner.planned(
    local: List<LocalFileState>,
    remote: List<RemoteFileState>,
    index: Map<SyncKey, SyncIndexEntry>,
    imageReferences: Map<SyncKey, Set<String>>?,
    referencing: Set<SyncCollection>,
) = planned(
    local = local,
    remote = remote,
    index = index,
    references = ContentReferences(
        byDocument = imageReferences.orEmpty(),
        unread = if (imageReferences == null) referencing else emptySet(),
        references = (LibrarySyncRules.references + OtherAppLibrary.references).filterKeys { it in referencing },
    ),
)

/** The operations of [planned]. */
internal fun SyncPlanner.plan(
    local: List<LocalFileState>,
    remote: List<RemoteFileState>,
    index: Map<SyncKey, SyncIndexEntry>,
    imageReferences: Map<SyncKey, Set<String>>? = emptyMap(),
    referencing: Set<SyncCollection>,
) = planned(local, remote, index, imageReferences, referencing).operations
